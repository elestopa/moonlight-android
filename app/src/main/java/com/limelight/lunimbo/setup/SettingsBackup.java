package com.limelight.lunimbo.setup;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.limelight.profiles.ProfilesManager;
import com.limelight.lunimbo.update.PackageMigration;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Exports every app setting (stream settings, profiles, on-screen controls, key maps,
 * per-PC choices) to one JSON file and imports it back. Paired PCs and the pairing key are
 * left out on purpose: pairing again takes a few seconds and keeps the key on the device.
 */
public class SettingsBackup {
    private static final int VERSION = 1;

    // Device-specific or internal state that shouldn't travel to another device
    private static final List<String> EXCLUDED = Arrays.asList(
            "DecoderTombstone", "GlPreferences", "diana_update_checker",
            "diana_update_checker_120", "diana_stream_mode", "diana_self_updater",
            "diana_package_migration", "decoder_low_latency", "crash_log", "device_report", "codec_test");

    // The same inside the main settings: what was measured on this device, what it still has to
    // send and what it already said. An import leaves the ones here as they are.
    private static final List<String> DEVICE_KEYS = Arrays.asList(
            "lunimbo_good_settings",
            "diana_session_history_v1", "diana_session_advice_pending", "diana_first_try",
            "diana_anonymous_stats_queue", "diana_stats_last_status", "diana_stats_ping_day",
            "diana_stats_ping_week", "diana_stats_ping_month", "lunimbo_stats_one_refresh_use", "diana_home_recents", "performance_log",
            "lunimbo_notice_last", "lunimbo_120_offered", "lunimbo_120_output_offered", "lunimbo_4k_offered", "lunimbo_codec_offered", "lunimbo_last_session",
            "lunimbo_net_check", "lunimbo_prepare_waiting", "lunimbo_prepare_tries", "lunimbo_prepare_partial", "lunimbo_prefers_smooth",
            "lunimbo_prepare_undo", "lunimbo_prepare_applied", "lunimbo_prepare_since", "lunimbo_prepare_shared", "lunimbo_prepare_share_with_stats");
    private static final String SNOOZE_PREFIX = "diana_session_advice_snooze:";

    public static final String FILE_NAME = "diana-ajustes.json";

    static boolean belongsToDevice(String key) {
        return DEVICE_KEYS.contains(key) || key.startsWith(SNOOZE_PREFIX);
    }

    public static void export(Context context, OutputStream out) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "diana");
        root.put("version", VERSION);

        JSONObject files = new JSONObject();
        for (String name : prefFileNames(context)) {
            Map<String, ?> all = context.getSharedPreferences(name, Context.MODE_PRIVATE).getAll();
            JSONObject entries = new JSONObject();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                if (belongsToDevice(e.getKey())) continue;
                Object v = e.getValue();
                JSONObject typed = new JSONObject();
                if (v instanceof Boolean) typed.put("t", "b");
                else if (v instanceof Integer) typed.put("t", "i");
                else if (v instanceof Long) typed.put("t", "l");
                else if (v instanceof Float) typed.put("t", "f");
                else if (v instanceof String) typed.put("t", "s");
                else if (v instanceof Set) {
                    typed.put("t", "ss");
                    v = new JSONArray((Set<?>) v);
                } else continue;
                typed.put("v", v instanceof Float ? ((Float) v).doubleValue() : v);
                entries.put(e.getKey(), typed);
            }
            files.put(name, entries);
        }
        root.put("prefs", files);

        File profiles = profilesFile(context);
        if (profiles.exists()) {
            root.put("profiles", new String(readAll(new FileInputStream(profiles)), StandardCharsets.UTF_8));
        }

        out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    public static void importFrom(Context context, InputStream in) throws Exception {
        JSONObject root = new JSONObject(new String(readAll(in), StandardCharsets.UTF_8));
        if (!"diana".equals(root.optString("app"))) {
            throw new IllegalArgumentException("not a Diana settings file");
        }

        JSONObject files = root.getJSONObject("prefs");
        // Nothing is written until the whole file has been read: a damaged one changes nothing
        List<SharedPreferences.Editor> editors = new ArrayList<>();
        Iterator<String> names = files.keys();
        while (names.hasNext()) {
            String name = names.next();
            if (EXCLUDED.contains(name) || name.contains("/") || name.contains("..")) {
                continue;
            }
            JSONObject entries = files.getJSONObject(name);
            // A backup made in Diana has its main settings under the old package's name
            SharedPreferences prefs = context.getSharedPreferences(
                    PackageMigration.ownPrefsName(context, name), Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = prefs.edit();
            for (String k : prefs.getAll().keySet()) {
                if (!belongsToDevice(k)) ed.remove(k);
            }
            Iterator<String> keys = entries.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                if (belongsToDevice(k)) continue;
                JSONObject typed = entries.getJSONObject(k);
                switch (typed.getString("t")) {
                    case "b": ed.putBoolean(k, typed.getBoolean("v")); break;
                    case "i": ed.putInt(k, typed.getInt("v")); break;
                    case "l": ed.putLong(k, typed.getLong("v")); break;
                    case "f": ed.putFloat(k, (float) typed.getDouble("v")); break;
                    case "s": ed.putString(k, typed.getString("v")); break;
                    case "ss": {
                        JSONArray arr = typed.getJSONArray("v");
                        Set<String> set = new HashSet<>();
                        for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
                        ed.putStringSet(k, set);
                        break;
                    }
                }
            }
            editors.add(ed);
        }
        for (SharedPreferences.Editor ed : editors) {
            ed.commit();
        }

        String profiles = root.optString("profiles", null);
        if (profiles != null && !profiles.isEmpty()) {
            File f = profilesFile(context);
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            try (OutputStream o = new FileOutputStream(f)) {
                o.write(profiles.getBytes(StandardCharsets.UTF_8));
            }
            ProfilesManager.getInstance().load(context);
        }
    }

    /** Fallback location when the device has no file picker (common on Fire TV). */
    public static File fallbackFile(Context context) {
        File dir = context.getExternalFilesDir(null);
        return new File(dir != null ? dir : context.getFilesDir(), FILE_NAME);
    }

    public static void export(Context context, Uri uri) throws Exception {
        try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            export(context, out);
        }
    }

    public static void importFrom(Context context, Uri uri) throws Exception {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            importFrom(context, in);
        }
    }

    private static Set<String> prefFileNames(Context context) {
        Set<String> names = new HashSet<>();
        File dir = new File(context.getApplicationInfo().dataDir, "shared_prefs");
        File[] list = dir.listFiles();
        if (list != null) {
            for (File f : list) {
                String n = f.getName();
                if (!n.endsWith(".xml")) continue;
                n = n.substring(0, n.length() - 4);
                if (EXCLUDED.contains(n) || n.startsWith("WebView") || n.startsWith("com.google")) continue;
                names.add(n);
            }
        }
        return names;
    }

    private static File profilesFile(Context context) {
        return new File(new File(context.getFilesDir(), "profiles"), "profiles.json");
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = i.read(buf)) > 0) bos.write(buf, 0, r);
            return bos.toByteArray();
        }
    }
}
