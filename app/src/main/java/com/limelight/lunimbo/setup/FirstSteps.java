package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limelight.R;
import com.limelight.lunimbo.net.ConnectHelpDialog;
import com.limelight.lunimbo.ui.ShortcutsHelp;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.update.PackageMigration;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.utils.HelpLauncher;

import java.util.ArrayList;
import java.util.List;

/**
 * "First steps": where to begin, in four steps. Opens by itself once on a new install, in place of
 * the {@link DeviceSetup} summary, and whenever the person wants from the book button on the main
 * screen. The rest of the help hangs from its "More" button.
 */
public final class FirstSteps {
    private FirstSteps() {}

    private static final int[][] STEPS = {
            {R.string.first_steps_pc_title, R.string.first_steps_pc},
            {R.string.first_steps_play_title, R.string.first_steps_play},
            {R.string.first_steps_result_title, R.string.first_steps_result},
            {R.string.first_steps_measure_title, R.string.first_steps_measure},
    };

    /** False for whoever updates, or comes from Diana: they already know their way around. */
    public static boolean isNewInstall(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.firstInstallTime == info.lastUpdateTime && !PackageMigration.hadOldApp(context);
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * A name people know this device by ("POCO X6 Pro"), or null if all it gives is a code
     * ("2311DRK48G", "AFTKA"). The one in Android's own settings comes first: on many phones the
     * model is only a code.
     */
    static String commonName(String deviceName, String model) {
        for (String name : new String[] {deviceName, model}) {
            name = name != null ? name.trim() : "";
            // Codes come as a single word, sometimes after the brand ("Xiaomi 2311DRK48G")
            boolean code = !name.contains(" ") ||
                    model != null && !model.trim().contains(" ") && name.endsWith(model.trim());
            if (!code && name.length() <= 40) {
                return name;
            }
        }
        return null;
    }

    /** The guide, opened with the book button. */
    public static void show(Activity activity) {
        show(activity, false);
    }

    static void show(final Activity activity, final boolean firstRun) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        String name = commonName(Settings.Global.getString(activity.getContentResolver(), "device_name"), Build.MODEL);
        String device = name != null ? " (" + name + ")" : "";
        String video = DeviceSetup.videoInUse(activity);
        SpannableStringBuilder steps = new SpannableStringBuilder();
        for (int i = 0; i < STEPS.length; i++) {
            int start = steps.length();
            steps.append(String.valueOf(i + 1)).append(". ").append(activity.getString(STEPS[i][0]));
            steps.setSpan(new StyleSpan(Typeface.BOLD), start, steps.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            // Only step 2 has gaps to fill in; the others ignore the arguments
            steps.append('\n').append(activity.getString(STEPS[i][1], device, video)).append("\n\n");
        }
        steps.append(activity.getString(R.string.first_steps_again));

        // Scrolls with the D-pad where it doesn't fit, like DeviceSetup
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        TextView text = new TextView(activity);
        text.setText(steps);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setPadding(pad, pad / 2, pad, pad / 2);
        text.setFocusable(false);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(text);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(firstRun ? R.string.first_steps_welcome : R.string.first_steps_title)
                .setView(scroll)
                .setPositiveButton(firstRun ? R.string.first_steps_start : R.string.first_steps_close, null)
                .setNeutralButton(R.string.first_steps_more, (d, w) -> more(activity, firstRun))
                .create();
        if (firstRun) {
            // It opens by itself only once: a stray touch must not lose it
            dialog.setCanceledOnTouchOutside(false);
        }
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
        // Some TVs (TCL, Realtek) leave nothing focused after onShow: ask again once laid out
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (ok != null) {
            ok.post(() -> DeviceSetup.focusPositive(dialog));
        }
    }

    private static void more(final Activity activity, final boolean firstRun) {
        List<String> names = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        names.add(activity.getString(R.string.pc_guide_title));
        actions.add(() -> NewPcHelp.showPcGuide(activity));
        // That web page can't be fully used with a Fire TV remote, so it was already hidden there
        if (!DeviceClass.isFireTv(activity)) {
            names.add(activity.getString(R.string.first_steps_pc_guide));
            actions.add(() -> HelpLauncher.launchSetupGuide(activity));
        }
        names.add(activity.getString(R.string.connect_help_menu));
        actions.add(() -> ConnectHelpDialog.startWithoutPc(activity));
        names.add(activity.getString(R.string.first_steps_settings));
        actions.add(() -> DeviceSetup.show(activity));
        names.add(activity.getString(R.string.prepare_title));
        actions.add(() -> PrepareDialog.show(activity, null, null));
        names.add(activity.getString(R.string.presets_measure));
        actions.add(() -> activity.startActivity(new Intent(activity, CodecTestActivity.class)));
        names.add(activity.getString(R.string.shortcuts_help_title));
        actions.add(() -> ShortcutsHelp.show(activity));

        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(R.string.first_steps_more)
                .setItems(names.toArray(new String[0]), (d, which) -> actions.get(which).run())
                // Back returns to the guide
                .setOnCancelListener(d -> show(activity, firstRun))
                .show());
    }
}
