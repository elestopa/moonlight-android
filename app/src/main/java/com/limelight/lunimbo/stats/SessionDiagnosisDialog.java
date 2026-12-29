package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.format.DateUtils;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.net.NetCheckDialog;
import com.limelight.lunimbo.setup.DeviceSetup;
import com.limelight.lunimbo.setup.OptimizedPresets;
import com.limelight.lunimbo.stats.SessionDiagnosis.Cause;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.preferences.StreamSettings;
import com.limelight.profiles.ProfilesManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Tells what held a stream back and what to do about it ({@link SessionDiagnosis}): after the first
 * try, after a stream that went badly, and whenever the person asks with the reports button.
 * Nothing changes unless they accept.
 */
public final class SessionDiagnosisDialog {
    private SessionDiagnosisDialog() {}

    /** Called when the message closes. left: it opened something else, so don't show more on top. */
    interface OnClosed {
        void closed(boolean left);
    }

    /** A change that gets rid of the problem with one press. */
    private static final class Fix {
        final Map<String, ?> values;
        final String button;

        Fix(Map<String, ?> values, String button) {
            this.values = values;
            this.button = button;
        }
    }

    // ---- When ----

    /** The answer to the first try: always something, good or bad. */
    static void showFirstTry(Activity activity, SessionStats.Session s, Cause cause, OnClosed onClosed) {
        Fix fix = fix(activity, s, cause);
        snooze(activity, s, cause, topic(s, cause, fix));
        show(activity, s, cause, fix, null, false, asksForReport(cause), onClosed, null);
    }

