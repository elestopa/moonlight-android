package com.limelight.preferences;

import static com.limelight.utils.ServerHelper.getActiveDisplay;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.media.MediaCodecInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.app.Activity;
import android.os.Handler;
import android.os.Vibrator;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.fragment.app.DialogFragment;
import androidx.preference.CheckBoxPreference;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;

import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.Range;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.Toast;

import com.google.gson.Gson;
import com.limelight.DebugInfoActivity;
import com.limelight.BuildConfig;
import com.limelight.GameMenu;
import com.limelight.LimeLog;
import com.limelight.PcView;
import com.limelight.R;
import com.limelight.binding.input.virtual_controller.keyboard.KeyBoardControllerConfigurationLoader;
import com.limelight.binding.video.MediaCodecHelper;
import com.limelight.lunimbo.setup.OptimizedPresetsDialog;
import com.limelight.lunimbo.stats.AnonymousStats;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.ui.HomeScreenGames;
import com.limelight.utils.Dialog;
import com.limelight.utils.FileUriUtils;
import com.limelight.lunimbo.setup.FilePicker;
import com.limelight.lunimbo.setup.SettingsBackup;
import com.limelight.utils.PerformanceDataTracker;
import com.limelight.utils.UiHelper;
import org.json.JSONObject;
import java.io.File;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;

public class StreamSettings extends AppCompatActivity {
    private PreferenceConfiguration previousPrefs;
    private int previousDisplayPixelCount;

    private SettingsFragment prefsFragment;

    // HACK for Android 9
    static DisplayCutout displayCutoutP;

    void reloadSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Display.Mode mode = getActiveDisplay(StreamSettings.this, previousPrefs).getMode();
            previousDisplayPixelCount = mode.getPhysicalWidth() * mode.getPhysicalHeight();
        }
        prefsFragment = new SettingsFragment(PreferenceConfiguration.readPreferences(
                this,
                PreferenceManager.getDefaultSharedPreferences(this)
        ));
        getSupportFragmentManager().beginTransaction().replace(
                R.id.stream_settings, prefsFragment
        ).commitAllowingStateLoss();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
//        setTheme(R.style.AppTheme);
        // Don't restore the fragments: SettingsFragment has no empty constructor, so recreating the
        // activity (importing settings, process death) crashed. reloadSettings() adds a new one anyway.
        super.onCreate(null);

        previousPrefs = PreferenceConfiguration.readPreferences(this);

        UiHelper.setLocale(this);

        setContentView(R.layout.activity_stream_settings);

        // When Android recreates a visible activity it keeps the old window, which is already attached,
        // so onAttachedToWindow() is not called and the screen stayed black. On a normal start this
        // runs after onAttachedToWindow() and does nothing.
        getWindow().getDecorView().post(() -> {
            if (prefsFragment == null && !isFinishing() && !isDestroyed()) {
                reloadSettings();
            }
        });

