package com.limelight.profiles;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.widget.Toast;

import com.limelight.utils.TvFocus;
import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;

import java.util.List;
import java.util.UUID;

/**
 * Optional per-PC profile choice: one profile for the home network and another for the
 * Internet. Applied right before a stream starts. PCs without a choice keep whatever
 * profile is active, so nothing changes for users who don't set this up.
 */
public class AutoProfileSwitcher {
    private static final String PREFS = "diana_auto_profiles";
    // Stored value meaning "general settings, no profile"
    private static final String NO_PROFILE = "none";

    private static String key(String pcUuid, boolean remote) {
        return pcUuid + (remote ? ":remote" : ":local");
    }

    public static void apply(Activity activity, ComputerDetails computer) {
        if (computer == null || computer.uuid == null) {
            return;
        }
        boolean remote = isRemote(activity, computer);
        String wanted = prefs(activity).getString(key(computer.uuid, remote), null);
        if (wanted == null) {
            return;
        }

        ProfilesManager pm = ProfilesManager.getInstance();
        SettingsProfile active = pm.getActive();
        UUID target = null;
        if (!NO_PROFILE.equals(wanted)) {
            try {
                target = UUID.fromString(wanted);
            } catch (IllegalArgumentException e) {
                return;
            }
            if (!exists(pm, target)) {
                // The profile was deleted: forget the choice
                prefs(activity).edit().remove(key(computer.uuid, remote)).apply();
                return;
            }
        }
        UUID current = active == null ? null : active.getUuid();
        if (target == null ? current == null : target.equals(current)) {
            return;
        }

        pm.setActive(target);
        String name = target == null ? activity.getString(R.string.auto_profile_none) : pm.getActiveName();
        Toast.makeText(activity, activity.getString(remote ? R.string.auto_profile_applied_remote :
                R.string.auto_profile_applied_local, name), Toast.LENGTH_SHORT).show();
    }

    /** Same idea as the stream's own LAN/Internet detection, but without network I/O. */
    static boolean isRemote(Context context, ComputerDetails computer) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm != null ? cm.getActiveNetwork() : null;
            NetworkCapabilities caps = n != null ? cm.getNetworkCapabilities(n) : null;
            if (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))) {
                return true;
            }
        }
        if (computer.activeAddress == null) {
            return false;
        }
        String addr = computer.activeAddress.address;
        if (computer.localAddress != null && addr.equals(computer.localAddress.address)) {
            return false;
        }
        return !isPrivateLiteral(addr);
    }

    static boolean isPrivateLiteral(String a) {
        String s = a.toLowerCase();
        if (s.contains(":")) {
            // IPv6 literal: link-local or unique local
            return s.startsWith("fe80:") || s.startsWith("fc") || s.startsWith("fd") || s.equals("::1");
        }
        if (s.startsWith("10.") || s.startsWith("192.168.") || s.startsWith("127.") || s.startsWith("169.254.")) {
            return true;
        }
        if (s.startsWith("172.")) {
            String[] p = s.split("\\.");
            try {
                int second = Integer.parseInt(p[1]);
                return second >= 16 && second <= 31;
            } catch (Exception e) {
                return false;
            }
        }
        return s.endsWith(".local");
    }

    private static boolean exists(ProfilesManager pm, UUID uuid) {
        for (SettingsProfile p : pm.getProfiles()) {
            if (p.getUuid().equals(uuid)) {
                return true;
            }
        }
        return false;
    }

    /** Settings dialog, opened from the PC's long-press menu. */
    public static void showConfigDialog(Activity activity, ComputerDetails computer) {
        List<SettingsProfile> profiles = ProfilesManager.getInstance().getProfiles();
        if (profiles.isEmpty()) {
            Toast.makeText(activity, R.string.auto_profile_no_profiles, Toast.LENGTH_LONG).show();
            return;
        }
        String[] items = new String[] {
                activity.getString(R.string.auto_profile_local, describe(activity, computer.uuid, false)),
                activity.getString(R.string.auto_profile_remote, describe(activity, computer.uuid, true)),
        };
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.auto_profile_title, computer.name))
                .setItems(items, (d, which) -> pick(activity, computer, which == 1))
                .setNegativeButton(android.R.string.ok, null)
                .show());
    }

    private static void pick(Activity activity, ComputerDetails computer, boolean remote) {
        List<SettingsProfile> profiles = ProfilesManager.getInstance().getProfiles();
        String[] names = new String[profiles.size() + 2];
        String[] values = new String[profiles.size() + 2];
        names[0] = activity.getString(R.string.auto_profile_dont_change);
        values[0] = null;
        names[1] = activity.getString(R.string.auto_profile_none);
        values[1] = NO_PROFILE;
        for (int i = 0; i < profiles.size(); i++) {
            names[i + 2] = profiles.get(i).getName();
            values[i + 2] = profiles.get(i).getUuid().toString();
        }
        String current = prefs(activity).getString(key(computer.uuid, remote), null);
        int checked = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
            }
        }
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(remote ? R.string.auto_profile_remote_title : R.string.auto_profile_local_title)
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    SharedPreferences.Editor e = prefs(activity).edit();
                    if (values[which] == null) {
                        e.remove(key(computer.uuid, remote));
                    } else {
                        e.putString(key(computer.uuid, remote), values[which]);
                    }
                    e.apply();
                    d.dismiss();
                    showConfigDialog(activity, computer);
                })
                .show());
    }

    private static String describe(Context context, String pcUuid, boolean remote) {
        String v = prefs(context).getString(key(pcUuid, remote), null);
        if (v == null) {
            return context.getString(R.string.auto_profile_dont_change);
        }
        if (NO_PROFILE.equals(v)) {
            return context.getString(R.string.auto_profile_none);
        }
        for (SettingsProfile p : ProfilesManager.getInstance().getProfiles()) {
            if (p.getUuid().toString().equals(v)) {
                return p.getName();
            }
        }
        return context.getString(R.string.auto_profile_dont_change);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