    /** After a stream that went badly, without repeating the same cause every time. True if it showed. */
    static boolean maybeShowFault(Activity activity, SessionStats.Session s) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        Cause cause = SessionDiagnosis.of(s);
        if (!prefs.getBoolean(SessionStats.ADVICE_PREF_STRING, true) || !SessionDiagnosis.isFault(cause) ||
                cause == Cause.PC && prefs.getBoolean(SessionStats.PC_FPS_NEVER_PREF, false)) {
            return false;
        }
        Fix fix = fix(activity, s, cause);
        if (cause == Cause.UNEVEN_NETWORK && fix == null && !SessionDiagnosis.stopsOnTheWay(s)) {
            // The frame pacing was already changed
            return false;
        }
        if (!SessionVerdict.quietOver(SessionStats.readSnooze(prefs, dayKey(cause)), System.currentTimeMillis())) {
            LimeLog.info("SessionDiagnosis: " + cause + ", not shown: told today");
            return false;
        }
        // It went well before changing the settings: going back says more than any other advice,
        // also if this cause was told recently: the settings may have changed since
        Map<String, Object> back = GoodSettings.changes(activity, s, cause);
        if (back != null && SessionStats.snoozeOver(SessionStats.load(prefs), SessionStats.readSnooze(prefs, GoodSettings.TOPIC))) {
            snooze(activity, s, cause, GoodSettings.TOPIC);
            GoodSettings.show(activity, s, back);
            return true;
        }
        String topic = topic(s, cause, fix);
        if (!SessionStats.snoozeOver(SessionStats.load(prefs), SessionStats.readSnooze(prefs, topic))) {
            LimeLog.info("SessionDiagnosis: " + cause + ", not shown: told recently");
            return false;
        }
        // Asking for a report keeps the same pace as those questions. The advice doesn't need to wait for it
        boolean askReport = asksForReport(cause) && DeviceReport.takeTurnAfterBadSession(activity);
        snooze(activity, s, cause, topic);
        show(activity, s, cause, fix, null, false, askReport, null, null);
        return true;
    }

    /** The reports button: how the last stream went, whatever it was, and from there the report. */
    public static void showLast(Activity activity) {
        showLast(activity, null);
    }

    /** @param onApplied for Settings, which has to show the new values; null elsewhere */
    public static void showLast(Activity activity, Runnable onApplied) {
        SessionStats.Session s = SessionStats.last(activity);
        if (s == null) {
            DeviceReport.show(activity);
            return;
        }
        Cause cause = SessionDiagnosis.of(s);
        Fix fix = fix(activity, s, cause);
        if (fix == null && offersOneFramePerRefresh(activity, s, cause)) {
            fix = new Fix(PreferenceConfiguration.oneFramePerRefreshOn(), activity.getString(R.string.session_advice_switch));
        }
        // One button is enough: the other fix, if there is one, is the more direct
        Map<String, Object> back = fix == null ? GoodSettings.changes(activity, s, cause) : null;
        show(activity, s, cause, fix, back, true, false, null, onApplied);
    }

    /**
     * Lower bitrate and Balanced are offers of their own, so having
     * seen the plain message doesn't hide them.
     */
    private static String topic(SessionStats.Session s, Cause cause, Fix fix) {
        String name;
        switch (cause) {
            case PC: name = "pcfps:" + s.fps; break;
            // The same offer as SessionNotices makes for a TV
            case OVERLOADED: name = "tvfps:" + s.fps; break;
            case UNEVEN_NETWORK: name = "uneven"; break;
            // The same offer as SessionNotices makes
            case GOOD: name = fix != null ? SessionNotices.MISSED_TOPIC : "cause:GOOD"; break;
            case NETWORK: name = fix != null ? "bitrate" : "cause:NETWORK"; break;
            default: name = "cause:" + cause; break;
        }
        return SessionStats.SNOOZE_PREF_PREFIX + name;
    }

    /** Counts as answered from now on, also if it is closed with Back. */
    private static void snooze(Context context, SessionStats.Session s, Cause cause, String topic) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putLong(topic, s.when)
                .putLong(dayKey(cause), System.currentTimeMillis()).apply();
    }

    /** When a cause was last told, whatever was offered with it. */
    private static String dayKey(Cause cause) {
        return SessionStats.SNOOZE_PREF_PREFIX + "day:" + cause;
    }

    // ---- What to change ----

    /** Null if there is nothing to change with one press, or the settings are no longer those of that stream. */
    private static Fix fix(Context context, SessionStats.Session s, Cause cause) {
        switch (cause) {
            case HANGS:
                return "H.264".equals(s.codec) || SessionNotices.inUse(context, PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING,
                        PreferenceConfiguration.DEFAULT_VIDEO_FORMAT, OptimizedPresets.H264) ? null :
                        new Fix(Collections.singletonMap(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, OptimizedPresets.H264),
                                context.getString(R.string.diagnosis_hangs_button));
            case OVERLOADED:
            case MIXED:
                if (s.fps <= 60 || !SessionNotices.inUse(context, PreferenceConfiguration.FPS_PREF_STRING,
                        PreferenceConfiguration.DEFAULT_FPS, Integer.toString(s.fps))) {
                    return null;
                }
                Map<String, String> back = SessionNotices.backTo60(context, s);
                return new Fix(back, context.getString(back.size() > 1 ?
                        R.string.first_try_use_1440_60 : R.string.first_try_use_60));
            case NETWORK:
                List<SessionStats.Session> history =
                        SessionStats.load(PreferenceManager.getDefaultSharedPreferences(context));
                int bitrate = SessionVerdict.lowerBitrate(history, s);
                // Not if that stream used another one: the game's own, or the one for metered networks
                if (bitrate <= 0 || s.bitrateKbps != ProfilesManager.getInstance().getOverlayingSharedPreferences(context)
                        .getInt(PreferenceConfiguration.BITRATE_PREF_STRING, PreferenceConfiguration.getDefaultBitrate(context))) {
                    return null;
                }
                return new Fix(Collections.singletonMap(PreferenceConfiguration.BITRATE_PREF_STRING, bitrate),
                        context.getString(R.string.diagnosis_use_bitrate, bitrate / 1000));
            case UNEVEN_NETWORK:
                if (!s.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(context))) {
                    return null;
                }
                return new Fix(Collections.singletonMap(PreferenceConfiguration.FRAME_PACING_PREF_STRING, "balanced"),
                        context.getString(R.string.session_advice_switch));
            case GOOD:
                return !SessionNotices.offersBalanced(context, s) ? null :
                        new Fix(Collections.singletonMap(PreferenceConfiguration.FRAME_PACING_PREF_STRING, "balanced"),
                                context.getString(R.string.session_advice_switch));
            default:
                return null;
        }
    }

    /** The offer of {@link SessionNotices}, here for whoever closed that one. Not on top of a worse problem. */
    private static boolean offersOneFramePerRefresh(Context context, SessionStats.Session s, Cause cause) {
        return !SessionDiagnosis.isFault(cause) && cause != Cause.SLOW && !SessionNotices.offersBalanced(context, s) &&
                SessionVerdict.oneFramePerRefreshWouldHelp(s) &&
                PreferenceConfiguration.isOneFramePerRefreshOff(context) &&
                s.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(context));
    }

    /** The frames that shared a refresh, if they were counted, and what that means for the option. */
    private static String sharedRefreshes(Context c, SessionStats.Session s, Cause cause) {
        if (s.sharedRefreshPercent < 0) {
            return "";
        }
        if (s.sharedRefreshPercent < SessionVerdict.SHARED_REFRESH_PERCENT) {
            return "\n\n" + c.getString(R.string.diagnosis_shared_few, s.sharedRefreshPercent);
        }
        return "\n\n" + c.getString(R.string.diagnosis_shared, s.sharedRefreshPercent) +
                (offersOneFramePerRefresh(c, s, cause) ? " " + c.getString(R.string.diagnosis_shared_offer) : "");
    }

    // ---- What it says ----

    private static String title(Context c, SessionStats.Session s, Cause cause, Fix fix) {
        switch (cause) {
            case EARLY:
            case TOO_SHORT: return c.getString(R.string.diagnosis_short_title);
            case OVERLOADED: return c.getString(keptUpBefore(c, s) ?
                            R.string.diagnosis_fell_behind_title : R.string.diagnosis_overloaded_title,
                    DeviceSetup.resolutionLabel(s.resolution), s.fps);
            case HANGS: return c.getString(R.string.diagnosis_hangs_title);
            case MIXED: return c.getString(R.string.diagnosis_mixed_title);
            case NETWORK: return c.getString(fix != null ?
                    R.string.diagnosis_network_again_title : R.string.diagnosis_network_title);
            case PC: return c.getString(R.string.diagnosis_pc_title, s.flow.sentFps, s.fps);
            case SCREEN: return c.getString(R.string.diagnosis_screen_title, Math.round(s.displayHz));
            case DEVICE: return c.getString(R.string.diagnosis_device_title);
            case UNEVEN_NETWORK: return c.getString(R.string.diagnosis_uneven_title);
            case UNCLEAR: return c.getString(R.string.diagnosis_unclear_title);
            case PC_PAUSES: return c.getString(R.string.diagnosis_pc_pauses_title);
            case LATE_NETWORK: return c.getString(R.string.diagnosis_late_network_title);
            case ENDED_WELL: return c.getString(R.string.diagnosis_ended_well_title);
            case DIPS: return c.getString(R.string.diagnosis_dips_title);
            case ALMOST: return c.getString(R.string.diagnosis_almost_title);
            case SLOW: return c.getString(R.string.diagnosis_slow_title);
            default: return c.getString(SessionNotices.offersBalanced(c, s) ?
                    R.string.session_missed_title : R.string.diagnosis_good_title);
        }
    }

    /** Only where more fps were measured to lower the delay. Whether the game already does it can't be known. */
    private static String frameGeneration(Context c, SessionStats.Session s) {
        float[] ms = SessionVerdict.highFpsGain(SessionStats.load(PreferenceManager.getDefaultSharedPreferences(c)), s);
        return ms == null ? "" : "\n\n" + c.getString(R.string.diagnosis_pc_frame_generation, s.fps,
                Math.round(ms[0]), Math.round(ms[1]));
    }

    private static String message(Context c, SessionStats.Session s, Cause cause, Fix fix) {
        int shown = Math.min(s.fps, s.flow.shownFps > 0 ? s.flow.shownFps : s.flow.receivedFps);
        int slowest = Math.round(SessionVerdict.deviceDelayMs(s));
        switch (cause) {
            case TOO_SHORT:
                return c.getString(R.string.diagnosis_short);
            case EARLY:
                return c.getString(R.string.diagnosis_early, s.flow.sentFps, s.fps);
            case OVERLOADED:
                return c.getString(SessionDiagnosis.losesFrames(s) ?
                        R.string.diagnosis_overloaded_lost : R.string.diagnosis_overloaded, slowest) + "\n\n" +
                        c.getString(fix == null ? keptUpBefore(c, s) ?
                                R.string.diagnosis_fell_behind : R.string.first_try_overloaded_lower : fix.values.size() > 1 ?
                                R.string.first_try_overloaded_1440 : R.string.first_try_overloaded_60);
            case HANGS:
                return c.getString(R.string.diagnosis_hangs, s.hangs) + "\n\n" + c.getString(fix != null ?
                        R.string.diagnosis_hangs_h264 : R.string.first_try_overloaded_lower);
            case MIXED:
                return lost(c, s) + " " + c.getString(R.string.diagnosis_mixed, slowest) + "\n\n" +
                        c.getString(fix != null ? R.string.diagnosis_mixed_60 : R.string.first_try_overloaded_lower);
            case NETWORK:
                if (fix != null) {
                    return c.getString(R.string.diagnosis_network_again, s.lostPercent, Math.round(s.bitrateKbps / 1000f),
                            (Integer) fix.values.get(PreferenceConfiguration.BITRATE_PREF_STRING) / 1000);
                }
                return lost(c, s) + "\n\n" + networkAdvice(c, s);
            case PC:
                return c.getString(R.string.diagnosis_pc) + "\n\n" + (SessionDiagnosis.pcSendsMoreAtTimes(s) ?
                        c.getString(R.string.diagnosis_pc_at_times, Math.min(s.fps, s.flow.sentHighFps)) :
                        c.getString(SessionVerdict.worthTrying60(s) ?
                                R.string.diagnosis_pc_try_60 : R.string.diagnosis_pc_game, s.fps)) + frameGeneration(c, s) + pausesToo(c, s);
            case SCREEN:
                return c.getString(R.string.diagnosis_screen, s.flow.receivedFps, shown);
            case DEVICE:
                return c.getString(R.string.diagnosis_device, s.flow.receivedFps, shown);
            case UNEVEN_NETWORK:
                return (c.getString(R.string.diagnosis_uneven, Math.round(s.rttVarMs),
                        SessionStats.pacingName(c, "latency"), SessionStats.pacingName(c, "balanced")) +
                        // Balanced hides small jumps, not a picture that stops
                        (SessionDiagnosis.stopsOnTheWay(s) ? "\n\n" + c.getString(R.string.diagnosis_uneven_paused,
                                s.flow.pauses, s.flow.longestPauseMs / 1000f,
                                SessionStats.pacingName(c, "balanced")) + " " + networkAdvice(c, s) + "\n\n" : " ") +
                        (fix != null ? c.getString(R.string.diagnosis_uneven_switch,
                                SessionStats.pacingName(c, "balanced")) : "")).trim();
            case UNCLEAR:
                return c.getString(R.string.diagnosis_unclear, s.flow.pauses, s.flow.longestPauseMs / 1000f) + "\n\n" +
                        c.getString("ethernet".equals(s.network) ?
                                R.string.diagnosis_unclear_cable : R.string.diagnosis_unclear_wifi);
            case PC_PAUSES:
                return c.getString(R.string.diagnosis_pc_pauses, s.flow.pauses, s.flow.longestPauseMs / 1000f);
            case LATE_NETWORK:
                return c.getString(R.string.diagnosis_late_network, s.flow.pauses, s.flow.longestPauseMs / 1000f) + "\n\n" +
                        networkAdvice(c, s);
            case ENDED_WELL:
                return c.getString(R.string.diagnosis_ended_well, Math.min(s.fps, s.flow.endingFps()), s.fps);
            case DIPS:
                return c.getString(R.string.diagnosis_dips, s.flow.receivedLowFps, s.flow.sentFps);
            case ALMOST:
                return c.getString(R.string.diagnosis_almost, s.flow.sentFps, s.fps);
            case SLOW:
                return c.getString(R.string.diagnosis_slow, Math.round(s.latencyMs));
            default:
                if (SessionVerdict.highFpsFineOnTv(s)) {
                    return c.getString(R.string.diagnosis_good_tv, Math.round(s.displayHz), s.fps, Math.round(s.latencyMs));
                }
                if (SessionNotices.offersBalanced(c, s)) {
                    return SessionNotices.missedFrames(c, s);
                }
                if (SessionVerdict.delayFromFewFrames(s)) {
                    // Android didn't tell which frames it showed, and the delay is only that of the few it told about
                    return c.getString(R.string.diagnosis_good_untold, shown, s.fps);
                }
                return c.getString(s.toScreen == 0 ? R.string.diagnosis_good_unseen : R.string.diagnosis_good,
                        shown, s.fps, Math.round(s.latencyMs));
        }
    }

    /** The pauses of a stream that was also short of fps from the PC, which say nothing about the network. */
    private static String pausesToo(Context c, SessionStats.Session s) {
        Cause pauses = SessionDiagnosis.pausesToo(s);
        if (pauses == null) {
            return "";
        }
        int text = pauses == Cause.PC_PAUSES ? R.string.diagnosis_pc_paused_too : pauses == Cause.LATE_NETWORK ?
                R.string.diagnosis_pc_late_too : R.string.diagnosis_pc_unclear_too;
        return "\n\n" + c.getString(text, s.flow.pauses, s.flow.longestPauseMs / 1000f) +
                (pauses == Cause.LATE_NETWORK ? " " + networkAdvice(c, s) : "");
    }

    /** The same settings went well here before, so the message can't say that this device isn't able to. */
    private static boolean keptUpBefore(Context c, SessionStats.Session s) {
        return SessionVerdict.keptUpBefore(SessionStats.load(PreferenceManager.getDefaultSharedPreferences(c)), s);
    }

    private static String networkAdvice(Context c, SessionStats.Session s) {
        return c.getString(s.remote || "mobile".equals(s.network) ?
                R.string.diagnosis_network_away : "ethernet".equals(s.network) ?
                R.string.diagnosis_network_cable : R.string.diagnosis_network_wifi);
    }

    /** Pauses without lost frames: a report helps to find out why. */
    private static boolean asksForReport(Cause cause) {
        return cause == Cause.UNCLEAR || cause == Cause.PC_PAUSES || cause == Cause.LATE_NETWORK;
    }

    /**
     * The Wi-Fi at home may be behind it, so telling how to find out and what to change helps. Away from
     * home the router is somebody else's.
     */
    private static boolean mayBeHomeWifi(SessionStats.Session s, Cause cause) {
        if (s.remote || "mobile".equals(s.network) || "ethernet".equals(s.network)) {
            return false;
        }
        switch (cause) {
            case NETWORK:
            case LATE_NETWORK:
            case UNCLEAR:
                return true;
            case UNEVEN_NETWORK:
            case PC:
                return SessionDiagnosis.stopsOnTheWay(s);
            default:
                return false;
        }
    }

    /** What went missing. A small percentage sounds harmless when it came in cuts, so then only the cuts. */
    private static String lost(Context c, SessionStats.Session s) {
        int cuts = s.flow.pausesWithLoss;
        if (cuts < 2) {
            return c.getString(R.string.diagnosis_lost, s.lostPercent);
        }
        return s.lostPercent < 1 ? c.getString(R.string.diagnosis_cuts, cuts) :
                c.getString(R.string.diagnosis_cuts_lost, cuts, s.lostPercent);
    }

    /** Whether Settings is where the advice is followed. */
    private static boolean settingsHelp(SessionStats.Session s, Cause cause) {
        switch (cause) {
            case HANGS:
            case OVERLOADED:
            case MIXED:
            case SCREEN:
            case DEVICE:
            case SLOW:
                return true;
            case NETWORK:
                return s.remote || "mobile".equals(s.network);
            default:
                return false;
        }
    }

    // ---- How ----

    /** @param back the settings of when it went well ({@link GoodSettings}), offered if there is no fix; or null */
    private static void show(Activity activity, SessionStats.Session s, Cause cause, Fix fix, Map<String, Object> back,
                             boolean asked, boolean askReport, OnClosed onClosed, Runnable onApplied) {
        LimeLog.info("SessionDiagnosis: " + cause + (fix != null ? ", offering " + fix.values : "") + ", " + s.flow.text());
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        String message = message(activity, s, cause, fix);
        // The texts above depend on the fix, so this one only takes its button
        Fix press = back == null ? fix : new Fix(back, activity.getString(R.string.good_settings_button));
        if (back != null) {
            message += "\n\n" + GoodSettings.describe(activity, s, back);
        }
        if (askReport) {
            message += "\n\n" + activity.getString(R.string.diagnosis_report_helps);
        }
        if (asked) {
            // It may be from another day
            CharSequence when = System.currentTimeMillis() - s.when < DateUtils.MINUTE_IN_MILLIS ?
                    activity.getString(R.string.diagnosis_now) : DateUtils.getRelativeTimeSpanString(s.when);
            message = activity.getString(R.string.diagnosis_which, when,
                    DeviceSetup.resolutionLabel(s.resolution), s.fps) + "\n\n" + message +
                    sharedRefreshes(activity, s, cause);
        }
        final boolean[] left = {false};
        boolean wifi = mayBeHomeWifi(s, cause);
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(title(activity, s, cause, fix))
                .setMessage(message);
        if (press != null) {
            b.setPositiveButton(press.button, (d, w) -> {
                CodecTestActivity.apply(activity, press.values);
                if (onApplied != null) {
                    onApplied.run();
                }
            }).setNegativeButton(R.string.diagnosis_close, null);
        } else if (askReport) {
            b.setPositiveButton(R.string.title_device_report, (d, w) -> {
                left[0] = true;
                DeviceReport.showStutter(activity);
            }).setNegativeButton(R.string.diagnosis_close, null);
        } else if (cause == Cause.PC && !asked) {
            b.setPositiveButton(R.string.diagnosis_close, null)
                    .setNegativeButton(R.string.diagnosis_pc_fine, (d, w) ->
                            prefs.edit().putLong(topic(s, cause, null), SessionStats.SNOOZE_FOREVER).apply());
        } else if (wifi) {
            b.setPositiveButton(R.string.diagnosis_wifi_button, (d, w) -> {
                left[0] = true;
                showWifiGuide(activity);
            }).setNegativeButton(R.string.diagnosis_close, null);
        } else if (cause == Cause.TOO_SHORT && onApplied == null) {
            // It needs neither the PC nor the network, so it helps whoever gave up at once
            b.setPositiveButton(R.string.presets_measure, (d, w) -> {
                left[0] = true;
                activity.startActivity(new Intent(activity, CodecTestActivity.class));
            }).setNegativeButton(R.string.diagnosis_close, null);
        } else if (settingsHelp(s, cause) && onApplied == null) {
            b.setPositiveButton(R.string.first_try_settings, (d, w) -> {
                left[0] = true;
                activity.startActivity(new Intent(activity, StreamSettings.class));
            }).setNegativeButton(R.string.diagnosis_close, null);
        } else {
            b.setPositiveButton(R.string.diagnosis_close, null);
        }
        if (asked) {
            b.setNeutralButton(R.string.title_device_report, (d, w) -> DeviceReport.show(activity));
        } else {
            b.setNeutralButton(R.string.report_more, (d, w) -> {
                left[0] = true;
                more(activity, prefs, wifi);
            });
        }
        AlertDialog dialog = b.create();
        // Seen closing by itself seconds after leaving a stream, with the app and the screen still alive: a
        // stray touch around it is the likely reason. Back still closes it, and says so in the log as a
        // warning because the report only carries those.
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(d -> LimeLog.warning("SessionDiagnosis: closed with Back"));
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.setOnDismissListener(d -> {
            if (onClosed != null) {
                onClosed.closed(left[0]);
            }
        });
        dialog.show();
        TvFocus.style(dialog);
    }

    /** How to tell whether it's the Wi-Fi, and what to change from the easiest to the hardest. */
    public static void showWifiGuide(Activity activity) {
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(R.string.diagnosis_wifi_title)
                .setMessage(R.string.diagnosis_wifi_guide);
        if (NetCheckDialog.knowsPc()) {
            b.setPositiveButton(R.string.net_check_button, (d, w) -> NetCheckDialog.startWithLastPc(activity))
                    .setNegativeButton(R.string.diagnosis_close, null);
        } else {
            b.setPositiveButton(R.string.diagnosis_close, null);
        }
        TvFocus.style(b.show());
    }

    private static void more(Activity activity, SharedPreferences prefs, boolean wifi) {
        List<String> options = new ArrayList<>();
        options.add(activity.getString(R.string.title_device_report));
        options.add(activity.getString(R.string.session_advice_never));
        if (wifi) {
            options.add(activity.getString(R.string.diagnosis_wifi_button));
        }
        TvFocus.style(new AlertDialog.Builder(activity)
                .setItems(options.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        DeviceReport.show(activity);
                    } else if (which == 2) {
                        showWifiGuide(activity);
                    } else {
                        prefs.edit().putBoolean(SessionStats.ADVICE_PREF_STRING, false).apply();
                    }
                })
                .show());
    }
}
