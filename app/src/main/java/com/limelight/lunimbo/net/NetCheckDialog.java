package com.limelight.lunimbo.net;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.RouteInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.stats.SessionDiagnosisDialog;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.ui.TvFocus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Half a minute asking the router and the PC at the same time, and what it means ({@link NetCheck}). */
public final class NetCheckDialog {
    /** The last result, without the PC: "network|verdict|usual ms|delays". */
    private static final String LAST_PREF = "lunimbo_net_check";

    /** The PC of the last stream since the app was opened, or the first one seen on. Never stored. */
    private static volatile String lastHost;
    private static volatile int lastPort;
    /** {uuid, name} of those seen on, by address, to open their games. Never stored. */
    private static final Map<String, String[]> SEEN = new ConcurrentHashMap<>();

    private final Activity activity;
    private final String host;
    private final int port;
    /** To go on after the result, when it is a step of something longer; or null */
    private final Runnable onNext;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<WifiManager.WifiLock> locks = new ArrayList<>();
    private final float[] routerMs = NetCheck.noAnswers(), pcMs = NetCheck.noAnswers();
    private volatile boolean cancelled;
    private volatile Process ping;
    private AlertDialog progress;

    private NetCheckDialog(Activity activity, String host, int port, Runnable onNext) {
        this.onNext = onNext;
        this.activity = activity;
        this.host = host;
        this.port = port;
    }

    public static void rememberPc(String host, int port) {
        lastHost = host;
        lastPort = port;
    }

    /** One that is on, until there is a stream. */
    public static void suggestPc(String host, int port, String uuid, String name) {
        if (uuid != null && name != null) {
            SEEN.put(host, new String[]{uuid, name});
        }
        if (lastHost == null) {
            rememberPc(host, port);
        }
    }

    /** {uuid, name} of the PC that is measured; null if it wasn't seen in the list. */
    public static String[] lastPc() {
        return lastHost == null ? null : SEEN.get(lastHost);
    }

    /** To measure again. */
    public static void forgetResult(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().remove(LAST_PREF).apply();
    }

    public static boolean knowsPc() {
        return lastHost != null;
    }

    public static void startWithLastPc(Activity activity) {
        startWithLastPc(activity, null);
    }

    /** @param onNext once the result is read, if the PC answered; or null */
    public static void startWithLastPc(Activity activity, Runnable onNext) {
        if (knowsPc()) {
            new NetCheckDialog(activity, lastHost, lastPort, onNext).start();
        }
    }

    /** What the last one said, in two lines; null if none got to the PC. */
    public static String lastResult(Context context) {
        String saved = PreferenceManager.getDefaultSharedPreferences(context).getString(LAST_PREF, null);
        try {
            String[] p = saved == null ? null : saved.split("\\|");
            return p == null ? null : context.getString(title(NetCheck.Verdict.valueOf(p[1]), p[0])) + ".\n" +
                    context.getString(R.string.net_check_pc_line, Float.parseFloat(p[2]), Integer.parseInt(p[3]));
        } catch (RuntimeException e) {
            return null; // From another version
        }
    }

    /** {verdict, usual ms, delays} of the last one, for sharing it; null if none got to the PC. */
    public static String[] lastNumbers(Context context) {
        String saved = PreferenceManager.getDefaultSharedPreferences(context).getString(LAST_PREF, null);
        String[] p = saved == null ? new String[0] : saved.split("\\|");
        return p.length == 4 ? new String[]{p[1].toLowerCase(Locale.ROOT), p[2], p[3]} : null;
    }

    static void save(Context context, NetCheck.Verdict verdict, NetCheck.Path pc, String network) {
        SharedPreferences.Editor ed = PreferenceManager.getDefaultSharedPreferences(context).edit();
        ed.putString(LAST_PREF, network + "|" + verdict + "|" + pc.usualMs + "|" + pc.delays).apply();
    }

    /** @param port one the PC listens on: Windows' firewall usually drops pings, so it's asked with a connection */
    public static void start(Activity activity, String host, int port) {
        new NetCheckDialog(activity, host, port, null).start();
    }