//        UiHelper.notifyNewRootView(this);
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();

        // We have to use this hack on Android 9 because we don't have Display.getCutout()
        // which was added in Android 10.
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.P) {
            // Insets can be null when the activity is recreated on screen rotation
            // https://stackoverflow.com/questions/61241255/windowinsets-getdisplaycutout-is-null-everywhere-except-within-onattachedtowindo
            WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
            if (insets != null) {
                displayCutoutP = insets.getDisplayCutout();
            }
        }

        reloadSettings();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Display.Mode mode = getActiveDisplay(StreamSettings.this, previousPrefs).getMode();

            // If the display's physical pixel count has changed, we consider that it's a new display
            // and we should reload our settings (which include display-dependent values).
            //
            // NB: We aren't using displayId here because that stays the same (DEFAULT_DISPLAY) when
            // switching between screens on a foldable device.
            if (mode.getPhysicalWidth() * mode.getPhysicalHeight() != previousDisplayPixelCount) {
                reloadSettings();
            }
        }
    }

    @Override
    // NOTE: This will NOT be called on Android 13+ with android:enableOnBackInvokedCallback="true"
    public void onBackPressed() {
        finish();

        // Language changes are handled via configuration changes in Android 13+,
        // so manual activity relaunching is no longer required.
        PreferenceConfiguration newPrefs = PreferenceConfiguration.readPreferences(this);
        if (!newPrefs.language.equals(previousPrefs.language)) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                // Restart the PC view to apply UI changes
                Intent intent = new Intent(this, PcView.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent, null);
            } else {
                if (newPrefs.language == PreferenceConfiguration.DEFAULT_LANGUAGE) {
                    Toast.makeText(this, getString(R.string.toast_language_reset), Toast.LENGTH_LONG).show();
                    System.exit(0);
                }
            }
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        private int nativeResolutionStartIndex = Integer.MAX_VALUE;
        private boolean nativeFramerateShown = false;

        private PreferenceConfiguration prevPrefConfig;

        public SettingsFragment(PreferenceConfiguration prefCfg) {
            prevPrefConfig = prefCfg;
        }

        protected SharedPreferences getPrefs() {
            return getPreferenceManager().getSharedPreferences();
        }

        private void setValue(String preferenceKey, String value) {
            ListPreference pref = (ListPreference) findPreference(preferenceKey);

            pref.setValue(value);
        }

        private void appendPreferenceEntry(ListPreference pref, String newEntryName, String newEntryValue) {
            CharSequence[] newEntries = Arrays.copyOf(pref.getEntries(), pref.getEntries().length + 1);
            CharSequence[] newValues = Arrays.copyOf(pref.getEntryValues(), pref.getEntryValues().length + 1);

            // Add the new option
            newEntries[newEntries.length - 1] = newEntryName;
            newValues[newValues.length - 1] = newEntryValue;

            pref.setEntries(newEntries);
            pref.setEntryValues(newValues);
        }

        private void addNativeResolutionEntry(int nativeWidth, int nativeHeight, boolean insetsRemoved, boolean portrait, boolean is_custom) {
            ListPreference pref = (ListPreference) findPreference(PreferenceConfiguration.RESOLUTION_PREF_STRING);

            String newName;

            if (insetsRemoved) {
                newName = getResources().getString(R.string.resolution_prefix_native_fullscreen);
            }
            else {
                newName = is_custom ? getResources().getString(R.string.resolution_prefix_custom) : getResources().getString(R.string.resolution_prefix_native);
            }

            if (PreferenceConfiguration.isSquarishScreen(nativeWidth, nativeHeight)) {
                if (portrait) {
                    newName += " " + getResources().getString(R.string.resolution_prefix_native_portrait);
                }
                else {
                    newName += " " + getResources().getString(R.string.resolution_prefix_native_landscape);
                }
            }

            newName += " ("+nativeWidth+"x"+nativeHeight+")";

            String newValue = nativeWidth+"x"+nativeHeight;

            // Check if the native resolution is already present
            for (CharSequence value : pref.getEntryValues()) {
                if (newValue.equals(value.toString())) {
                    // It is present in the default list, so don't add it again
                    return;
                }
            }

            if (pref.getEntryValues().length < nativeResolutionStartIndex) {
                nativeResolutionStartIndex = pref.getEntryValues().length;
            }
            appendPreferenceEntry(pref, newName, newValue);
        }

        private void addNativeResolutionEntries(int nativeWidth, int nativeHeight, boolean insetsRemoved, boolean is_custom) {
            if (PreferenceConfiguration.isSquarishScreen(nativeWidth, nativeHeight)) {
                addNativeResolutionEntry(nativeHeight, nativeWidth, insetsRemoved, true, is_custom);
            }
            addNativeResolutionEntry(nativeWidth, nativeHeight, insetsRemoved, false, is_custom);
        }

        private void addNativeFrameRateEntry(float framerate, boolean is_custom) {
            if (!is_custom) {
                framerate = Math.round(framerate);
                if (framerate == 0) {
                    return;
                }
            }

            ListPreference pref = (ListPreference) findPreference(PreferenceConfiguration.FPS_PREF_STRING);
            String fpsValue = is_custom ? Float.toString(framerate) : Integer.toString(Math.round(framerate));
            String fpsName = (is_custom ? getResources().getString(R.string.resolution_prefix_custom) : getResources().getString(R.string.resolution_prefix_native)) +
                    " (" + fpsValue + " " + getResources().getString(R.string.fps_suffix_fps) + ")";

            // Check if the native frame rate is already present
            for (CharSequence value : pref.getEntryValues()) {
                if (fpsValue.equals(value.toString())) {
                    // It is present in the default list, so don't add it again
                    nativeFramerateShown = false;
                    return;
                }
            }

            appendPreferenceEntry(pref, fpsName, fpsValue);
            nativeFramerateShown = true;
        }

        private void removeValue(String preferenceKey, String value, Runnable onMatched) {
            int matchingCount = 0;

            ListPreference pref = (ListPreference) findPreference(preferenceKey);

            // Count the number of matching entries we'll be removing
            for (CharSequence seq : pref.getEntryValues()) {
                if (seq.toString().equalsIgnoreCase(value)) {
                    matchingCount++;
                }
            }

            // Create the new arrays
            CharSequence[] entries = new CharSequence[pref.getEntries().length-matchingCount];
            CharSequence[] entryValues = new CharSequence[pref.getEntryValues().length-matchingCount];
            int outIndex = 0;
            for (int i = 0; i < pref.getEntryValues().length; i++) {
                if (pref.getEntryValues()[i].toString().equalsIgnoreCase(value)) {
                    // Skip matching values
                    continue;
                }

                entries[outIndex] = pref.getEntries()[i];
                entryValues[outIndex] = pref.getEntryValues()[i];
                outIndex++;
            }

            if (pref.getValue().equalsIgnoreCase(value)) {
                onMatched.run();
            }

            // Update the preference with the new list
            pref.setEntries(entries);
            pref.setEntryValues(entryValues);
        }

        /** On a Fire TV more fps than the TV shows lowers the delay; on other TVs it can multiply it. */
        private void warnAboveTvRate(String fps) {
            Context context = requireContext();
            float hz = PreferenceConfiguration.getMaxDisplayRefreshRate(context);
            try {
                if (com.limelight.lunimbo.setup.DeviceClass.isTv(context) && !com.limelight.lunimbo.setup.DeviceClass.isFireTv(context) &&
                        hz > 0 && Float.parseFloat(fps) > hz * 1.1f) {
                    Toast.makeText(context, getString(R.string.fps_above_tv_rate, Math.round(hz)), Toast.LENGTH_LONG).show();
                }
            } catch (NumberFormatException ignored) {
            }
        }

        private void resetBitrateToDefault(SharedPreferences prefs, String res, String fps) {
            if (res == null) {
                res = prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.DEFAULT_RESOLUTION);
            }
            if (fps == null) {
                fps = prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS);
            }

            prefs.edit()
                    .putInt(PreferenceConfiguration.BITRATE_PREF_STRING,
                            PreferenceConfiguration.capDefaultBitrateForDevice(getActivity(),
                                    PreferenceConfiguration.getDefaultBitrate(res, fps)))
                    .apply();
        }

        @NonNull
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
            View view = super.onCreateView(inflater, container, savedInstanceState);
            UiHelper.applyStatusBarPadding(view);
            return view;
        }

        public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState, boolean unused) {
            return super.onCreateView(inflater, container, savedInstanceState);
        }

        @Override
        public void onCreatePreferences(Bundle bundle, String s) {
            initializePreferences();
            if (canBeSimple()) {
                com.limelight.lunimbo.setup.SimpleSettings.apply(requireContext(), getPreferenceScreen(), () ->
                        ((StreamSettings) requireActivity()).reloadSettings());
            } else {
                hidePreference(com.limelight.lunimbo.setup.SimpleSettings.PREF_SWITCH);
            }
        }

        /** False where everything has to be in view, such as a profile. */
        protected boolean canBeSimple() {
            return true;
        }

        private void hidePreference(String key) {
            Preference pref = findPreference(key);
            if (pref != null) {
                pref.setVisible(false);
            }
        }

        // 59.94 and 60 Hz screens can report slightly above 60
        private boolean screenGoesAbove60Hz() {
            return PreferenceConfiguration.getMaxDisplayRefreshRate(requireContext()) > 62;
        }

        /** Three options only act with one frame pacing: they come and go with it. */
        private void showOptionsOfFramePacing(String framePacing) {
            boolean balanced = "balanced".equals(framePacing);
            Preference pref = findPreference("vsync_present");
            if (pref != null) {
                pref.setVisible(balanced && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU);
            }
            pref = findPreference("checkbox_reduce_refresh_rate");
            if (pref != null) {
                pref.setVisible(balanced && screenGoesAbove60Hz());
            }
            pref = findPreference("checkbox_one_frame_per_refresh");
            if (pref != null) {
                pref.setVisible("latency".equals(framePacing) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU);
            }
        }

        public void initializePreferences() {
            addPreferencesFromResource(R.xml.preferences);
            PreferenceScreen screen = getPreferenceScreen();

            AppCompatActivity activity = (AppCompatActivity) requireActivity();
            PackageManager pm = activity.getPackageManager();

            // hide on-screen controls category on non touch screen devices
            if (!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)) {
                PreferenceCategory category = findPreference("category_onscreen_controls");
                if (category != null) {
                    screen.removePreference(category);
                }
                category = findPreference("category_special_key_layout");
                if (category != null) {
                    screen.removePreference(category);
                }
                category = findPreference("category_virtual_trackpad_settings");
                if (category != null) {
                    screen.removePreference(category);
                }
            }

            // Hide remote desktop mouse mode on pre-Oreo (which doesn't have pointer capture)
            // and NVIDIA SHIELD devices (which support raw mouse input in pointer capture mode)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                    getActivity().getPackageManager().hasSystemFeature("com.nvidia.feature.shield")) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_input_settings");
                category.removePreference(findPreference("checkbox_absolute_mouse_mode"));
            }

            // Hide gamepad motion sensor option when running on OSes before Android 12.
            // Support for motion, LED, battery, and other extensions were introduced in S.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_gamepad_settings");
                category.removePreference(findPreference("checkbox_gamepad_motion_sensors"));
            }

            // Hide gamepad motion sensor fallback option if the device has no gyro or accelerometer
            if (!pm.hasSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER) &&
                    !activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_SENSOR_GYROSCOPE)) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_gamepad_settings");
                category.removePreference(findPreference("checkbox_force_device_motion"));
                category.removePreference(findPreference("checkbox_gamepad_motion_fallback"));
            }

            // Hide USB driver options on devices without USB host support
            if (!pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_gamepad_settings");
                category.removePreference(findPreference("checkbox_usb_bind_all"));
                category.removePreference(findPreference("checkbox_usb_driver"));
            }

            // Remove PiP mode on devices pre-Oreo, where the feature is not available (some low RAM devices),
            // and on Fire OS where it violates the Amazon App Store guidelines for some reason.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                    !pm.hasSystemFeature("android.software.picture_in_picture") ||
                    pm.hasSystemFeature("com.amazon.software.fireos")) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_ui_settings");
                category.removePreference(findPreference("checkbox_enable_pip"));
            }

            // "Seguir jugando" only makes sense on a TV home screen
            Preference homeContinue = findPreference(HomeScreenGames.PREF_STRING);
            if (homeContinue != null) {
                if (!HomeScreenGames.isSupported(getActivity())) {
                    PreferenceCategory category =
                            (PreferenceCategory) findPreference("category_ui_settings");
                    category.removePreference(homeContinue);
                }
                else {
                    homeContinue.setOnPreferenceChangeListener((preference, newValue) -> {
                        if (!(Boolean) newValue) {
                            HomeScreenGames.clearAllAsync(preference.getContext());
                        }
                        return true;
                    });
                }
            }

            // Fire TV apps are not allowed to use WebViews or browsers, so hide the Help category
            /*if (getActivity().getPackageManager().hasSystemFeature("amazon.hardware.fire_tv")) {
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_help");
                screen.removePreference(category);
            }*/
            PreferenceCategory category_gamepad_settings =
                    (PreferenceCategory) findPreference("category_gamepad_settings");
            // Remove the vibration options if the device can't vibrate
            if (!((Vibrator)getActivity().getSystemService(Context.VIBRATOR_SERVICE)).hasVibrator()) {
                category_gamepad_settings.removePreference(findPreference("checkbox_vibrate_fallback"));
                category_gamepad_settings.removePreference(findPreference("seekbar_vibrate_fallback_strength"));
                // The entire OSC category may have already been removed by the touchscreen check above
                PreferenceCategory category = findPreference("category_onscreen_controls");
                if (category != null) {
                    category.removePreference(findPreference("checkbox_vibrate_osc"));
                }
                category = findPreference("category_special_key_layout");
                if (category != null) {
                    category.removePreference(findPreference("checkbox_vibrate_keyboard"));
                }
                category = findPreference("category_gamepad_settings");
                if (category != null) {
                    category.removePreference(findPreference("checkbox_enable_device_rumble"));
                }
            }
            else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                    !((Vibrator)getActivity().getSystemService(Context.VIBRATOR_SERVICE)).hasAmplitudeControl()) {
                // Remove the vibration strength selector of the device doesn't have amplitude control
                category_gamepad_settings.removePreference(findPreference("seekbar_vibrate_fallback_strength"));
            }

            // Check custom resolution
            String customResStr = prevPrefConfig.customResolution;
            if(customResStr != null && !customResStr.isEmpty()){
                String[] resolutionSegments = customResStr.split("x");
                if(resolutionSegments.length == 2){
                    try {
                        addNativeResolutionEntries(Integer.parseInt(resolutionSegments[0]), Integer.parseInt(resolutionSegments[1]), false, true);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
            
            // Check custom refresh rate
            String customRefreshRateStr = prevPrefConfig.customRefreshRate;
            if (customRefreshRateStr != null && !customRefreshRateStr.isEmpty()) {
                try {
                    float customRefreshRateValue = Float.parseFloat(customRefreshRateStr);
                    if (customRefreshRateValue > 0) {
                        addNativeFrameRateEntry(customRefreshRateValue, true);
                    }
                } catch (NumberFormatException e) {
                    getPrefs().edit().remove(PreferenceConfiguration.CUSTOM_REFRESH_RATE_PREF_STRING).apply();
                }
            }

            Display display = activity.getWindowManager().getDefaultDisplay();
            float maxSupportedFps = display.getRefreshRate();

            // Hide non-supported resolution/FPS combinations
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                int maxSupportedResW = 0;

                // Add a native resolution with any insets included for users that don't want content
                // behind the notch of their display
                boolean hasInsets = false;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    DisplayCutout cutout;

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        // Use the much nicer Display.getCutout() API on Android 10+
                        cutout = display.getCutout();
                    }
                    else {
                        // Android 9 only
                        cutout = displayCutoutP;
                    }

                    if (cutout != null) {
                        int widthInsets = cutout.getSafeInsetLeft() + cutout.getSafeInsetRight();
                        int heightInsets = cutout.getSafeInsetBottom() + cutout.getSafeInsetTop();

                        if (widthInsets != 0 || heightInsets != 0) {
                            DisplayMetrics metrics = new DisplayMetrics();
                            display.getRealMetrics(metrics);

                            int width = Math.max(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets);
                            int height = Math.min(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets);

                            addNativeResolutionEntries(width, height, false, false);
                            hasInsets = true;
                        }
                    }
                }

                // Always allow resolutions that are smaller or equal to the active
                // display resolution because decoders can report total non-sense to us.
                // For example, a p201 device reports:
                // AVC Decoder: OMX.amlogic.avc.decoder.awesome
                // HEVC Decoder: OMX.amlogic.hevc.decoder.awesome
                // AVC supported width range: 64 - 384
                // HEVC supported width range: 64 - 544
                for (Display.Mode candidate : display.getSupportedModes()) {
                    // Some devices report their dimensions in the portrait orientation
                    // where height > width. Normalize these to the conventional width > height
                    // arrangement before we process them.

                    int width = Math.max(candidate.getPhysicalWidth(), candidate.getPhysicalHeight());
                    int height = Math.min(candidate.getPhysicalWidth(), candidate.getPhysicalHeight());

                    // Some TVs report strange values here, so let's avoid native resolutions on a TV
                    // unless they report greater than 4K resolutions.
                    if (!activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEVISION) ||
                            (width > 3840 || height > 2160)) {
                        addNativeResolutionEntries(width, height, hasInsets, false);
                    }

                    if ((width >= 3840 || height >= 2160) && maxSupportedResW < 3840) {
                        maxSupportedResW = 3840;
                    }
                    else if ((width >= 2560 || height >= 1440) && maxSupportedResW < 2560) {
                        maxSupportedResW = 2560;
                    }
                    else if ((width >= 1920 || height >= 1080) && maxSupportedResW < 1920) {
                        maxSupportedResW = 1920;
                    }

                    if (candidate.getRefreshRate() > maxSupportedFps) {
                        maxSupportedFps = candidate.getRefreshRate();
                    }
                }

                // This must be called to do runtime initialization before calling functions that evaluate
                // decoder lists.
                MediaCodecHelper.initialize(getContext(), GlPreferences.readPreferences(requireContext()).glRenderer);

                MediaCodecInfo avcDecoder = MediaCodecHelper.findProbableSafeDecoder("video/avc", -1);
                MediaCodecInfo hevcDecoder = MediaCodecHelper.findProbableSafeDecoder("video/hevc", -1);

                if (avcDecoder != null) {
                    Range<Integer> avcWidthRange = avcDecoder.getCapabilitiesForType("video/avc").getVideoCapabilities().getSupportedWidths();

                    LimeLog.info("AVC supported width range: "+avcWidthRange.getLower()+" - "+avcWidthRange.getUpper());

                    // If 720p is not reported as supported, ignore all results from this API
                    if (avcWidthRange.contains(1280)) {
                        if (avcWidthRange.contains(3840) && maxSupportedResW < 3840) {
                            maxSupportedResW = 3840;
                        }
                        else if (avcWidthRange.contains(1920) && maxSupportedResW < 1920) {
                            maxSupportedResW = 1920;
                        }
                        else if (maxSupportedResW < 1280) {
                            maxSupportedResW = 1280;
                        }
                    }
                }

                if (hevcDecoder != null) {
                    Range<Integer> hevcWidthRange = hevcDecoder.getCapabilitiesForType("video/hevc").getVideoCapabilities().getSupportedWidths();

                    LimeLog.info("HEVC supported width range: "+hevcWidthRange.getLower()+" - "+hevcWidthRange.getUpper());

                    // If 720p is not reported as supported, ignore all results from this API
                    if (hevcWidthRange.contains(1280)) {
                        if (hevcWidthRange.contains(3840) && maxSupportedResW < 3840) {
                            maxSupportedResW = 3840;
                        }
                        else if (hevcWidthRange.contains(1920) && maxSupportedResW < 1920) {
                            maxSupportedResW = 1920;
                        }
                        else if (maxSupportedResW < 1280) {
                            maxSupportedResW = 1280;
                        }
                    }
                }

                LimeLog.info("Maximum resolution slot: "+maxSupportedResW);

                if (maxSupportedResW != 0) {
                    if (maxSupportedResW < 3840) {
                        // 4K is unsupported
                        removeEntryFromListAndSetValue(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.RES_4K, PreferenceConfiguration.RES_1440P);
                    }
                    if (maxSupportedResW < 2560) {
                        // 1440p is unsupported
                        removeEntryFromListAndSetValue(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.RES_1440P, PreferenceConfiguration.RES_1080P);
                    }
                    if (maxSupportedResW < 1920) {
                        // 1080p is unsupported
                        removeEntryFromListAndSetValue(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.RES_1080P, PreferenceConfiguration.RES_720P);
                    }
                    // Never remove 720p
                }
            }
            else {
                // We can get the true metrics via the getRealMetrics() function (unlike the lies
                // that getWidth() and getHeight() tell to us).
                DisplayMetrics metrics = new DisplayMetrics();
                display.getRealMetrics(metrics);
                int width = Math.max(metrics.widthPixels, metrics.heightPixels);
                int height = Math.min(metrics.widthPixels, metrics.heightPixels);
                addNativeResolutionEntries(width, height, false, false);
            }

            if (!PreferenceConfiguration.readPreferences(this.getActivity()).unlockFps) {
                // We give some extra room in case the FPS is rounded down
                if (maxSupportedFps < 118) {
                    removeEntryFromListAndSetValue(PreferenceConfiguration.FPS_PREF_STRING, "120", "90");
                }
                if (maxSupportedFps < 88) {
                    // 1080p is unsupported
                    removeEntryFromListAndSetValue(PreferenceConfiguration.FPS_PREF_STRING, "90", "60");
                }
                // Never remove 30 FPS or 60 FPS
            }
            addNativeFrameRateEntry(maxSupportedFps, false);

            // Android L introduces the drop duplicate behavior of releaseOutputBuffer()
            // that the unlock FPS option relies on to not massively increase latency.
            findPreference(PreferenceConfiguration.UNLOCK_FPS_STRING).setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    // HACK: We need to let the preference change succeed before reinitializing to ensure
                    // it's reflected in the new layout.
                    reloadSettings();

                    // Allow the original preference change to take place
                    return true;
                }
            });

            // Remove HDR preference for devices below Nougat
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                LimeLog.info("Excluding HDR toggle based on OS");
                PreferenceCategory category =
                        (PreferenceCategory) findPreference("category_video_settings");
                category.removePreference(findPreference("checkbox_enable_hdr"));
            }
            else {
                Display.HdrCapabilities hdrCaps = display.getHdrCapabilities();
                Log.d("HDR CAP", display + "");
                // We must now ensure our display is compatible with HDR10
                boolean foundHdr10 = false;
                if (hdrCaps != null) {
                    // getHdrCapabilities() returns null on Lenovo Lenovo Mirage Solo (vega), Android 8.0
                    for (int hdrType : hdrCaps.getSupportedHdrTypes()) {
                        if (hdrType == Display.HdrCapabilities.HDR_TYPE_HDR10) {
                            foundHdr10 = true;
                            break;
                        }
                    }
                }

                if (!foundHdr10) {
                    LimeLog.info("Excluding HDR toggle based on display capabilities");
                    PreferenceCategory category =
                            (PreferenceCategory) findPreference("category_video_settings");
                    category.removePreference(findPreference("checkbox_enable_hdr"));
                }
                else if (PreferenceConfiguration.isShieldAtvFirmwareWithBrokenHdr()) {
                    LimeLog.info("Disabling HDR toggle on old broken SHIELD TV firmware");
                    PreferenceCategory category =
                            (PreferenceCategory) findPreference("category_video_settings");
                    CheckBoxPreference hdrPref = (CheckBoxPreference) category.findPreference("checkbox_enable_hdr");
                    hdrPref.setEnabled(false);
                    hdrPref.setChecked(false);
                    hdrPref.setSummary("Update the firmware on your NVIDIA SHIELD Android TV to enable HDR");
                }
            }

            // Add a listener to the FPS and resolution preference
            // so the bitrate can be auto-adjusted
            findPreference(PreferenceConfiguration.RESOLUTION_PREF_STRING).setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    SharedPreferences prefs = getPrefs();
                    String valueStr = (String) newValue;

                    // Detect if this value is the native resolution option
                    CharSequence[] values = ((ListPreference)preference).getEntryValues();
                    boolean isNativeRes = true;
                    for (int i = 0; i < values.length; i++) {
                        // Look for a match prior to the start of the native resolution entries
                        if (valueStr.equals(values[i].toString()) && i < nativeResolutionStartIndex) {
                            isNativeRes = false;
                            break;
                        }
                    }

                    // If this is native resolution, show the warning dialog
                    if (isNativeRes) {
                        Dialog.displayDialog(getActivity(),
                                getResources().getString(R.string.title_native_res_dialog),
                                getResources().getString(R.string.text_native_res_dialog),
                                false);
                    }

                    // Write the new bitrate value
                    resetBitrateToDefault(prefs, valueStr, null);

                    // Allow the original preference change to take place
                    return true;
                }
            });
            findPreference(PreferenceConfiguration.FPS_PREF_STRING).setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    SharedPreferences prefs = getPrefs();
                    String valueStr = (String) newValue;

                    // If this is native frame rate, show the warning dialog
                    CharSequence[] values = ((ListPreference)preference).getEntryValues();
                    if (nativeFramerateShown && values[values.length - 1].toString().equals(newValue.toString())) {
                        Dialog.displayDialog(getActivity(),
                                getResources().getString(R.string.title_native_fps_dialog),
                                getResources().getString(R.string.text_native_res_dialog),
                                false);
                    }

                    // Write the new bitrate value
                    resetBitrateToDefault(prefs, null, valueStr);
                    warnAboveTvRate(valueStr);

                    // Allow the original preference change to take place
                    return true;
                }
            });

            findPreference("checkbox_enable_perf_logging").setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    Boolean loggingEnabled = (Boolean) newValue;

                    if(!loggingEnabled) {
                        new PerformanceDataTracker().clearLogs(preference.getContext());
                    }

                    // Allow the original preference change to take place
                    return true;
                }
            });

            Preference _pref;
            _pref = findPreference("import_keyboard_file");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/json");
                        openSettingsFilePicker(intent, READ_REQUEST_CODE);
                        return false;
                    }
                });
            }

            _pref = findPreference("checkbox_ultra_low_latency");
            if (_pref != null && !com.limelight.binding.video.MediaCodecHelper.ultraLowLatencyHasEffect()) {
                // Nothing to change on this decoder
                _pref.setVisible(false);
            }

            // MediaTek game mode: a fix for MediaTek TVs that show half the frame rate. Only shown
            // where a decoder can take its keys, or if it was already turned on
            _pref = findPreference("checkbox_mtk_codec2_game_mode");
            if (_pref != null && !getPrefs().getBoolean("checkbox_mtk_codec2_game_mode", false) &&
                    !com.limelight.binding.video.MediaCodecHelper.mtkCodec2GameModeAvailable(
                            com.limelight.lunimbo.setup.DeviceClass.isTv(requireContext()) &&
                                    com.limelight.lunimbo.setup.DeviceClass.isMediaTek())) {
                _pref.setVisible(false);
            }

            // TVs always keep their resolution (ScreenFit) and don't rotate
            if (com.limelight.lunimbo.setup.DeviceClass.isTv(requireContext())) {
                hidePreference(PreferenceConfiguration.METERED_FIT_SCREEN_PREF_STRING);
                hidePreference("checkbox_auto_orientation");
                hidePreference("checkbox_auto_invert_video_resolution");
            }

            // Before Android 12 the display mode is always enforced
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                hidePreference("checkbox_enforce_display_mode");
            }

            // Only does something at 120 fps on a 60 Hz screen. Still shown if it was already turned on
            if (screenGoesAbove60Hz() && !getPrefs().getBoolean("checkbox_even_motion", false)) {
                hidePreference("checkbox_even_motion");
            }

            ListPreference framePacing = findPreference(PreferenceConfiguration.FRAME_PACING_PREF_STRING);
            showOptionsOfFramePacing(framePacing.getValue());
            framePacing.setOnPreferenceChangeListener((preference, newValue) -> {
                showOptionsOfFramePacing((String) newValue);
                return true;
            });

            _pref = findPreference("pref_export_settings");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/json");
                    intent.putExtra(Intent.EXTRA_TITLE, SettingsBackup.FILE_NAME);
                    openSettingsFilePicker(intent, EXPORT_SETTINGS_CODE);
                    return true;
                });
            }

            _pref = findPreference("pref_import_settings");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    openSettingsFilePicker(intent, IMPORT_SETTINGS_CODE);
                    return true;
                });
            }

            _pref = findPreference("import_special_button_file");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/json");
                        openSettingsFilePicker(intent, READ_REQUEST_SPECIAL_CODE);
                        return false;
                    }
                });
            }

            _pref = findPreference("share_performance_logs");
            if (_pref != null) {
                // The log goes inside the report, so there is a single way to send things
                _pref.setOnPreferenceClickListener(preference -> {
                    com.limelight.lunimbo.stats.DeviceReport.show(requireActivity());
                    return true;
                });
            }

            _pref = findPreference("export_keyboard_file");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        File file = new File(requireActivity().getExternalCacheDir(),"export_settings");
                        if(!file.exists()){
                            file.mkdir();
                        }
                        File file1= getJsonContent(requireActivity(),file);
                        if(file1==null){
                            Toast.makeText(requireActivity(),getString(R.string.pref_error_occurred),Toast.LENGTH_SHORT).show();
                            return false;
                        }
                        Uri uri;
                        Intent intent = new Intent(Intent.ACTION_SEND);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        String authority= BuildConfig.APPLICATION_ID+".fileprovider";
                        uri = FileProvider.getUriForFile(requireActivity(),authority,file1);
                        intent.putExtra(Intent.EXTRA_STREAM, uri);
                        intent.setType("application/json");
                        startActivity(Intent.createChooser(intent,getString(R.string.pref_save_keyboard_profile)));
                        return false;
                    }
                });
            }

            _pref = findPreference("pref_shortcuts_help");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    com.limelight.lunimbo.ui.ShortcutsHelp.show(requireActivity());
                    return true;
                });
            }

            // Stats: suggestions from this device's own sessions, and opt-in anonymous sending
            _pref = findPreference(AnonymousStats.PREF_STRING);
            if (_pref != null) {
                if (!AnonymousStats.isAvailable()) {
                    // This build has no receiver address: nothing could be sent, so don't offer it
                    if (_pref.getParent() != null) {
                        _pref.getParent().removePreference(_pref);
                    }
                    Preference tester = findPreference(AnonymousStats.TESTER_PREF_STRING);
                    if (tester != null && tester.getParent() != null) {
                        tester.getParent().removePreference(tester);
                    }
                } else {
                    _pref.setOnPreferenceChangeListener((preference, newValue) -> {
                        AnonymousStats.setEnabled(preference.getContext(), Boolean.TRUE.equals(newValue));
                        return true;
                    });
                    // Last send result under the option, so "it's on but nothing arrives" shows on the device
                    String last = AnonymousStats.getLastStatus(requireContext());
                    if (last.matches("\\d+\\|.*")) {
                        long when = Long.parseLong(last.substring(0, last.indexOf('|')));
                        String status = last.substring(last.indexOf('|') + 1);
                        String whenText = android.text.format.DateUtils.getRelativeTimeSpanString(when).toString();
                        String result = "ok".equals(status) ? getString(R.string.stats_last_ok) :
                                "skipped".equals(status) ? getString(R.string.stats_last_skipped) :
                                getString(R.string.stats_last_failed, status);
                        _pref.setSummary(getString(R.string.summary_anonymous_stats) + "\n\n" +
                                getString(R.string.stats_last_status, whenText, result,
                                        AnonymousStats.queuedCount(requireContext())));
                    }
                    // "This is a test device" is for Diana's developer only: a normal user who ticked it
                    // would drop their sessions from the public summary. Hidden until the version entry
                    // is pressed 7 times; still shown if it was ticked before this change
                    Preference tester = findPreference(AnonymousStats.TESTER_PREF_STRING);
                    if (tester != null) {
                        tester.setVisible(AnonymousStats.isTesterOptionVisible(requireContext()));
                    }
                }
            }

            _pref = findPreference("pref_app_version");
            if (_pref != null) {
                // The build number is the one in the release name (diana-N); the other two rarely change
                _pref.setSummary("Lunimbo " + BuildConfig.DIANA_BUILD + " · " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")");
                // Plain clickable Preference: reachable and pressable with a TV remote's D-pad and OK
                final int[] presses = {0};
                final Toast[] lastToast = {null};
                _pref.setOnPreferenceClickListener(preference -> {
                    Preference tester = findPreference(AnonymousStats.TESTER_PREF_STRING);
                    if (tester == null) {
                        // No stats receiver in this build: nothing to unlock
                        return true;
                    }
                    String message = null;
                    if (tester.isVisible()) {
                        if (presses[0]++ == 0) {
                            message = getString(R.string.stats_tester_already_unlocked);
                        }
                    } else {
                        presses[0]++;
                        int left = 7 - presses[0];
                        if (left <= 0) {
                            AnonymousStats.unlockTesterOption(requireContext());
                            tester.setVisible(true);
                            presses[0] = 1;
                            message = getString(R.string.stats_tester_unlocked);
                        } else if (left <= 4) {
                            message = getString(R.string.stats_tester_steps_left, left);
                        }
                    }
                    if (message != null) {
                        if (lastToast[0] != null) {
                            lastToast[0].cancel();
                        }
                        lastToast[0] = Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT);
                        lastToast[0].show();
                    }
                    return true;
                });
            }
            // TCL TVs: start the Miracast receiver again after a force stop (experimental)
            _pref = findPreference("pref_miracast_reactivate");
            if (_pref != null) {
                final Intent miracast = com.limelight.lunimbo.ui.MiracastNotice.reactivateIntent(requireContext());
                if (miracast == null) {
                    if (_pref.getParent() != null) {
                        _pref.getParent().removePreference(_pref);
                    }
                } else {
                    _pref.setOnPreferenceClickListener(preference -> {
                        try {
                            startActivity(miracast);
                        } catch (Exception e) {
                            Toast.makeText(preference.getContext(), e.toString(), Toast.LENGTH_LONG).show();
                        }
                        return true;
                    });
                }
            }

            _pref = findPreference("pref_clear_session_stats");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    SessionStats.clear(preference.getContext());
                    Toast.makeText(preference.getContext(), R.string.session_stats_cleared, Toast.LENGTH_SHORT).show();
                    return true;
                });
            }

            _pref = findPreference("pref_optimized_presets");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    OptimizedPresetsDialog.show(requireActivity(), this::reloadSettings, () ->
                            startActivityForResult(new Intent(requireActivity(), CodecTestActivity.class), CODEC_TEST_CODE));
                    return true;
                });
            }

            _pref = findPreference("pref_full_range_test");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    startActivityForResult(new Intent(requireActivity(), FullRangeTestActivity.class),
                            FULL_RANGE_TEST_CODE);
                    return true;
                });
            }

            _pref = findPreference("pref_whats_new");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    com.limelight.lunimbo.update.WhatsNew.show(requireActivity());
                    return true;
                });
            }

            _pref = findPreference(com.limelight.lunimbo.update.UpdateChecker.PREF_CHANNEL);
            if (_pref != null && com.limelight.BuildConfig.APPLICATION_ID.equals(
                    com.limelight.lunimbo.update.PackageMigration.PACKAGE_120)) {
                // Lunimbo 120 has a single release of its own, without channels
                _pref.setVisible(false);
            } else if (_pref != null) {
                // Look right away on the new channel, once the choice is saved
                _pref.setOnPreferenceChangeListener((preference, newValue) -> {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                        if (isAdded()) {
                            com.limelight.lunimbo.update.UpdateChecker.checkNow(requireActivity());
                        }
                    });
                    return true;
                });
            }

            // Phones: daily update check with a notification
            _pref = findPreference(com.limelight.utils.UpdateCheckJob.PREF_NOTIFY);
            if (_pref != null) {
                if (!com.limelight.utils.UpdateCheckJob.isSupported(requireActivity())) {
                    PreferenceCategory category = findPreference("category_settings_misc");
                    if (category != null) {
                        category.removePreference(_pref);
                    }
                } else {
                    _pref.setOnPreferenceChangeListener((preference, newValue) -> {
                        // Apply once the new value is saved
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                            if (!isAdded()) {
                                return;
                            }
                            com.limelight.utils.UpdateCheckJob.sync(requireActivity());
                            if ((Boolean) newValue && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !com.limelight.utils.UpdateCheckJob.canNotify(requireActivity())) {
                                // Asked by hand: Android shows its prompt unless the user chose
                                // "Don't allow" twice; then it has to be allowed in Android's settings
                                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 4211);
                            }
                        });
                        return true;
                    });
                }
            }

            _pref = findPreference("pref_last_session");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    com.limelight.lunimbo.stats.SessionDiagnosisDialog.showLast(requireActivity(), this::reloadSettings);
                    return true;
                });
            }

            _pref = findPreference("pref_device_report");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    com.limelight.lunimbo.stats.DeviceReport.show(requireActivity());
                    return true;
                });
            }

            _pref = findPreference("pref_credits");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(preference -> {
                    android.widget.TextView text = new android.widget.TextView(requireActivity());
                    int pad = (int) (20 * getResources().getDisplayMetrics().density);
                    text.setPadding(pad, pad, pad, 0);
                    text.setText(R.string.credits_text);
                    // Links work on phones; on a TV the addresses are still readable
                    android.text.util.Linkify.addLinks(text, android.text.util.Linkify.WEB_URLS);
                    android.widget.ScrollView scroll = new android.widget.ScrollView(requireActivity());
                    scroll.addView(text);
                    new android.app.AlertDialog.Builder(requireActivity())
                            .setTitle(getString(R.string.title_credits) + " · Lunimbo " + BuildConfig.DIANA_BUILD)
                            .setView(scroll)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                    return true;
                });
            }

            _pref = findPreference("pref_debug_info");
            if (_pref != null) {
                _pref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(@NonNull Preference preference) {
                        Intent intent=new Intent(requireActivity(), DebugInfoActivity.class);
                        requireActivity().startActivity(intent);
                        return false;
                    }
                });
            }

            EditTextPreference bitrateEditPref = findPreference(PreferenceConfiguration.CUSTOM_BITRATE_PREF_STRING);
            if (bitrateEditPref != null) {
                bitrateEditPref.setOnBindEditTextListener((EditText editText) -> {
                    editText.setInputType(InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    editText.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
                });

                bitrateEditPref.setOnPreferenceChangeListener((preference, newValue) -> {
                    String value = (String) newValue;
                    if (TextUtils.isEmpty(value)) {
                        Toast.makeText(getActivity(), getString(R.string.pref_enter_value_0_9999), Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    float bitrateValue = Float.parseFloat(value) * 1000;
                    int bitrate = (int) bitrateValue;
                    SharedPreferences prefs = getPrefs();
                    prefs.edit().putInt(PreferenceConfiguration.BITRATE_PREF_STRING, bitrate).apply();
                    Toast.makeText(getActivity(), getString(R.string.pref_set_success), Toast.LENGTH_SHORT).show();
                    return true;
                });
            }

            EditTextPreference resolutionEditPref = findPreference(PreferenceConfiguration.CUSTOM_RESOLUTION_PREF_STRING);
            if (resolutionEditPref != null) {
                resolutionEditPref.setOnBindEditTextListener((EditText editText) -> {
                    editText.setInputType(InputType.TYPE_CLASS_TEXT);
                    editText.setFilters(new InputFilter[]{new InputFilter.LengthFilter(11)});
                });

                resolutionEditPref.setOnPreferenceChangeListener((preference, newValue) -> {
                    String value = (String) newValue;
                    if (TextUtils.isEmpty(value)) {
                        Toast.makeText(getActivity(), getString(R.string.pref_enter_value_0_9999), Toast.LENGTH_SHORT).show();
                        return false;
                    }

                    // Verify format: [width]x[height]
                    String[] resolutionSegments = value.split("x");
                    if (resolutionSegments.length != 2) {
                        Toast.makeText(getActivity(), getString(R.string.pref_error_occurred), Toast.LENGTH_SHORT).show();
                        return false;
                    }

                    try {
                        int width = Integer.parseInt(resolutionSegments[0]);
                        int height = Integer.parseInt(resolutionSegments[1]);
                        
                        if (width <= 0 || height <= 0) {
                            Toast.makeText(getActivity(), getString(R.string.pref_error_occurred), Toast.LENGTH_SHORT).show();
                            return false;
                        }

                        // Save the value and reload settings
                        editAndReload(PreferenceConfiguration.CUSTOM_RESOLUTION_PREF_STRING, value);

                        return true;
                    } catch (NumberFormatException e) {
                        Toast.makeText(getActivity(), getString(R.string.pref_error_occurred), Toast.LENGTH_SHORT).show();
                        return false;
                    }
                });
            }

            EditTextPreference customRefreshRatePref = findPreference(PreferenceConfiguration.CUSTOM_REFRESH_RATE_PREF_STRING);
            if (customRefreshRatePref != null) {
                customRefreshRatePref.setOnBindEditTextListener((EditText editText) -> {
                    editText.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    editText.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
                });

                customRefreshRatePref.setOnPreferenceChangeListener((preference, newValue) -> {
                    String value = (String) newValue;
                    if (TextUtils.isEmpty(value)) {
                        Toast.makeText(getActivity(), getString(R.string.pref_enter_value_0_9999), Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    
                    try {
                        float refreshRate = Float.parseFloat(value);
                        if (refreshRate <= 0) {
                            Toast.makeText(getActivity(), getString(R.string.pref_enter_value_0_9999), Toast.LENGTH_SHORT).show();
                            return false;
                        }
                        
                        // Format to max 3 decimal places
                        String formattedValue = String.format("%.3f", refreshRate);
                        // Remove trailing zeros
                        formattedValue = formattedValue.replaceAll("0+$", "").replaceAll("\\.$", "");

                        editAndReload(PreferenceConfiguration.CUSTOM_REFRESH_RATE_PREF_STRING, formattedValue);

                        return true;
                    } catch (NumberFormatException e) {
                        Toast.makeText(getActivity(), getString(R.string.pref_error_occurred), Toast.LENGTH_SHORT).show();
                        return false;
                    }
                });
            }
        }

        private void removeEntryFromListAndSetValue(String resolutionPrefString, String entryToRemove, String nextDefault) {
            removeValue(resolutionPrefString, entryToRemove, new Runnable() {
                @Override
                public void run() {
                    SharedPreferences prefs = getPrefs();
                    setValue(resolutionPrefString, nextDefault);
                    resetBitrateToDefault(prefs, null, null);
                }
            });
        }

        private void editAndReload(String prefKey, String newVal) {
            SharedPreferences prefs = getPrefs();
            prefs.edit().putString(prefKey, newVal).apply();

            reloadSettings();
        }

        protected void reloadSettings() {
            // HACK: We need to let the preference change succeed before reinitializing to ensure
            // it's reflected in the new layout.
            final Handler h = new Handler();
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    // Ensure the activity is still open when this timeout expires
                    StreamSettings settingsActivity = (StreamSettings) SettingsFragment.this.getActivity();
                    if (settingsActivity != null) {
                        settingsActivity.reloadSettings();
                    }
                }
            }, 500);
        }

        int EXPORT_SETTINGS_CODE = 1003;
        int IMPORT_SETTINGS_CODE = 1004;
        int FULL_RANGE_TEST_CODE = 1005;
        int CODEC_TEST_CODE = 1006;

        private long settingsPickerOpenedAt;

        private void openSettingsFilePicker(Intent intent, int requestCode) {
            if (!FilePicker.prepare(requireContext(), intent)) {
                useSettingsFallbackFile(requestCode);
                return;
            }
            settingsPickerOpenedAt = SystemClock.elapsedRealtime();
            try {
                startActivityForResult(intent, requestCode);
            } catch (android.content.ActivityNotFoundException e) {
                useSettingsFallbackFile(requestCode);
            }
        }

        /** No file picker (Fire TV and most TVs): export to and import from the app's own folder. */
        private void useSettingsFallbackFile(int requestCode) {
            File f = SettingsBackup.fallbackFile(requireContext());
            if (requestCode == READ_REQUEST_CODE || requestCode == READ_REQUEST_SPECIAL_CODE) {
                f = new File(f.getParentFile(), requestCode == READ_REQUEST_CODE ?
                        "lunimbo-keyboard.json" : "lunimbo-special-keys.json");
                if (f.exists()) {
                    importJson(requestCode, Uri.fromFile(f));
                    return;
                }
            }
            int message;
            if (requestCode == EXPORT_SETTINGS_CODE) {
                try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                    SettingsBackup.export(requireContext(), out);
                } catch (Exception e) {
                    Toast.makeText(getActivity(), getString(R.string.pref_error_occurred) + e.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                }
                message = R.string.settings_exported_to;
            } else if (requestCode == IMPORT_SETTINGS_CODE && f.exists()) {
                try (java.io.InputStream in = new java.io.FileInputStream(f)) {
                    SettingsBackup.importFrom(requireContext(), in);
                    onSettingsImported();
                } catch (Exception e) {
                    Toast.makeText(getActivity(), getString(R.string.pref_error_occurred) + e.getMessage(), Toast.LENGTH_LONG).show();
                }
                return;
            } else {
                message = R.string.settings_import_no_picker;
            }
            // A dialog, because Android 12 and later cut toasts to two lines and the path didn't fit
            new android.app.AlertDialog.Builder(requireActivity())
                    .setMessage(getString(message, f.getAbsolutePath()))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }

        private void onSettingsImported() {
            Toast.makeText(getActivity(), getString(R.string.settings_imported), Toast.LENGTH_LONG).show();
            // Reload everything (language, profiles, every preference screen) by opening the screen again,
            // the same as leaving and coming back. recreate() reuses the attached window: see onCreate().
            Activity activity = requireActivity();
            activity.startActivity(new Intent(activity, StreamSettings.class));
            activity.finish();
            activity.overridePendingTransition(0, 0);
        }

        int READ_REQUEST_CODE = 1001;
        int READ_REQUEST_SPECIAL_CODE = 1002;

        @Override
        public void onActivityResult(int requestCode, int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (requestCode == CODEC_TEST_CODE) {
                // The test already wrote the settings: show the new values
                if (resultCode == Activity.RESULT_OK) {
                    reloadSettings();
                }
                com.limelight.lunimbo.setup.PrepareDialog.continueAfterTest(requireActivity(), this::reloadSettings, () ->
                        startActivityForResult(new Intent(requireActivity(), CodecTestActivity.class), CODEC_TEST_CODE));
                return;
            }
            if (requestCode == FULL_RANGE_TEST_CODE) {
                if (resultCode == Activity.RESULT_OK && data != null) {
                    boolean fullRange = data.getBooleanExtra(FullRangeTestActivity.EXTRA_FULL_RANGE, false);
                    // Through the preference so the checkbox updates and the active profile is written
                    CheckBoxPreference fullRangePref = findPreference("checkbox_full_range");
                    if (fullRangePref != null) {
                        fullRangePref.setChecked(fullRange);
                    } else {
                        getPrefs().edit().putBoolean("checkbox_full_range", fullRange).apply();
                    }
                    Toast.makeText(getActivity(), fullRange ? R.string.full_range_test_enabled
                            : R.string.full_range_test_disabled, Toast.LENGTH_LONG).show();
                }
                return;
            }
            if ((requestCode == EXPORT_SETTINGS_CODE || requestCode == IMPORT_SETTINGS_CODE ||
                    requestCode == READ_REQUEST_CODE || requestCode == READ_REQUEST_SPECIAL_CODE) &&
                    resultCode == Activity.RESULT_CANCELED &&
                    com.limelight.lunimbo.setup.DeviceClass.isTv(requireContext()) &&
                    FilePicker.cancelledInstantly(settingsPickerOpenedAt, SystemClock.elapsedRealtime())) {
                useSettingsFallbackFile(requestCode);
                return;
            }
            if ((requestCode == EXPORT_SETTINGS_CODE || requestCode == IMPORT_SETTINGS_CODE) &&
                    resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                try {
                    if (requestCode == EXPORT_SETTINGS_CODE) {
                        SettingsBackup.export(requireContext(), data.getData());
                        Toast.makeText(getActivity(), getString(R.string.settings_exported), Toast.LENGTH_LONG).show();
                    } else {
                        SettingsBackup.importFrom(requireContext(), data.getData());
                        onSettingsImported();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(getActivity(), getString(R.string.pref_error_occurred) + e.getMessage(), Toast.LENGTH_LONG).show();
                }
                return;
            }
            if ((requestCode == READ_REQUEST_CODE || requestCode == READ_REQUEST_SPECIAL_CODE) &&
                    resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                importJson(requestCode, data.getData());
            }
        }

        /** On-screen keyboard layout or special keys, from a file. */
        private void importJson(int requestCode, Uri uri) {
            if (requestCode == READ_REQUEST_CODE) {
                try {
                    String json = FileUriUtils.openUriForRead(getActivity(), uri);
                    if (TextUtils.isEmpty(json)) {
                        Toast.makeText(getActivity(), getString(R.string.pref_empty_file), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = getPrefs().getString(KeyBoardControllerConfigurationLoader.OSC_PREFERENCE, KeyBoardControllerConfigurationLoader.OSC_PREFERENCE_VALUE);
                    SharedPreferences.Editor prefEditor = requireActivity().getSharedPreferences(name, Activity.MODE_PRIVATE).edit();
                    JSONObject object = new JSONObject(json);
                    Iterator it = object.keys();
                    prefEditor.clear();
                    while (it.hasNext()) {
                        String key = (String) it.next();// 获得key
                        String value = object.getString(key);// 获得value
                        prefEditor.putString(key, value);
                    }
                    prefEditor.apply();
                    Toast.makeText(getActivity(), getString(R.string.pref_import_success), Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(getActivity(), getString(R.string.pref_error_occurred) + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
                return;
            }

            if (requestCode == READ_REQUEST_SPECIAL_CODE) {
                try {
                    String json = FileUriUtils.openUriForRead(getActivity(), uri);
                    if (TextUtils.isEmpty(json)) {
                        Toast.makeText(getActivity(), getString(R.string.pref_empty_file), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SharedPreferences.Editor prefEditor = getActivity().getSharedPreferences(GameMenu.PREF_NAME, Activity.MODE_PRIVATE).edit();
                    prefEditor.putString(GameMenu.KEY_NAME, json);
                    prefEditor.apply();
                    Toast.makeText(getActivity(), getString(R.string.pref_import_success), Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(getActivity(), getString(R.string.pref_error_occurred) + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        }

        @Override
        public void onDisplayPreferenceDialog(@NonNull Preference preference) {
            if (preference instanceof ConfirmDeleteOscPreference) {
                DialogFragment dialogFragment = ConfirmDeleteOscPreference.DialogFragmentCompat.newInstance(preference.getKey());
                dialogFragment.setTargetFragment(this, 0);
                dialogFragment.show(getFragmentManager(), null);
            } else if (preference instanceof ConfirmDeleteKeyboardPreference) {
                DialogFragment dialogFragment = ConfirmDeleteKeyboardPreference.DialogFragmentCompat.newInstance(preference.getKey());
                dialogFragment.setTargetFragment(this, 0);
                dialogFragment.show(getFragmentManager(), null);
            } else super.onDisplayPreferenceDialog(preference);
        }

        private File getJsonContent(Context context,File file){
            String name = getPrefs().getString(KeyBoardControllerConfigurationLoader.OSC_PREFERENCE, KeyBoardControllerConfigurationLoader.OSC_PREFERENCE_VALUE);
            SharedPreferences pref = context.getSharedPreferences(name, Activity.MODE_PRIVATE);
            Map<String,?> map = pref.getAll();
            File file1= new File(file,name+".json");
            String jsonStr=new Gson().toJson(map);
            if(!FileUriUtils.writerFileString(file1,jsonStr)){
                return null;
            }
            return file1;
        }

        //获取所有设置项配置文件
        private File getAllJsonData(File file){
            SharedPreferences pref = getPrefs();
            Map<String,?> map = pref.getAll();
            //获取适配电脑的数据库信息
//            List<ComputerDetails> map= new ComputerDatabaseManager(context).getAllComputers();
            File file1= new File(file,"allJSON.json");
            String jsonStr=new Gson().toJson(map);
            if(!FileUriUtils.writerFileString(file1,jsonStr)){
                return null;
            }
            return file1;
        }
    }
}

