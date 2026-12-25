package com.limelight.lunimbo.session;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.limelight.R;
import com.limelight.nvstream.http.NvApp;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.lunimbo.ui.TvFocus;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Settings remembered for one game of one PC: resolution, frame rate, bitrate, codec and
 * frame pacing. Each value is optional; whatever is not set comes from the normal settings
 * (which already hold the per-device optimized configuration), so the device stays the base
 * and the game only changes what the user picked for it.
 *
 * Nothing global is written: the values travel to Game in an intent extra and are applied on
 * top of the settings read for that stream only.
 */
public class GameProfiles {
    private static final String PREFS = "diana_game_profiles";

    static final String K_RES = "res";        // "1920x1080"
    static final String K_FPS = "fps";        // 60
    static final String K_BITRATE = "kbps";   // 20000
    static final String K_CODEC = "codec";    // video_format_values
    static final String K_PACING = "pacing";  // video_frame_pacing_values

    // Offered bitrates, in Mbps
    static final int[] BITRATES_MBPS = {5, 10, 15, 20, 30, 40, 50, 60, 80, 100, 150};

    static String key(String pcUuid, int appId) {
        return pcUuid + "|" + appId;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The stored values for this game, or null if it has none. */
    public static JSONObject get(Context context, String pcUuid, int appId) {
        if (pcUuid == null) {
            return null;
        }
        String v = prefs(context).getString(key(pcUuid, appId), null);
        if (v == null) {
            return null;
        }
        try {
            JSONObject o = new JSONObject(v);
            return o.length() == 0 ? null : o;
        } catch (JSONException e) {
            return null;
        }
    }

    public static boolean has(Context context, String pcUuid, int appId) {
        return get(context, pcUuid, appId) != null;
    }

    static void save(Context context, String pcUuid, int appId, JSONObject o) {
        SharedPreferences.Editor e = prefs(context).edit();
        if (o == null || o.length() == 0) {
            e.remove(key(pcUuid, appId));
        } else {
            e.putString(key(pcUuid, appId), o.toString());
        }
        e.apply();
    }

    /** Puts the game's values in the stream intent. */
    public static void addToIntent(Context context, Intent gameIntent, String pcUuid, int appId, String extraName) {
        JSONObject o = get(context, pcUuid, appId);
        if (o != null) {
            gameIntent.putExtra(extraName, o.toString());
        }
    }

    /** Applies the values from the intent extra on top of the settings read for this stream. */
    public static void applyTo(PreferenceConfiguration config, String json) {
        if (json == null) {
            return;
        }
        try {
            applyTo(config, new JSONObject(json));
        } catch (JSONException ignored) {
        }
    }

    public static void applyTo(PreferenceConfiguration config, JSONObject o) {
        if (o == null) {
            return;
        }
        String res = o.optString(K_RES, null);
        if (res != null) {
            try {
                String[] p = res.split("x");
                int w = Integer.parseInt(p[0]);
                int h = Integer.parseInt(p[1]);
                if (w > 0 && h > 0) {
                    config.width = w;
                    config.height = h;
                }
            } catch (Exception ignored) {
            }
        }
        int fps = o.optInt(K_FPS, 0);
        if (fps > 0) {
            config.fps = fps;
        }
        int kbps = o.optInt(K_BITRATE, 0);
        if (kbps > 0) {
            config.bitrate = kbps;
        }
        String codec = o.optString(K_CODEC, null);
        if (codec != null) {
            PreferenceConfiguration.FormatOption f = PreferenceConfiguration.formatFromValue(codec);
            if (f != null) {
                config.videoFormat = f;
            }
        }
        String pacing = o.optString(K_PACING, null);
        if (pacing != null) {
            PreferenceConfiguration.applyFramePacingValue(config, pacing);
        }
    }

    /** The frame pacing value stored in the intent extra, or null. */
    public static String framePacingOf(String json) {
        if (json == null) {
            return null;
        }
        try {
            return new JSONObject(json).optString(K_PACING, null);
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Bitrate for a metered network, in kbps: the one chosen for it, or a quarter of the normal one.
     * It is there to save data, so it never raises the one set for the game.
     */
    public static int meteredBitrate(int normal, int metered, String json) {
        if (metered <= 0) {
            return Math.max(500, normal / 4);
        }
        int game = 0;
        if (json != null) {
            try {
                game = new JSONObject(json).optInt(K_BITRATE, 0);
            } catch (JSONException ignored) {
            }
        }
        return game > 0 ? Math.min(game, metered) : metered;
    }

    /** Short text for the toast shown when a game with its own settings starts. */
    public static String describe(Context context, JSONObject o) {
        StringBuilder sb = new StringBuilder();
        String res = o.optString(K_RES, null);
        if (res != null) {
            sb.append(resName(context, res));
        }
        int fps = o.optInt(K_FPS, 0);
        if (fps > 0) {
            append(sb, fps + " fps");
        }
        int kbps = o.optInt(K_BITRATE, 0);
        if (kbps > 0) {
            append(sb, (kbps / 1000) + " Mbps");
        }
        String codec = o.optString(K_CODEC, null);
        if (codec != null) {
            append(sb, arrayName(context, R.array.video_format_values, R.array.video_format_names, codec));
        }
        String pacing = o.optString(K_PACING, null);
        if (pacing != null) {
            append(sb, arrayName(context, R.array.video_frame_pacing_values, R.array.video_frame_pacing_names, pacing));
        }
        return sb.toString();
    }

    private static void append(StringBuilder sb, String s) {
        if (sb.length() > 0) {
            sb.append(" · ");
        }
        sb.append(s);
    }

    private static String resName(Context context, String res) {
        String n = arrayName(context, R.array.resolution_values, R.array.resolution_names, res);
        return n != null ? n : res;
    }

    private static String arrayName(Context context, int valuesId, int namesId, String value) {
        String[] values = context.getResources().getStringArray(valuesId);
        String[] names = context.getResources().getStringArray(namesId);
        for (int i = 0; i < values.length && i < names.length; i++) {
            if (values[i].equals(value)) {
                return names[i];
            }
        }
        return value;
    }

    /** Toast at launch so it's clear the game's own settings are used. */
    public static void announce(Activity activity, String pcUuid, NvApp app) {
        JSONObject o = get(activity, pcUuid, app.getAppId());
        if (o != null) {
            Toast.makeText(activity, activity.getString(R.string.game_profile_applied,
                    app.getAppName(), describe(activity, o)), Toast.LENGTH_SHORT).show();
        }
    }

    // ---- Dialog, opened from the game's long-press menu --------------------------------------

    public static void showDialog(Activity activity, String pcUuid, NvApp app) {
        if (pcUuid == null) {
            return;
        }
        int appId = app.getAppId();
        JSONObject o = get(activity, pcUuid, appId);
        if (o == null) {
            o = new JSONObject();
        }
        final JSONObject cur = o;
        PreferenceConfiguration base = PreferenceConfiguration.readPreferences(activity);
        String general = activity.getString(R.string.game_profile_general);

        String[] items = new String[] {
                activity.getString(R.string.game_profile_item, activity.getString(R.string.title_resolution_list),
                        cur.has(K_RES) ? resName(activity, cur.optString(K_RES)) : general),
                activity.getString(R.string.game_profile_item, activity.getString(R.string.title_fps_list),
                        cur.has(K_FPS) ? cur.optInt(K_FPS) + " fps" : general),
                activity.getString(R.string.game_profile_item, activity.getString(R.string.title_seekbar_bitrate),
                        cur.has(K_BITRATE) ? (cur.optInt(K_BITRATE) / 1000) + " Mbps" : general),
                activity.getString(R.string.game_profile_item, activity.getString(R.string.title_video_format),
                        cur.has(K_CODEC) ? arrayName(activity, R.array.video_format_values,
                                R.array.video_format_names, cur.optString(K_CODEC)) : general),
                activity.getString(R.string.game_profile_item, activity.getString(R.string.title_frame_pacing),
                        cur.has(K_PACING) ? arrayName(activity, R.array.video_frame_pacing_values,
                                R.array.video_frame_pacing_names, cur.optString(K_PACING)) : general),
                activity.getString(R.string.game_profile_copy_current,
                        resolutionLabel(activity, base) + " · " + Math.round(base.fps) + " fps · " + (base.bitrate / 1000) + " Mbps"),
                activity.getString(R.string.game_profile_clear),
        };

        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.game_profile_title, app.getAppName()))
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            pickString(activity, pcUuid, app, cur, K_RES, R.string.title_resolution_list,
                                    R.array.resolution_names, R.array.resolution_values);
                            break;
                        case 1:
                            pickFps(activity, pcUuid, app, cur);
                            break;
                        case 2:
                            pickBitrate(activity, pcUuid, app, cur);
                            break;
                        case 3:
                            pickString(activity, pcUuid, app, cur, K_CODEC, R.string.title_video_format,
                                    R.array.video_format_names, R.array.video_format_values);
                            break;
                        case 4:
                            pickString(activity, pcUuid, app, cur, K_PACING, R.string.title_frame_pacing,
                                    R.array.video_frame_pacing_names, R.array.video_frame_pacing_values);
                            break;
                        case 5:
                            try {
                                if (!PreferenceConfiguration.isNativeResolution(base.width, base.height)) {
                                    cur.put(K_RES, base.width + "x" + base.height);
                                } else {
                                    cur.remove(K_RES);
                                }
                                cur.put(K_FPS, Math.round(base.fps));
                                cur.put(K_BITRATE, base.bitrate);
                            } catch (JSONException ignored) {
                            }
                            save(activity, pcUuid, appId, cur);
                            Toast.makeText(activity, R.string.game_profile_saved, Toast.LENGTH_SHORT).show();
                            showDialog(activity, pcUuid, app);
                            break;
                        case 6:
                            save(activity, pcUuid, appId, null);
                            Toast.makeText(activity, activity.getString(R.string.game_profile_cleared, app.getAppName()),
                                    Toast.LENGTH_SHORT).show();
                            break;
                    }
                })
                .setNegativeButton(android.R.string.ok, null)
                .show());
    }

    private static String resolutionLabel(Context context, PreferenceConfiguration c) {
        if (PreferenceConfiguration.isNativeResolution(c.width, c.height)) {
            return c.width + "x" + c.height;
        }
        return resName(context, c.width + "x" + c.height);
    }

    private static void pickString(Activity activity, String pcUuid, NvApp app, JSONObject cur, String k,
                                   int titleId, int namesId, int valuesId) {
        String[] names = activity.getResources().getStringArray(namesId);
        String[] values = activity.getResources().getStringArray(valuesId);
        String[] shownNames = new String[names.length + 1];
        String[] shownValues = new String[names.length + 1];
        shownNames[0] = activity.getString(R.string.game_profile_general);
        shownValues[0] = null;
        int checked = 0;
        for (int i = 0; i < names.length; i++) {
            shownNames[i + 1] = names[i];
            shownValues[i + 1] = values[i];
            if (values[i].equals(cur.optString(k, null))) {
                checked = i + 1;
            }
        }
        choose(activity, pcUuid, app, cur, k, titleId, shownNames, shownValues, checked);
    }

    private static void pickFps(Activity activity, String pcUuid, NvApp app, JSONObject cur) {
        String[] names = activity.getResources().getStringArray(R.array.fps_names);
        String[] values = activity.getResources().getStringArray(R.array.fps_values);
        String[] shownNames = new String[names.length + 1];
        Object[] shownValues = new Object[names.length + 1];
        shownNames[0] = activity.getString(R.string.game_profile_general);
        int checked = 0;
        for (int i = 0; i < names.length; i++) {
            shownNames[i + 1] = names[i];
            shownValues[i + 1] = Integer.parseInt(values[i]);
            if (cur.optInt(K_FPS, 0) == Integer.parseInt(values[i])) {
                checked = i + 1;
            }
        }
        choose(activity, pcUuid, app, cur, K_FPS, R.string.title_fps_list, shownNames, shownValues, checked);
    }

    private static void pickBitrate(Activity activity, String pcUuid, NvApp app, JSONObject cur) {
        String[] shownNames = new String[BITRATES_MBPS.length + 1];
        Object[] shownValues = new Object[BITRATES_MBPS.length + 1];
        shownNames[0] = activity.getString(R.string.game_profile_general);
        int checked = 0;
        for (int i = 0; i < BITRATES_MBPS.length; i++) {
            shownNames[i + 1] = BITRATES_MBPS[i] + " Mbps";
            shownValues[i + 1] = BITRATES_MBPS[i] * 1000;
            if (cur.optInt(K_BITRATE, 0) == BITRATES_MBPS[i] * 1000) {
                checked = i + 1;
            }
        }
        choose(activity, pcUuid, app, cur, K_BITRATE, R.string.title_seekbar_bitrate, shownNames, shownValues, checked);
    }

    private static void choose(Activity activity, String pcUuid, NvApp app, JSONObject cur, String k,
                               int titleId, String[] names, Object[] values, int checked) {
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(titleId)
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    if (values[which] == null) {
                        cur.remove(k);
                    } else {
                        try {
                            cur.put(k, values[which]);
                        } catch (JSONException ignored) {
                        }
                    }
                    save(activity, pcUuid, app.getAppId(), cur);
                    d.dismiss();
                    showDialog(activity, pcUuid, app);
                })
                .show());
    }
}