    private void start() {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        progress = new AlertDialog.Builder(activity)
                .setTitle(R.string.net_check_title)
                .setMessage(activity.getString(R.string.net_check_running, NetCheck.SECONDS))
                .setNegativeButton(R.string.cancel, null)
                .create();
        progress.setCanceledOnTouchOutside(false);
        progress.setOnDismissListener(d -> stop());
        progress.show();
        TvFocus.style(progress);
        lockWifi();
        long startMs = SystemClock.elapsedRealtime();
        countDown(startMs);
        new Thread(() -> run(startMs), "NetCheck").start();
    }

    private void countDown(long startMs) {
        ui.postDelayed(() -> {
            if (cancelled) {
                return;
            }
            if (activity.isDestroyed()) {
                stop();
                return;
            }
            long left = NetCheck.SECONDS - (SystemClock.elapsedRealtime() - startMs) / 1000;
            progress.setMessage(activity.getString(R.string.net_check_running, Math.max(0, left)));
            countDown(startMs);
        }, 1000);
    }

    /** Also after the measuring is over: nothing is left running. */
    private void stop() {
        cancelled = true;
        ui.removeCallbacksAndMessages(null);
        Process p = ping;
        if (p != null) {
            p.destroy();
        }
        for (WifiManager.WifiLock lock : locks) {
            try {
                lock.release();
            } catch (RuntimeException ignored) {
            }
        }
        locks.clear();
    }

