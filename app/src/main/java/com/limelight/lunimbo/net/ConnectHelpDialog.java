package com.limelight.lunimbo.net;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.ComputerDetails.AddressTuple;
import com.limelight.preferences.AddComputerManually;
import com.limelight.utils.HelpLauncher;

import java.io.IOException;
import java.net.ConnectException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** "It doesn't connect": asks the PC, says what it found and what to try, in order ({@link ConnectCheck}). */
public final class ConnectHelpDialog {
    private static final int TIMEOUT_MS = 3000;

    /** The one on screen. Only used from the main thread. */
    private static ConnectHelpDialog current;

    private final Activity activity;
    private final Collection<AddressTuple> addresses;
    private final Runnable onClose;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private AlertDialog dialog;
    private boolean closed;

    private ConnectHelpDialog(Activity activity, Collection<AddressTuple> addresses, Runnable onClose) {
        this.activity = activity;
        this.addresses = addresses;
        this.onClose = onClose;
    }

    public static void start(Activity activity, ComputerDetails pc) {
        LinkedHashSet<AddressTuple> all = new LinkedHashSet<>(Arrays.asList(pc.activeAddress,
                pc.localAddress, pc.manualAddress, pc.remoteAddress, pc.ipv6Address));
        all.remove(null);
        new ConnectHelpDialog(activity, all, null).start();
    }

    /** @param onClose runs when the person is done with the help; not if the screen goes away before */
    public static void start(Activity activity, String host, int port, Runnable onClose) {
        List<AddressTuple> address = host == null || host.isEmpty() ? Collections.<AddressTuple>emptyList() :
                Collections.singletonList(new AddressTuple(host, port));
        new ConnectHelpDialog(activity, address, onClose).start();
    }

    /** For who hasn't got the PC in the list yet. */
    public static void startWithoutPc(Activity activity) {
        new ConnectHelpDialog(activity, Collections.<AddressTuple>emptyList(), null).start();
    }

    /** The screen it was on goes away. */
    public static void closeAll() {
        if (Looper.myLooper() == Looper.getMainLooper() && current != null) {
            current.closed = true;
            current.dialog.dismiss();
            current = null;
        }
    }

    private void start() {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        show(new AlertDialog.Builder(activity)
                .setTitle(R.string.connect_help_menu)
                .setMessage(R.string.connect_help_running)
                .setNegativeButton(R.string.cancel, (d, w) -> close()));
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            ConnectCheck.Verdict verdict = check(app);
            ui.post(() -> {
                if (closed || activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                dialog.dismiss();
                showResult(verdict);
            });
        }, "ConnectHelp").start();
    }

    private void show(AlertDialog.Builder builder) {
        dialog = builder.setOnCancelListener(d -> close()).create();
        dialog.setCanceledOnTouchOutside(false);
        current = this;
        dialog.show();
        TvFocus.style(dialog);
    }

    private void close() {
        closed = true;
        if (current == this) {
            current = null;
        }
        if (onClose != null) {
            onClose.run();
        }
    }

    private void showResult(ConnectCheck.Verdict verdict) {
        show(new AlertDialog.Builder(activity)
                .setTitle(title(verdict))
                .setMessage(text(verdict))
                .setPositiveButton(R.string.diagnosis_close, (d, w) -> close())
                .setNegativeButton(R.string.net_check_again, (d, w) -> start())
                .setNeutralButton(R.string.connect_help_more, (d, w) -> {
                    close();
                    HelpLauncher.launchTroubleshooting(activity);
                }));
    }

    static int title(ConnectCheck.Verdict verdict) {
        switch (verdict) {
            case NO_NETWORK: return R.string.connect_help_no_network_title;
            case ANSWERS: return R.string.connect_help_answers_title;
            case REFUSED: return R.string.connect_help_refused_title;
            case SILENT: return R.string.connect_help_silent_title;
            case OTHER_NETWORK: return R.string.connect_help_other_network_title;
            case NO_NAME: return R.string.connect_help_no_name_title;
            case AWAY: return R.string.connect_help_away_title;
            default: return R.string.connect_help_no_pc_title;
        }
    }

    static int text(ConnectCheck.Verdict verdict) {
        switch (verdict) {
            case NO_NETWORK: return R.string.connect_help_no_network;
            case ANSWERS: return R.string.connect_help_answers;
            case REFUSED: return R.string.connect_help_refused;
            case SILENT: return R.string.connect_help_silent;
            case OTHER_NETWORK: return R.string.connect_help_other_network;
            case NO_NAME: return R.string.connect_help_no_name;
            case AWAY: return R.string.connect_help_away;
            default: return R.string.connect_help_no_pc;
        }
    }

    // ---- Asking ----

    private ConnectCheck.Verdict check(Context context) {
        List<ConnectCheck.Target> targets = Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();
        for (AddressTuple address : addresses) {
            Thread t = new Thread(() -> targets.add(ask(address)), "ConnectHelp address");
            threads.add(t);
            t.start();
        }
        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException ignored) {
        }
        ConnectCheck.Verdict verdict = ConnectCheck.verdict(online(context), vpn(context), targets);
        // No addresses in the log: it can end up in a report
        StringBuilder log = new StringBuilder();
        for (ConnectCheck.Target t : targets) {
            log.append(' ').append(t.answer).append(t.home ? " home" : " away").append(t.sameNetwork ? " same" : "");
        }
        LimeLog.info("ConnectHelp: " + verdict + "," + log);
        return verdict;
    }

    private static ConnectCheck.Target ask(AddressTuple tuple) {
        InetAddress address;
        try {
            address = InetAddress.getByName(tuple.address);
        } catch (UnknownHostException | RuntimeException e) {
            return new ConnectCheck.Target(ConnectCheck.Answer.NO_NAME, false, false);
        }
        boolean home = address instanceof Inet4Address && address.isSiteLocalAddress();
        boolean same = home && !AddComputerManually.isWrongSubnetSiteLocalAddress(address.getHostAddress());
        ConnectCheck.Answer answer;
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(address, tuple.port), TIMEOUT_MS);
            answer = ConnectCheck.Answer.OPEN;
        } catch (IOException | RuntimeException e) {
            answer = refused(e) ? ConnectCheck.Answer.REFUSED : ConnectCheck.Answer.SILENT;
        }
        return new ConnectCheck.Target(answer, home, same);
    }

    /** Android also throws ConnectException when there is no way to the address. */
    static boolean refused(Exception e) {
        return e instanceof ConnectException && e.getMessage() != null &&
                e.getMessage().toLowerCase(Locale.ROOT).contains("refused");
    }

    private static boolean online(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (RuntimeException e) {
            // Better to go on than to blame the network without knowing
            return true;
        }
    }

    private static boolean vpn(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false;
        }
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
