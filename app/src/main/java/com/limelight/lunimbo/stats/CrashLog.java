package com.limelight.lunimbo.stats;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.preference.PreferenceManager;

import com.limelight.BuildConfig;
import com.limelight.computers.ComputerDatabaseManager;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.wol.WakeOnLanSender;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What goes in the "Errors" part of the bug report: the last Java crash of the app, how the
 * app closed the last few times (Android 11+), and the latest warnings and errors of the app's
 * own log. Every line goes through {@link #sanitize(String)} so IPs, MAC addresses, e-mails and
 * long hex IDs (UUIDs, keys, certificates) never reach the report, and {@link #redact} takes out
 * the names and addresses (DDNS included) of the PCs added in Diana and of the device that wakes them.
 */
public final class CrashLog {
    private CrashLog() {}

    private static final String PREFS = "crash_log";
    private static final String KEY_TRACE = "last_trace";
    private static final String KEY_TIME = "last_time";
    private static final String KEY_VERSION = "last_version";
    private static final String KEY_UPDATE_FAILURE = "last_update_failure";
    private static final int MAX_TRACE_LINES = 40;
    private static final int MAX_LOG_LINES = 60;
    private static final int MAX_EXITS = 3;

    private static final Pattern IPV4 = Pattern.compile("\\b\\d{1,3}(\\.\\d{1,3}){3}\\b");
    private static final Pattern IPV6 = Pattern.compile(
            "\\b(?:[0-9a-fA-F]{1,4}:){1,6}(?::[0-9a-fA-F]{1,4}){1,6}\\b|" +
                    "\\b(?:[0-9a-fA-F]{1,4}:){3,7}[0-9a-fA-F]{1,4}\\b");
    private static final Pattern MAC = Pattern.compile("\\b(?:[0-9a-fA-F]{2}[:-]){5}[0-9a-fA-F]{2}\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    private static final Pattern LONG_HEX = Pattern.compile("\\b[0-9a-fA-F-]{16,}\\b");
    private static final Pattern UNRESOLVED_HOST = Pattern.compile("(resolve host:? \"?)[^\"\\s:]+");
    /** "Failed to connect to name/1.2.3.4:80". Needs a dot or the slash, so "connect to the server" stays. */
    private static final Pattern CONNECT_HOST = Pattern.compile(
            "(connect to )(?:[^\\s/:,()]+(?=/)|[^\\s/:,()]+\\.[^\\s/:,()]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern URL_HOST = Pattern.compile("(https?://)[^/\\s:]+");

    /** Keeps the default handler (so Android still closes the app) and saves the trace first. */
    public static void install(Context context) {
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                String[] lines = sw.toString().split("\n");
                StringBuilder sb = new StringBuilder();
                sb.append("Thread: ").append(thread.getName()).append('\n');
                for (int i = 0; i < lines.length && i < MAX_TRACE_LINES; i++) {
                    sb.append(lines[i].replace("\t", "  ")).append('\n');
                }
                if (lines.length > MAX_TRACE_LINES) {
                    sb.append("  ... ").append(lines.length - MAX_TRACE_LINES).append(" more lines\n");
                }
                // commit(): the process is about to die, apply() would not get to disk
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString(KEY_TRACE, sb.toString())
                        .putLong(KEY_TIME, System.currentTimeMillis())
                        .putString(KEY_VERSION, BuildConfig.VERSION_NAME)
                        .commit();
            } catch (Throwable ignored) {}
            if (previous != null) {
                previous.uncaughtException(thread, error);
            }
        });
    }

    public static String sanitize(String s) {
        if (s == null) {
            return "";
        }
        s = URL_HOST.matcher(s).replaceAll("$1<host>");
        s = CONNECT_HOST.matcher(s).replaceAll("$1<host>");
        s = UNRESOLVED_HOST.matcher(s).replaceAll("$1<host>");
        s = EMAIL.matcher(s).replaceAll("<email>");
        s = MAC.matcher(s).replaceAll("<mac>");
        s = IPV4.matcher(s).replaceAll("<ip>");
        s = IPV6.matcher(s).replaceAll("<ip>");
        s = LONG_HEX.matcher(s).replaceAll("<id>");
        return s;
    }

    /** Replaces each of these texts, in any case. Very short ones would break ordinary words. */
    static String redact(String s, Iterable<String> secrets) {
        for (String secret : secrets) {
            if (secret != null && secret.trim().length() >= 3) {
                s = Pattern.compile(Pattern.quote(secret.trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                        .matcher(s).replaceAll("<pc>");
            }
        }
        return s;
    }

    /** What identifies the home in the "wake the PC over the Internet" address: host, user and password, path. */
    static List<String> urlSecrets(String url) {
        List<String> secrets = new ArrayList<>();
        if (url == null || url.trim().isEmpty()) {
            return secrets;
        }
        String rest = url.trim();
        secrets.add(rest);
        int scheme = rest.indexOf("://");
        if (scheme >= 0) {
            rest = rest.substring(scheme + 3);
        }
        int slash = rest.indexOf('/');
        // A short path is an ordinary word ("/wol"); a long one may be a private webhook
        if (slash >= 0 && rest.length() - slash > 8) {
            secrets.add(rest.substring(slash));
        }
        String authority = slash >= 0 ? rest.substring(0, slash) : rest;
        int at = authority.lastIndexOf('@');
        if (at >= 0) {
            String user = authority.substring(0, at);
            secrets.add(user);
            secrets.add(user.substring(user.indexOf(':') + 1));
            authority = authority.substring(at + 1);
        }
        secrets.add(authority.replaceFirst(":\\d*$", ""));
        return secrets;
    }

    /** Names and addresses of the PCs added in Diana and of what wakes them, the longest first. */
    private static List<String> pcSecrets(Context context) {
        List<String> secrets = new ArrayList<>();
        ComputerDatabaseManager db = new ComputerDatabaseManager(context);
        try {
            for (ComputerDetails pc : db.getAllComputers()) {
                if (pc.name != null) {
                    secrets.add(pc.name);
                }
                for (ComputerDetails.AddressTuple a : new ComputerDetails.AddressTuple[]{
                        pc.localAddress, pc.remoteAddress, pc.manualAddress, pc.ipv6Address}) {
                    if (a != null && a.address != null) {
                        secrets.add(a.address);
                    }
                }
            }
        } finally {
            db.close();
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        secrets.add(prefs.getString(WakeOnLanSender.PREF_WOL_HOST, "").trim());
        secrets.addAll(urlSecrets(prefs.getString(WakeOnLanSender.PREF_WOL_URL, "")));
        Collections.sort(secrets, (a, b) -> b.length() - a.length());
        return secrets;
    }

    private static String time(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(ms));
    }

    /** Why Android didn't install a self-update (PackageInstaller status and its message). */
    public static void saveUpdateFailure(Context context, int status, String message) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_UPDATE_FAILURE, time(System.currentTimeMillis()) + ", from build " +
                        BuildConfig.DIANA_BUILD + ", status " + status + ", " + message)
                .apply();
    }

    /** The "Errors" section of the bug report, ready to append. */
    public static String build(Context context) {
        StringBuilder sb = new StringBuilder();

        sb.append("\nLast crash:\n");
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String trace = p.getString(KEY_TRACE, null);
        if (trace == null) {
            sb.append("- none saved\n");
        } else {
            sb.append("- ").append(time(p.getLong(KEY_TIME, 0)))
                    .append(", Lunimbo ").append(p.getString(KEY_VERSION, "?")).append('\n');
            sb.append(sanitize(trace));
        }

        String update = p.getString(KEY_UPDATE_FAILURE, null);
        if (update != null) {
            sb.append("- Last update not installed: ").append(sanitize(update)).append('\n');
        }

        decoderCrashes(context, sb);
        exitReasons(context, sb);

        sb.append("\nRecent warnings and errors:\n");
        String log = recentLog();
        sb.append(log.isEmpty() ? "- none\n" : log);
        // If the PC list can't be read this throws, and the report goes without this whole section
        return redact(sb.toString(), pcSecrets(context));
    }

    private static void decoderCrashes(Context context, StringBuilder sb) {
        try {
            int count = context.getSharedPreferences("DecoderTombstone", 0).getInt("CrashCount", 0);
            if (count > 0) {
                sb.append("- Video decoder crashes in a row: ").append(count).append('\n');
            }
        } catch (Throwable ignored) {}
    }

    private static void exitReasons(Context context, StringBuilder sb) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            List<ApplicationExitInfo> exits = am.getHistoricalProcessExitReasons(null, 0, MAX_EXITS);
            if (exits.isEmpty()) {
                return;
            }
            sb.append("\nHow the app closed lately:\n");
            for (ApplicationExitInfo e : exits) {
                sb.append("- ").append(time(e.getTimestamp())).append(": ")
                        .append(exitReasonName(e.getReason()));
                String d = e.getDescription();
                if (d != null && !d.isEmpty()) {
                    sb.append(" (").append(sanitize(d.length() > 120 ? d.substring(0, 120) + "..." : d)).append(')');
                }
                sb.append('\n');
            }
        } catch (Throwable ignored) {}
    }

    private static String exitReasonName(int reason) {
        switch (reason) {
            case ApplicationExitInfo.REASON_CRASH: return "Java crash";
            case ApplicationExitInfo.REASON_CRASH_NATIVE: return "native crash";
            case ApplicationExitInfo.REASON_ANR: return "not responding (ANR)";
            case ApplicationExitInfo.REASON_LOW_MEMORY: return "closed for low memory";
            case ApplicationExitInfo.REASON_EXIT_SELF: return "closed normally";
            case ApplicationExitInfo.REASON_USER_REQUESTED: return "closed by the user";
            case ApplicationExitInfo.REASON_USER_STOPPED: return "force stopped";
            case ApplicationExitInfo.REASON_SIGNALED: return "killed by the system";
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE: return "too many resources";
            case ApplicationExitInfo.REASON_DEPENDENCY_DIED: return "dependency died";
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: return "failed to start";
            case ApplicationExitInfo.REASON_PERMISSION_CHANGE: return "permission changed";
            case ApplicationExitInfo.REASON_OTHER: return "other";
            default: return "unknown (" + reason + ")";
        }
    }

    /** The app may read its own log without any permission: warnings and errors only, last lines. */
    private static String recentLog() {
        Process proc = null;
        try {
            proc = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-v", "time", "-t", "800", "*:W"});
            ArrayDeque<String> last = new ArrayDeque<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.startsWith("---------")) {
                        continue;
                    }
                    if (line.length() > 220) {
                        line = line.substring(0, 220) + "...";
                    }
                    last.addLast(line);
                    if (last.size() > MAX_LOG_LINES) {
                        last.removeFirst();
                    }
                }
            }
            StringBuilder sb = new StringBuilder();
            for (String line : last) {
                sb.append(sanitize(line)).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            if (proc != null) {
                proc.destroy();
            }
        }
    }
}