    /** The same as during a stream: without this, a phone's Wi-Fi naps between answers and they come late. */
    private void lockWifi() {
        WifiManager wifi = (WifiManager) activity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifi == null) {
            return;
        }
        lock(wifi, WifiManager.WIFI_MODE_FULL_HIGH_PERF);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            lock(wifi, WifiManager.WIFI_MODE_FULL_LOW_LATENCY);
        }
    }

    private void lock(WifiManager wifi, int mode) {
        try {
            WifiManager.WifiLock lock = wifi.createWifiLock(mode, "Lunimbo network check " + mode);
            lock.setReferenceCounted(false);
            lock.acquire();
            locks.add(lock);
        } catch (RuntimeException e) {
            LimeLog.warning("NetCheck: no Wi-Fi lock: " + e);
        }
    }

    // ---- Measuring ----

    private void run(long startMs) {
        // Before the first question: looking up a name can take long, and both sides have to start together
        InetAddress router = router(activity), pc = pcAddress();
        Thread pings = new Thread(() -> askRouter(router), "NetCheck router");
        if (router != null && pc != null) {
            pings.start();
        }
        askPc(pc);
        try {
            // It ends by itself about a second after its last question
            pings.join(NetCheck.NO_ANSWER_MS * 2);
        } catch (InterruptedException ignored) {
        }
        NetCheck.Path routerPath = new NetCheck.Path(routerMs.clone()), pcPath = new NetCheck.Path(pcMs.clone());
        String network = SessionStats.networkType(activity);
        ui.post(() -> {
            if (cancelled) {
                return;
            }
            // Its listener stops everything
            progress.dismiss();
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                showResult(routerPath, pcPath, network);
            }
        });
    }

    /** IPv4 only; null if Android doesn't say, on Android 5 and with most VPNs. */
    private static InetAddress router(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return null;
        }
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            LinkProperties link = cm.getLinkProperties(cm.getActiveNetwork());
            if (link != null) {
                for (RouteInfo route : link.getRoutes()) {
                    InetAddress gateway = route.getGateway();
                    if (route.isDefaultRoute() && gateway instanceof Inet4Address && !gateway.isAnyLocalAddress()) {
                        return gateway;
                    }
                }
            }
        } catch (RuntimeException e) {
            LimeLog.warning("NetCheck: no router address: " + e);
        }
        return null;
    }

    private void askRouter(InetAddress router) {
        try {
            Process p = new ProcessBuilder("/system/bin/ping", "-n",
                    "-i", String.format(Locale.US, "%.1f", NetCheck.STEP_MS / 1000f),
                    "-c", Integer.toString(NetCheck.STEPS), "-W", "1", router.getHostAddress())
                    .redirectErrorStream(true).start();
            ping = p;
            if (cancelled) {
                p.destroy();
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) {
                    NetCheck.readPing(line, routerMs);
                }
            }
        } catch (IOException e) {
            if (!cancelled) {
                LimeLog.warning("NetCheck: no ping: " + e);
            }
        }
    }

    private InetAddress pcAddress() {
        try {
            return InetAddress.getByName(host);
        } catch (IOException e) {
            LimeLog.warning("NetCheck: PC address not found");
            return null;
        }
    }

    /** One connection per step, closed at once. How long it takes to open is one round trip. */
    private void askPc(InetAddress address) {
        if (address == null) {
            return;
        }
        long startMs = SystemClock.elapsedRealtime();
        int step = 0;
        while (step < NetCheck.STEPS && !cancelled) {
            float ms = Float.NaN;
            long before = System.nanoTime();
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(address, port), NetCheck.NO_ANSWER_MS);
                ms = (System.nanoTime() - before) / 1e6f;
            } catch (IOException ignored) {
            }
            // The steps that went by while waiting belong to the same delay
            int now = (int) ((SystemClock.elapsedRealtime() - startMs) / NetCheck.STEP_MS);
            for (int last = Math.max(step, Math.min(now, NetCheck.STEPS - 1)); step <= last; step++) {
                pcMs[step] = ms;
            }
            SystemClock.sleep(Math.max(0, startMs + (long) step * NetCheck.STEP_MS - SystemClock.elapsedRealtime()));
        }
    }

    // ---- What it says ----

    private void showResult(NetCheck.Path router, NetCheck.Path pc, String network) {
        NetCheck.Verdict verdict = NetCheck.verdict(router, pc);
        LimeLog.info("NetCheck: " + verdict + ", " + network + ", router " + text(router) + ", PC " + text(pc));
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(title(verdict, network))
                .setMessage(message(activity, verdict, router, pc, network));
        if (verdict != NetCheck.Verdict.NO_PC) {
            save(activity, verdict, pc, network);
        }
        if (onNext != null && verdict == NetCheck.Verdict.GOOD) {
            // Nothing to read: straight on
            onNext.run();
            return;
        }
        if (onNext != null && verdict != NetCheck.Verdict.NO_PC) {
            b.setPositiveButton(R.string.prepare_next, (d, w) -> onNext.run());
        } else if (verdict == NetCheck.Verdict.NO_PC || verdict == NetCheck.Verdict.GOOD || !"wifi".equals(network)) {
            b.setPositiveButton(R.string.diagnosis_close, null);
        } else {
            b.setPositiveButton(R.string.net_check_what_to_do, (d, w) -> SessionDiagnosisDialog.showWifiGuide(activity))
                    .setNegativeButton(R.string.diagnosis_close, null);
        }
        b.setNeutralButton(R.string.net_check_again, (d, w) ->
                new NetCheckDialog(activity, host, port, onNext).start());
        AlertDialog dialog = b.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        TvFocus.style(dialog);
    }

    static int title(NetCheck.Verdict verdict, String network) {
        switch (verdict) {
            case GOOD: return R.string.net_check_good_title;
            case NO_PC: return R.string.net_check_no_pc_title;
            case BEFORE_ROUTER: return "wifi".equals(network) ?
                    R.string.net_check_wifi_title : R.string.net_check_before_title;
            case AFTER_ROUTER: return R.string.net_check_after_title;
            default: return R.string.net_check_unknown_title;
        }
    }

    static String message(Context c, NetCheck.Verdict verdict, NetCheck.Path router, NetCheck.Path pc, String network) {
        int text;
        switch (verdict) {
            case GOOD: text = R.string.net_check_good; break;
            case NO_PC: return c.getString(R.string.net_check_no_pc);
            case BEFORE_ROUTER: text = "wifi".equals(network) ? R.string.net_check_wifi : R.string.net_check_before; break;
            case AFTER_ROUTER: text = R.string.net_check_after; break;
            case BOTH: text = R.string.net_check_both; break;
            default: text = R.string.net_check_router_silent; break;
        }
        return c.getString(text) + "\n\n" +
                (router.answers() ? c.getString(R.string.net_check_router_line, router.usualMs, router.delays) :
                        c.getString(R.string.net_check_router_line_silent)) + "\n" +
                c.getString(R.string.net_check_pc_line, pc.usualMs, pc.delays) + "\n\n" +
                c.getString(R.string.net_check_limits);
    }

    private static String text(NetCheck.Path p) {
        return String.format(Locale.US, "%d/%d answers, usual %.1f ms, worst %.0f ms, %d delays",
                p.answered, p.ms.length, p.usualMs, p.worstMs, p.delays);
    }
}
