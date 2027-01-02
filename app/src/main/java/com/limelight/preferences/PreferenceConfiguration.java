package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.preference.PreferenceManager;
import android.view.Display;

import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.profiles.ProfilesManager;

public class PreferenceConfiguration {

    public boolean enableAsyncDecoder = false;

    public enum ScaleMode {
        FIT,
        FILL,
        STRETCH
    }

    public enum FormatOption {
        AUTO,
        FORCE_AV1,
        FORCE_HEVC,
        FORCE_H264,
    };

    public enum AnalogStickForScrolling {
        NONE,
        RIGHT,
        LEFT
    }

    public static final String CUSTOM_BITRATE_PREF_STRING = "edit_diy_bitrate";
    public static final String CUSTOM_REFRESH_RATE_PREF_STRING = "custom_refresh_rate";
    public static final String CUSTOM_RESOLUTION_PREF_STRING = "edit_diy_w_h";

    private static final String LEGACY_RES_FPS_PREF_STRING = "list_resolution_fps";
    private static final String LEGACY_ENABLE_51_SURROUND_PREF_STRING = "checkbox_51_surround";
    private static final String LEGACY_STRETCH_PREF_STRING = "checkbox_stretch_video";
    private static final String LEGACY_ENFORCE_REFRESH_RATE_STRING = "checkbox_enforce_refresh_rate";

    public static final String RESOLUTION_PREF_STRING = "list_resolution";
    public static final String FPS_PREF_STRING = "list_fps";
    public static final String BITRATE_PREF_STRING = "seekbar_bitrate_kbps";
    private static final String BITRATE_PREF_OLD_STRING = "seekbar_bitrate";
    private static final String METERED_BITRATE_PREF_STRING = "seekbar_metered_bitrate_kbps";
    public static final String METERED_FIT_SCREEN_PREF_STRING = "checkbox_metered_fit_screen";
    private static final String ENABLE_ULTRA_LOW_LATENCY_PREF_STRING = "checkbox_ultra_low_latency";
    private static final String MTK_CODEC2_GAME_MODE_PREF_STRING = "checkbox_mtk_codec2_game_mode";
    private static final String PREFER_BIG_CORES_PREF_STRING = "checkbox_prefer_big_cores";
    // Vsync-targeted presentation in Balanced pacing (Android 13+): auto (smoothest on Realtek TV
    // decoders, off elsewhere), fast (intermediate: less delay), on (smoothest), off
    public static final String VSYNC_PRESENT_PREF_STRING = "vsync_present";
    // Experimental: in "Prefer lowest latency", even steps with 120 fps on a 60 Hz screen
    private static final String EVEN_MOTION_PREF_STRING = "checkbox_even_motion";
    // Experimental: in "Prefer lowest latency" (Android 13+), never two frames for the same screen refresh
    public static final String ONE_FRAME_PER_REFRESH_PREF_STRING = "checkbox_one_frame_per_refresh";
    // One-time flag: the option is shown to everybody now
    private static final String ONE_FRAME_PER_REFRESH_SHOWN_PREF_STRING = "one_frame_per_refresh_shown_v1";
    public static final String VSYNC_PRESENT_AUTO = "auto";
    public static final String VSYNC_PRESENT_ON = "on";
    public static final String VSYNC_PRESENT_FAST = "fast";
    public static final String VSYNC_PRESENT_OFF = "off";
    private static final String ENFORCE_DISPLAY_MODE_PREF_STRING = "checkbox_enforce_display_mode";
    private static final String USE_VIRTUAL_DISPLAY_PREF_STRING = "checkbox_use_virtual_display";
    private static final String AUTO_INVERT_VIDEO_RESOLUTION_PREF_STRING = "checkbox_auto_invert_video_resolution";
    private static final String RESOLUTION_SCALE_FACTOR_PREF_STRING = "seekbar_resolution_scale_factor";
    private static final String RESUME_WITHOUT_CONFIRM_PREF_STRING = "checkbox_resume_without_confirm";
    private static final String VIDEO_SCALE_MODE_PREF_STRING = "list_video_scale_mode";
    private static final String SOPS_PREF_STRING = "checkbox_enable_sops";
    private static final String DISABLE_TOASTS_PREF_STRING = "checkbox_disable_warnings";
    private static final String HOST_AUDIO_PREF_STRING = "checkbox_host_audio";
    private static final String DEADZONE_PREF_STRING = "seekbar_deadzone";
    private static final String OSC_OPACITY_PREF_STRING = "seekbar_osc_opacity";
    private static final String LANGUAGE_PREF_STRING = "list_languages";
    private static final String SMALL_ICONS_PREF_STRING = "checkbox_small_icon_mode";
    private static final String MULTI_CONTROLLER_PREF_STRING = "checkbox_multi_controller";
    static final String AUDIO_CONFIG_PREF_STRING = "list_audio_config";
    private static final String USB_DRIVER_PREF_SRING = "checkbox_usb_driver";
    public static final String VIDEO_FORMAT_PREF_STRING = "video_format";
    private static final String ONSCREEN_CONTROLLER_PREF_STRING = "checkbox_show_onscreen_controls";
    private static final String CHECKBOX_HIDE_OSC_WHEN_HAS_GAMEPAD = "checkbox_hide_osc_when_has_gamepad";
    private static final String ONLY_L3_R3_PREF_STRING = "checkbox_only_show_L3R3";
    private static final String SHOW_GUIDE_BUTTON_PREF_STRING = "checkbox_show_guide_button";
    private static final String LEGACY_DISABLE_FRAME_DROP_PREF_STRING = "checkbox_disable_frame_drop";
    public static final String ENABLE_HDR_PREF_STRING = "checkbox_enable_hdr";
    private static final String CHECKBOX_ENABLE_ASYNC_DECODER = "checkbox_enable_async_decoder";
    /** What decides how fast and how smooth the video is, for GoodSettings. */
    public static final java.util.List<String> VIDEO_KEYS = java.util.Arrays.asList(RESOLUTION_PREF_STRING, FPS_PREF_STRING,
            BITRATE_PREF_STRING, "video_format", "checkbox_enable_hdr", "frame_pacing",
            ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, MTK_CODEC2_GAME_MODE_PREF_STRING, VSYNC_PRESENT_PREF_STRING,
            EVEN_MOTION_PREF_STRING, ONE_FRAME_PER_REFRESH_PREF_STRING, CHECKBOX_ENABLE_ASYNC_DECODER,
            ENFORCE_DISPLAY_MODE_PREF_STRING, "checkbox_reduce_refresh_rate");

    private static final String ENABLE_PIP_PREF_STRING = "checkbox_enable_pip";
    private static final String IDLE_DISCONNECT_PREF_STRING = "list_idle_disconnect_minutes";
    private static final String IDLE_DISCONNECT_QUIT_APP_PREF_STRING = "checkbox_idle_disconnect_quit_app";
    private static final String ENABLE_PERF_OVERLAY_STRING = "checkbox_enable_perf_overlay";
    private static final String ENABLE_PERF_LOGGING = "checkbox_enable_perf_logging";
    private static final String BIND_ALL_USB_STRING = "checkbox_usb_bind_all";
    private static final String MOUSE_EMULATION_STRING = "checkbox_mouse_emulation";
    private static final String REMEMBER_MOUSE_MODE_PREF_STRING = "checkbox_remember_mouse_mode";
    private static final String ANALOG_SCROLLING_PREF_STRING = "analog_scrolling";
    private static final String MOUSE_NAV_BUTTONS_STRING = "checkbox_mouse_nav_buttons";
    static final String UNLOCK_FPS_STRING = "checkbox_unlock_fps";
    private static final String VIBRATE_OSC_PREF_STRING = "checkbox_vibrate_osc";
    private static final String VIBRATE_FALLBACK_PREF_STRING = "checkbox_vibrate_fallback";
    private static final String VIBRATE_FALLBACK_STRENGTH_PREF_STRING = "seekbar_vibrate_fallback_strength";
    private static final String FLIP_FACE_BUTTONS_PREF_STRING = "checkbox_flip_face_buttons";
//    static final String TOUCHSCREEN_TRACKPAD_PREF_STRING = "checkbox_touchscreen_trackpad";
    private static final String LATENCY_TOAST_PREF_STRING = "checkbox_enable_post_stream_toast";
    public static final String FRAME_PACING_PREF_STRING = "frame_pacing";
    // LFR, removed: only read to migrate it
    private static final String LOW_LATENCY_FRAME_BALANCE_PREF_STRING = "pref_low_latency_frame_balance";
    private static final String ABSOLUTE_MOUSE_MODE_PREF_STRING = "checkbox_absolute_mouse_mode";
    private static final String ENABLE_AUDIO_FX_PREF_STRING = "checkbox_enable_audiofx";
    private static final String REDUCE_REFRESH_RATE_PREF_STRING = "checkbox_reduce_refresh_rate";
    private static final String FULL_RANGE_PREF_STRING = "checkbox_full_range";
    private static final String GAMEPAD_TOUCHPAD_AS_MOUSE_PREF_STRING = "checkbox_gamepad_touchpad_as_mouse";
    private static final String GAMEPAD_MOTION_SENSORS_PREF_STRING = "checkbox_gamepad_motion_sensors";
    private static final String GAMEPAD_MOTION_FALLBACK_PREF_STRING = "checkbox_gamepad_motion_fallback";
    private static final String FORCE_MOTION_SENSORS_FALLBACK_PREF_STRING = "checkbox_force_device_motion";

    private static final String ENABLE_RUMBLE_PREF_STRING = "checkbox_enable_rumble";
    private static final String PREVENT_PACKET_LOSS_PREF_STRING = "checkbox_prevent_packet_loss";

    private static final String LIST_ONSCREEN_KEYBOARD_ALIGN_MODE = "list_onscreen_keyboard_align_mode";

    private static final String CHECKBOX_ENABLE_BATTERY_REPORT = "checkbox_gamepad_enable_battery_report";
    private static final String CHECKBOX_FORCE_QWERTY = "checkbox_force_qwerty";
    private static final String CHECKBOX_BACK_AS_META = "checkbox_back_as_meta";
    private static final String CHECKBOX_IGNORE_SYNTH_EVENTS = "checkbox_ignore_synth_events";
    private static final String CHECKBOX_BACK_AS_GUIDE = "checkbox_back_as_guide";
    private static final String CHECKBOX_SMART_CLIPBOARD_SYNC = "checkbox_smart_clipboard_sync";
    private static final String CHECKBOX_SMART_CLIPBOARD_SYNC_TOAST = "checkbox_smart_clipboard_sync_toast";
    private static final String CHECKBOX_HIDE_CLIPBOARD_CONTENT = "checkbox_hide_clipboard_content";

    private static final String CHECKBOX_ENABLE_STICKY_MODIFIER_KEY_VIRTUAL_KEYBOARD = "checkbox_enable_sticky_modifier_key_virtual_keyboard";

    private static final String CHECKBOX_ENABLE_QUIT_DIALOG = "checkbox_enable_quit_dialog";
    private static final String CHECKBOX_GAMEPAD_SHORTCUTS = "checkbox_gamepad_shortcuts";

    private static final String CHECKBOX_ENABLE_FLOATING_BUTTON = "checkbox_enable_floating_button";

    private static final String CHECKBOX_SHOW_OVERLAY_ZOOM_TOGGLE_BUTTON = "checkbox_show_overlay_zoom_toggle_button";

    //竖屏模式
    private static final String CHECKBOX_AUTO_ORIENTATION = "checkbox_auto_orientation";
    //屏幕特殊按键
    private static final String CHECKBOX_ENABLE_KEYBOARD = "checkbox_enable_keyboard";

    //屏幕特殊按键 震动
    private static final String CHECKBOX_ENABLE_KEYBOARD_VIBRATE = "checkbox_vibrate_keyboard";

    //自动摇杆
    private static final String CHECKBOX_CHECKBOX_ENABLE_ANALOG_STICK_NEW = "checkbox_enable_analog_stick_new";

    //触控屏幕灵敏度
    private static final String SEEKBAR_TOUCH_SENSITIVITY = "seekbar_touch_sensitivity_opacity_x";
    private static final String SEEKBAR_TRACKPAD_SENSITIVITY_X = "seekbar_trackpad_sensitivity_x";
    private static final String SEEKBAR_TRACKPAD_SENSITIVITY_Y = "seekbar_trackpad_sensitivity_y";
    private static final String CHECKBOX_TRACKPAD_DRAG_DROP_VIBRATION = "checkbox_trackpad_drag_drop_vibration";
    private static final String SEEKBAR_TRACKPAD_DRAG_DROP_THRESHOLD = "seekbar_trackpad_drag_drop_threshold";
    private static final String CHECKBOX_TRACKPAD_SWAP_AXIS = "checkbox_trackpad_swap_axis";

    private static final String CHECKBOX_ENABLE_COMMIT_TEXT = "checkbox_enable_commit_text";

    public static final String DEFAULT_RESOLUTION = "1280x720";
    public static final String DEFAULT_FPS = "60";
    private static final boolean DEFAULT_ENABLE_ULTRA_LOW_LATENCY = false;
    private static final boolean DEFAULT_ENFORCE_DISPLAY_MODE = false;
    private static final boolean DEFAULT_USE_VIRTUAL_DISPLAY = false;
    private static final String DEFAULT_VIDEO_SCALE_MODE = "fit";
    private static final boolean DEFAULT_AUTO_INVERT_VIDEO_RESOLUTION = true;
    private static final int DEFAULT_RESOLUTION_SCALE_FACTOR = 100;
    private static final boolean DEFAULT_RESUME_WITHOUT_CONFIRM = false;
    private static final boolean DEFAULT_SOPS = true;
    private static final boolean DEFAULT_DISABLE_TOASTS = false;
    private static final boolean DEFAULT_HOST_AUDIO = false;
    private static final int DEFAULT_DEADZONE = 5;
    private static final int DEFAULT_OPACITY = 90;
    public static final String DEFAULT_LANGUAGE = "default";
    private static final boolean DEFAULT_MULTI_CONTROLLER = true;
    private static final boolean DEFAULT_USB_DRIVER = true;
    public static final String DEFAULT_VIDEO_FORMAT = "auto";

    private static final boolean DEFAULT_ONSCREEN_CONTROLLER = false;
    private static final boolean DEFAULT_HIDE_OSC_WHEN_HAS_GAMEPAD = true;
    private static final boolean ONLY_L3_R3_DEFAULT = false;
    private static final boolean SHOW_GUIDE_BUTTON_DEFAULT = true;
    private static final boolean DEFAULT_ENABLE_HDR = false;
    private static final boolean DEFAULT_ENABLE_PIP = false;
    private static final String DEFAULT_IDLE_DISCONNECT = "30";
    private static final boolean DEFAULT_IDLE_DISCONNECT_QUIT_APP = false;
    private static final boolean DEFAULT_ENABLE_PERF_OVERLAY = false;
    private static final boolean DEFAULT_PERF_OVERLAY_BOTTOM = false;
    private static final boolean DEFAULT_ENABLE_PERF_LOGGING = false;
    private static final boolean DEFAULT_BIND_ALL_USB = false;
    private static final boolean DEFAULT_MOUSE_EMULATION = true;
    private static final boolean DEFAULT_REMEMBER_MOUSE_MODE = false;
    private static final String DEFAULT_ANALOG_STICK_FOR_SCROLLING = "right";
    private static final boolean DEFAULT_MOUSE_NAV_BUTTONS = false;
    private static final boolean DEFAULT_UNLOCK_FPS = false;
    private static final boolean DEFAULT_VIBRATE_OSC = true;
    private static final boolean DEFAULT_VIBRATE_FALLBACK = false;
    private static final int DEFAULT_VIBRATE_FALLBACK_STRENGTH = 100;
    private static final boolean DEFAULT_FLIP_FACE_BUTTONS = false;
    private static final boolean DEFAULT_TOUCHSCREEN_TRACKPAD = true;
    private static final String DEFAULT_AUDIO_CONFIG = "auto"; // 5.1 if the TV/soundbar takes it, else stereo
    private static final String AUDIO_AUTO_MIGRATED_PREF_STRING = "audio_config_auto_migrated";
    private static final boolean DEFAULT_LATENCY_TOAST = false;
    // Balanced: measured best on MediaTek Dimensity (117 fps, 1-2% stutter vs 106-110 fps,
    // 7-13% stutter with "latency"). It is also what the app always used before, because the
    // setting was overwritten with Balanced unless LFR was on.
    public static final String DEFAULT_FRAME_PACING = "balanced";
    // One-time migration flag: the "frame_pacing" value saved before it had any effect
    private static final String FRAME_PACING_MIGRATED_PREF_STRING = "frame_pacing_effective_v1";
    private static final boolean DEFAULT_ABSOLUTE_MOUSE_MODE = false;
    private static final boolean DEFAULT_ENABLE_AUDIO_FX = false;
    private static final boolean DEFAULT_REDUCE_REFRESH_RATE = false;
    private static final boolean DEFAULT_FULL_RANGE = false;
    private static final boolean DEFAULT_GAMEPAD_TOUCHPAD_AS_MOUSE = false;
    private static final boolean DEFAULT_GAMEPAD_MOTION_SENSORS = true;
    private static final boolean DEFAULT_GAMEPAD_MOTION_FALLBACK = false;
    private static final boolean DEFAULT_FORCE_MOTION_SENSORS_FALLBACK = false;
    private static final boolean DEFAULT_ENABLE_RUMBLE = true;
    private static final boolean DEFAULT_PREVENT_PACKET_LOSS = false;
    private static final boolean DEFAULT_GAMEPAD_ENABLE_BATTERY_REPORT = true;
    private static final boolean DEFAULT_FORCE_QWERTY = true;
    private static final boolean DEFAULT_SEND_META_ON_PHYSICAL_BACK = false;
    private static final boolean DEFAULT_IGNORE_SYNTH_EVENTS = false;
    private static final boolean DEFAULT_ENABLE_FLOATING_BUTTON = false;
    private static final boolean DEFAULT_BACK_AS_GUIDE = false;
    private static final boolean DEFAULT_SMART_CLIPBOARD_SYNC = false;
    private static final boolean DEFAULT_SMART_CLIPBOARD_SYNC_TOAST = true;
    private static final boolean DEFAULT_HIDE_CLIPBOARD_CONTENT = true;
    private static final boolean DEFAULT_ENABLE_STICKY_MODIFIER_KEY_VIRTUAL_KEYBOARD = true;
    private static final int DEFAULT_TRACKPAD_SENSITIVITY_X = 100;
    private static final int DEFAULT_TRACKPAD_SENSITIVITY_Y = 100;
    private static final boolean DEFAULT_TRACKPAD_DRAG_DROP_VIBRATION = false;
    private static final int DEFAULT_TRACKPAD_DRAG_DROP_THRESHOLD = 250;
    private static final boolean DEFAULT_TRACKPAD_SWAP_AXIS = false;
    private static final boolean DEFAULT_ENABLE_COMMIT_TEXT = false;
    private static final String DEFAULT_ONSCREEN_KEYBOARD_ALIGN_MODE = "center";
    private static final boolean DEFAULT_SHOW_OVERLAY_TOGGLE_BUTTON = false;

    private static final boolean DEFAULT_REMEMBER_ZOOM_PAN = false;
    private static final float DEFAULT_ZOOM_SCALE = 1.0f;
    private static final float DEFAULT_PAN_OFFSET = 0.0f;

    public static final int FRAME_PACING_MIN_LATENCY = 0;
    public static final int FRAME_PACING_BALANCED = 1;
    public static final int FRAME_PACING_CAP_FPS = 2;
    public static final int FRAME_PACING_MAX_SMOOTHNESS = 3;

    public static final String RES_360P = "640x360";
    public static final String RES_480P = "854x480";
    public static final String RES_720P = "1280x720";
    public static final String RES_1080P = "1920x1080";
    public static final String RES_1440P = "2560x1440";
    public static final String RES_4K = "3840x2160";
    public static final String RES_NATIVE = "Native";

    public int width, height, bitrate;
    public float fps;
//    public String customBitrate;
    public boolean enableUltraLowLatency;
    // MediaTek Codec2 "game mode" (vendor.mtk-codec2.game-mode / low-latency-mode) for MediaTek TVs
    public boolean mtkCodec2GameMode;
    public String customResolution;
    public String customRefreshRate;
    // Kbps on metered networks (mobile data, hotspots), or 0 for a quarter of the stream's bitrate
    public int meteredBitrate;
    // On metered networks, no more resolution than the eye can use on this screen (ScreenFit)
    public boolean meteredFitScreen;
    public FormatOption videoFormat;
    public int framePacingWarpFactor = 0;
    public int deadzonePercentage;
    public int oscOpacity;
    public int oscKeyboardOpacity;
    public int onscreenKeyboardHeight;
    public boolean onscreenKeyboardAutoFitDisabled;
    public int onscreenKeyboardWidth;
    public String onscreenKeyboardAlignMode;
    public boolean enforceDisplayMode, useVirtualDisplay, enableSops, playHostAudio, disableWarnings;
    public ScaleMode videoScaleMode;
    public String language;
    public boolean smallIconMode, multiController, usbDriver, flipFaceButtons;
    public boolean onscreenController;
    public boolean hideOSCWhenHasGamepad;
    public boolean enableBatteryReport;
    public boolean forceQwerty;
    public boolean backAsMeta;
    public boolean ignoreSynthEvents;
    public boolean backAsGuide;
    public boolean smartClipboardSync;
    public boolean smartClipboardSyncToast;
    public boolean hideClipboardContent;
    public boolean stickyModifierKey;
    public boolean onlyL3R3;
    public boolean showGuideButton;
    public boolean enableHdr;
    public boolean enablePip;
    // Desconectar si no se usa: minutos sin entrada (0 = nunca) y si además cierra el juego en el PC
    public int idleDisconnectMinutes;
    public boolean idleDisconnectQuitApp;
    public boolean enablePerfOverlay;
    public boolean enablePerfLogging;
    //简化版性能信息
    public boolean enablePerfOverlayLite;

    public boolean enablePerfOverlayLiteDialog;

    public boolean enablePerfOverlayBottom;

    public boolean enableLatencyToast;
    public boolean enableBackMenu;
    // Select + Start + L1 / R1 (Diana)
    public boolean gamepadShortcuts;
    public boolean enableFloatingButton;
    public boolean showOverlayZoomToggleButton;

    //Invert video width/height
    public boolean autoInvertVideoResolution;
    public int resolutionScaleFactor;
    public boolean resumeWithoutConfirm;
    //竖屏模式
    public boolean autoOrientation;
    //虚拟屏幕键盘按键
    public boolean enableKeyboard;
    //修复JoyCon十字键
    public boolean enableJoyConFix;

    //自由摇杆啊
    public boolean enableNewAnalogStick;

    public boolean enableFullExDisplay;

    //串流画面顶部居中显示
    public boolean alignDisplayTopCenter;

    //触控屏幕灵敏度
    public int touchSensitivityX;
    public int touchSensitivityY;
    //超出边界自动回中心点
    public boolean touchSensitivityRotationAuto;

    //触控灵敏度调节范围
    public boolean touchSensitivityGlobal;

    //多点触控灵敏度调节
    public boolean enableTouchSensitivity;

    //触控板模式灵敏度
    public int touchPadSensitivity;

    public int touchPadYSensitity;

    //多点触控模式
    public boolean enableMultiTouchScreen;

    //物理光标捕获
    public boolean enableMouseLocalCursor;

    public boolean enableMultiTouchGestures;

    //禁用内置的特殊指令
    public boolean disableDefaultExtraKeys;

    //强制使用设备自身的震动马达
    public boolean enableDeviceRumble;

    // Enable forwarding of commitText from soft keyboard
    public boolean enableCommitText;

    public boolean enableKeyboardVibrate;

    public boolean enableKeyboardSquare;

    //官方虚拟按钮风格
    public boolean enableOnScreenStyleOfficial;

    //自由摇杆背景透明度
    public int enableNewAnalogStickOpacity;

    public int trackpadSensitivityX;
    public int trackpadSensitivityY;
    public boolean trackpadDragDropVibration;
    public int trackpadDragDropThreshold;
    public boolean trackpadSwapAxis;

    public boolean bindAllUsb;
    public boolean mouseEmulation;
    public AnalogStickForScrolling analogStickForScrolling;
    public boolean mouseNavButtons;
    public boolean rememberMouseMode;
    public boolean unlockFps;
    public boolean preferBigCores;
    public String vsyncPresentMode = VSYNC_PRESENT_AUTO;
    public boolean evenMotion;
    public boolean oneFramePerRefresh;

    public boolean vibrateOsc;
    public boolean vibrateFallbackToDevice;
    public int vibrateFallbackToDeviceStrength;
    public boolean touchscreenTrackpad;
    public MoonBridge.AudioConfiguration audioConfiguration;
    // True when the surround setting is "Automatic": Game picks stereo or 5.1 from the output
    public boolean audioConfigAuto;
    public int framePacing;
    public boolean absoluteMouseMode;
    public boolean enableAudioFx;
    public boolean reduceRefreshRate;
    public boolean fullRange;
    public boolean gamepadMotionSensors;
    public boolean gamepadTouchpadAsMouse;
    public boolean gamepadMotionSensorsFallbackToDevice;
    public boolean forceMotionSensorsFallbackToDevice;
    public boolean enableRumble;
    /** Percent of what the game asks for, on the gamepad's own motors. */
    public int rumbleStrength = 100;
    /** Percent of the usual size of the on-screen stats. */
    public int perfOverlaySize = 100;
    public boolean preventPacketLoss;

    public boolean rememberZoomPan;
    public float zoomScale;
    public float panOffsetX;
    public float panOffsetY;

    private static final String CHECKBOX_REMEMBER_ZOOM_PAN = "checkbox_remember_zoom_pan";
    private static final String NUMBER_ZOOM_SCALE = "number_zoom_scale";
    private static final String NUMBER_PAN_OFFSET_X = "number_pan_offset_x";
    private static final String NUMBER_PAN_OFFSET_Y = "number_pan_offset_y";

    public static boolean isNativeResolution(int width, int height) {
        // It's not a native resolution if it matches an existing resolution option
        if (width == 640 && height == 360) {
            return false;
        }
        else if (width == 854 && height == 480) {
            return false;
        }
        else if (width == 1280 && height == 720) {
            return false;
        }
        else if (width == 1920 && height == 1080) {
            return false;
        }
        else if (width == 2560 && height == 1440) {
            return false;
        }
        else if (width == 3840 && height == 2160) {
            return false;
        }

        return true;
    }

    // If we have a screen that has semi-square dimensions, we may want to change our behavior
    // to allow any orientation and vertical+horizontal resolutions.
    public static boolean isSquarishScreen(int width, int height) {
        float longDim = Math.max(width, height);
        float shortDim = Math.min(width, height);

        // We just put the arbitrary cutoff for a square-ish screen at 1.3
        return longDim / shortDim < 1.3f;
    }

    public static boolean isSquarishScreen(Display display) {
        int width, height;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            width = display.getMode().getPhysicalWidth();
            height = display.getMode().getPhysicalHeight();
        }
        else {
            width = display.getWidth();
            height = display.getHeight();
        }

        return isSquarishScreen(width, height);
    }

    private static String convertFromLegacyResolutionString(String resString) {
        if (resString.equalsIgnoreCase("360p")) {
            return RES_360P;
        }
        else if (resString.equalsIgnoreCase("480p")) {
            return RES_480P;
        }
        else if (resString.equalsIgnoreCase("720p")) {
            return RES_720P;
        }
        else if (resString.equalsIgnoreCase("1080p")) {
            return RES_1080P;
        }
        else if (resString.equalsIgnoreCase("1440p")) {
            return RES_1440P;
        }
        else if (resString.equalsIgnoreCase("4K")) {
            return RES_4K;
        }
        else {
            // Should be unreachable
            return RES_720P;
        }
    }

    private static int getWidthFromResolutionString(String resString) {
        return Integer.parseInt(resString.split("x")[0]);
    }

    private static int getHeightFromResolutionString(String resString) {
        return Integer.parseInt(resString.split("x")[1]);
    }

    private static String getResolutionString(int width, int height) {
        switch (height) {
            case 360:
                return RES_360P;
            case 480:
                return RES_480P;
            default:
            case 720:
                return RES_720P;
            case 1080:
                return RES_1080P;
            case 1440:
                return RES_1440P;
            case 2160:
                return RES_4K;
        }
    }

    public static int getDefaultBitrate(String resString, String fpsString) {
        int width = getWidthFromResolutionString(resString);
        int height = getHeightFromResolutionString(resString);
        int fps = Math.round(Float.parseFloat(fpsString));

        // This logic is shamelessly stolen from Moonlight Qt:
        // https://github.com/moonlight-stream/moonlight-qt/blob/master/app/settings/streamingpreferences.cpp

        // Don't scale bitrate linearly beyond 60 FPS. It's definitely not a linear
        // bitrate increase for frame rate once we get to values that high.
        double frameRateFactor = (fps <= 60 ? fps : (Math.sqrt(fps / 60.f) * 60.f)) / 30.f;

        // TODO: Collect some empirical data to see if these defaults make sense.
        // We're just using the values that the Shield used, as we have for years.
        int[] pixelVals = {
            640 * 360,
            854 * 480,
            1280 * 720,
            1920 * 1080,
            2560 * 1440,
            3840 * 2160,
            -1,
        };
        int[] factorVals = {
            1,
            2,
            5,
            10,
            20,
            40,
            -1
        };

        // Calculate the resolution factor by linear interpolation of the resolution table
        float resolutionFactor;
        int pixels = width * height;
        for (int i = 0; ; i++) {
            if (pixels == pixelVals[i]) {
                // We can bail immediately for exact matches
                resolutionFactor = factorVals[i];
                break;
            }
            else if (pixels < pixelVals[i]) {
                if (i == 0) {
                    // Never go below the lowest resolution entry
                    resolutionFactor = factorVals[i];
                }
                else {
                    // Interpolate between the entry greater than the chosen resolution (i) and the entry less than the chosen resolution (i-1)
                    resolutionFactor = ((float)(pixels - pixelVals[i-1]) / (pixelVals[i] - pixelVals[i-1])) * (factorVals[i] - factorVals[i-1]) + factorVals[i-1];
                }
                break;
            }
            else if (pixelVals[i] == -1) {
                // Never go above the highest resolution entry
                resolutionFactor = factorVals[i-1];
                break;
            }
        }

        return (int)Math.round(resolutionFactor * frameRateFactor) * 1000;
    }

    public static boolean getDefaultSmallMode(Context context) {
        PackageManager manager = context.getPackageManager();
        if (manager != null) {
            // TVs shouldn't use small mode by default
            if (manager.hasSystemFeature(PackageManager.FEATURE_TELEVISION)) {
                return false;
            }

            // API 21 uses LEANBACK instead of TELEVISION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                if (manager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) {
                    return false;
                }
            }
        }

        // Use small mode on anything smaller than a 7" tablet
        return context.getResources().getConfiguration().smallestScreenWidthDp < 500;
    }

    public static int getDefaultBitrate(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        int bitrate = getDefaultBitrate(
                prefs.getString(RESOLUTION_PREF_STRING, DEFAULT_RESOLUTION),
                prefs.getString(FPS_PREF_STRING, DEFAULT_FPS));
        return capDefaultBitrateForDevice(context, bitrate);
    }

    // Fire TV decoders are specified for HEVC 4K60 at 35 Mbps (H.264 at 20 Mbps). Above that,
    // decode latency on the 4K / 4K Max sticks climbs from ~5 ms to 10-27 ms
    // (moonlight-stream/moonlight-android#1276), so don't suggest more by default.
    // Low-end sticks (Lite, 3rd gen, 4K 2018) stay at 15 Mbps.
    // The user can still pick a higher value by hand.
    public static int capDefaultBitrateForDevice(Context context, int bitrate) {
        try {
            if (context != null && com.limelight.lunimbo.setup.DeviceClass.isFireTv(context)) {
                return Math.min(bitrate,
                        com.limelight.lunimbo.setup.DeviceClass.getFireTvTier(context) == com.limelight.lunimbo.setup.DeviceClass.FireTvTier.LOW ? 15000 : 35000);
            }
            // Realtek TV decoders declare 40 Mbps at most; 30 is what was measured (1440p60 HEVC)
            if (context != null && com.limelight.lunimbo.setup.DeviceClass.isTv(context) && isRealtekSoc()) {
                return Math.min(bitrate, 30000);
            }
        } catch (Throwable ignored) {}
        return bitrate;
    }

    /** Codec setting value ("auto", "forceav1", "forceh265", "neverh265") to its option; null if unknown. */
    public static FormatOption formatFromValue(String str) {
        switch (str) {
            case "auto": return FormatOption.AUTO;
            case "forceav1": return FormatOption.FORCE_AV1;
            case "forceh265": return FormatOption.FORCE_HEVC;
            case "neverh265": return FormatOption.FORCE_H264;
            default: return null;
        }
    }

    /** Frame pacing setting value (video_frame_pacing_values) applied the same way readPreferences() does. */
    public static void applyFramePacingValue(PreferenceConfiguration config, String str) {
        config.framePacingWarpFactor = 0;
        switch (str) {
            case "balanced": config.framePacing = FRAME_PACING_BALANCED; break;
            case "cap-fps": config.framePacing = FRAME_PACING_CAP_FPS; break;
            case "smoothness": config.framePacing = FRAME_PACING_MAX_SMOOTHNESS; break;
            case "warp": config.framePacing = FRAME_PACING_MIN_LATENCY; config.framePacingWarpFactor = 2; break;
            case "warp2": config.framePacing = FRAME_PACING_MIN_LATENCY; config.framePacingWarpFactor = 4; break;
            default: config.framePacing = FRAME_PACING_MIN_LATENCY; break;
        }
    }

    private static FormatOption getVideoFormatValue(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);

        String str = prefs.getString(VIDEO_FORMAT_PREF_STRING, DEFAULT_VIDEO_FORMAT);
        if (str.equals("auto")) {
            return FormatOption.AUTO;
        }
        else if (str.equals("forceav1")) {
            return FormatOption.FORCE_AV1;
        }
        else if (str.equals("forceh265")) {
            return FormatOption.FORCE_HEVC;
        }
        else if (str.equals("neverh265")) {
            return FormatOption.FORCE_H264;
        }
        else {
            // Should never get here
            return FormatOption.AUTO;
        }
    }

    private static ScaleMode getVideoScaleMode(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);

        String str = prefs.getString(VIDEO_SCALE_MODE_PREF_STRING, DEFAULT_VIDEO_SCALE_MODE);
        if (str.equals("fit")) {
            return ScaleMode.FIT;
        }
        else if (str.equals("fill")) {
            return ScaleMode.FILL;
        }
        else if (str.equals("stretch")) {
            return ScaleMode.STRETCH;
        }
        else {
            // Should never get here
            return ScaleMode.FIT;
        }
    }

    public static String getSelectedFramePacingName(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        return prefs.getString(FRAME_PACING_PREF_STRING, DEFAULT_FRAME_PACING);
    }

    
    /**
     * True on MediaTek SoCs (Dimensity phones, Fire TV Stick 4K / 4K Max, MediaTek TVs).
     */
    public static boolean isMediaTekSoc() {
        return com.limelight.lunimbo.setup.DeviceClass.isMediaTek();
    }

    /**
     * "Frame pacing" that suits this device: "Prefer lowest latency" everywhere except Realtek TVs.
     * Measured:
     * - Fire TV Stick 4K Max (AFTKA, MT8696), 1080p60 over ADB: Balanced 103-112 ms whatever the
     *   codec, "Prefer lowest latency" 50-69 ms (HEVC) / 58-63 ms (H.264), still ~60 fps.
     * - Poco X6 Pro (Dimensity 8300): 19 ms with Balanced, 8 ms with "Prefer lowest latency";
     *   pacing slightly less even in some runs, accepted since latency is the priority.
     * - TCL (Realtek RTD2875P): Balanced + display sync is smoother there (PR 15), so it stays.
     * Other TVs and phones get the same as Fire TV / Dimensity until measured otherwise; the
     * per-session suggestions (SessionStats) catch a device where that's slower.
     */
    public static String recommendedFramePacing(Context context) {
        if (com.limelight.lunimbo.setup.DeviceClass.isTv(context) && isRealtekSoc()) {
            return DEFAULT_FRAME_PACING;
        }
        return "latency";
    }

    /** Stores a frame pacing choice so the one-time "latency to Balanced" migration leaves it alone. */
    public static void putFramePacing(SharedPreferences.Editor ed, String value) {
        ed.putString(FRAME_PACING_PREF_STRING, value).putBoolean(FRAME_PACING_MIGRATED_PREF_STRING, true);
    }

    // For DeviceSetup (kept apart from the private constant so it doesn't collide with other changes)
    public static final String ULTRA_LOW_LATENCY_KEY = ENABLE_ULTRA_LOW_LATENCY_PREF_STRING;

    // Set once the per-device defaults below have been considered, so they run a single time
    private static final String DEVICE_DEFAULTS_APPLIED_PREF_STRING = "device_defaults_applied_v2";

    /**
     * Writes defaults that depend on the device, only for preferences the user has never set.
     * Must run before PreferenceManager.setDefaultValues(), which would otherwise store the
     * generic XML defaults (720p60, auto codec) and hide the fact that nothing was chosen.
     *
     * Ultra Low Latency on MediaTek: measured on a Dimensity 8300 (c2.mtk.av1.decoder.lowlatency,
     * 2592x1220 @ 120 fps) it cut decode time from ~11.9 ms to ~7.0 ms and stutter from 27% to 2%,
     * because MediaTek decoders need the vendor keys that are skipped when only KEY_LOW_LATENCY is set.
     * Only Dimensity phones/tablets get it by default: MediaTek TV chips (Fire TV MT8696) were never
     * measured with those keys, and on Android 10 and older the option changes nothing anyway.
     *
     * Resolution, frame rate and codec come from {@link #pickDeviceVideoDefaults}. The bitrate is
     * never stored here: while the user hasn't moved it, it follows the resolution and frame rate.
     */
    /**
     * Ultra Low Latency on by default wherever it changes something: Dimensity phones, and any
     * device whose hardware decoder has Android 11's low-latency mode (without the option only
     * that standard key is sent, with it the vendor keys go too). Measured: Dimensity 8300
     * 11.9 -> 7.0 ms decode; a MediaTek TV and a Honor tablet clearly smoother. If the vendor
     * keys make configure() fail, the decoder retries without them.
     */
    private static final String ULL_AUTO_MIGRATED_PREF_STRING = "diana_ull_auto_migrated";
    private static final String EVEN_MOTION_FIRE_TV_PREF_STRING = "lunimbo_even_motion_fire_tv_v1";

    public static boolean recommendUltraLowLatency(Context context) {
        return com.limelight.lunimbo.setup.DeviceClass.isDimensity(context) ||
                com.limelight.binding.video.MediaCodecHelper.ultraLowLatencyHasEffect();
    }

    /**
     * Whether "One frame per refresh" can act with these settings: Android 13+, "Prefer lowest
     * latency" and a screen with at least as many Hz as fps (5% margin, like OneFramePerRefresh).
     * It is only offered (OptimizedPresets), never turned on by itself: measured only on a Poco
     * X6 Pro at 120 fps, where frames dropped by Android went from 7-8% to 0.02-0.13% for about
     * 3 ms more delay.
     */
    public static boolean canUseOneFramePerRefresh(int sdk, String pacing, int fps, float screenHz) {
        return sdk >= 33 && "latency".equals(pacing) && screenHz >= fps * 0.95f;
    }

    /** Stores the choice so forgetHiddenOneFramePerRefresh() doesn't take it for an old hidden one. */
    public static void putOneFramePerRefresh(SharedPreferences.Editor ed, boolean on) {
        ed.putBoolean(ONE_FRAME_PER_REFRESH_PREF_STRING, on)
                .putBoolean(ONE_FRAME_PER_REFRESH_SHOWN_PREF_STRING, true);
    }

    /** The same, for the messages after a stream. */
    public static java.util.Map<String, Boolean> oneFramePerRefreshOn() {
        java.util.Map<String, Boolean> values = new java.util.LinkedHashMap<>();
        values.put(ONE_FRAME_PER_REFRESH_PREF_STRING, true);
        values.put(ONE_FRAME_PER_REFRESH_SHOWN_PREF_STRING, true);
        return values;
    }

    public static boolean isOneFramePerRefreshOff(Context context) {
        return !ProfilesManager.getInstance().getOverlayingSharedPreferences(context)
                .getBoolean(ONE_FRAME_PER_REFRESH_PREF_STRING, false);
    }

    public static void applyDeviceSpecificDefaults(Context context) {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            SharedPreferences.Editor ed = prefs.edit();
            boolean changed = false;

            if (!prefs.contains(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING) && recommendUltraLowLatency(context)) {
                ed.putBoolean(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, true);
                changed = true;
            }
            // Once, for installs from before it was automatic outside Dimensity: setDefaultValues()
            // had already stored "off" without the user choosing it. Anyone can turn it off again.
            if (!prefs.getBoolean(ULL_AUTO_MIGRATED_PREF_STRING, false)) {
                ed.putBoolean(ULL_AUTO_MIGRATED_PREF_STRING, true);
                if (!prefs.getBoolean(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, false) && recommendUltraLowLatency(context)) {
                    ed.putBoolean(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, true);
                }
                changed = true;
            }

            // Once: a Fire TV says 60 Hz and refreshes at 59.94, so 120 fps come with bursts of micro-stutter
            // without this. It only acts at 120 fps with the lowest latency. Anyone can turn it off again.
            if (!prefs.getBoolean(EVEN_MOTION_FIRE_TV_PREF_STRING, false) &&
                    com.limelight.lunimbo.setup.DeviceClass.isFireTv(context)) {
                ed.putBoolean(EVEN_MOTION_FIRE_TV_PREF_STRING, true);
                ed.putBoolean(EVEN_MOTION_PREF_STRING, true);
                changed = true;
            }

            if (!prefs.contains(FRAME_PACING_PREF_STRING) &&
                    !DEFAULT_FRAME_PACING.equals(recommendedFramePacing(context))) {
                putFramePacing(ed, recommendedFramePacing(context));
                changed = true;
            }

            if (!prefs.getBoolean(DEVICE_DEFAULTS_APPLIED_PREF_STRING, false)) {
                ed.putBoolean(DEVICE_DEFAULTS_APPLIED_PREF_STRING, true);
                changed = true;

                // Fresh installs, and older installs whose video settings were never touched
                // (still the XML 720p60 with no bitrate chosen). Anything else is the user's choice.
                if (videoSettingsUntouched(prefs)) {
                    String[] d = pickDeviceVideoDefaults(context);
                    if (d != null) {
                        ed.putString(RESOLUTION_PREF_STRING, d[0]);
                        ed.putString(FPS_PREF_STRING, d[1]);
                        if (d[2] != null) {
                            ed.putString(VIDEO_FORMAT_PREF_STRING, d[2]);
                        }
                        com.limelight.LimeLog.info("DeviceClass: default video " + d[0] + "@" + d[1] +
                                " codec=" + (d[2] != null ? d[2] : DEFAULT_VIDEO_FORMAT) +
                                " bitrate=" + capDefaultBitrateForDevice(context, getDefaultBitrate(d[0], d[1])) + " kbps");
                    }
                }
            }

            if (changed) {
                ed.apply();
            }
        } catch (Throwable t) {
            com.limelight.LimeLog.warning("DeviceClass: could not apply device defaults: " + t);
        }
    }

    /** What applyDeviceSpecificDefaults() and the automatic bitrate give on this device, as text. */
    public static java.util.Map<String, String> deviceDefaults(Context context) {
        java.util.Map<String, String> values = new java.util.HashMap<>();
        values.put(FRAME_PACING_PREF_STRING, recommendedFramePacing(context));
        if (recommendUltraLowLatency(context)) {
            values.put(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, "true");
        }
        String[] d = pickDeviceVideoDefaults(context);
        if (d != null) {
            values.put(RESOLUTION_PREF_STRING, d[0]);
            values.put(FPS_PREF_STRING, d[1]);
            if (d[2] != null) {
                values.put(VIDEO_FORMAT_PREF_STRING, d[2]);
            }
            values.put(BITRATE_PREF_STRING,
                    Integer.toString(capDefaultBitrateForDevice(context, getDefaultBitrate(d[0], d[1]))));
        }
        return values;
    }

    private static boolean videoSettingsUntouched(SharedPreferences prefs) {
        return !prefs.contains(LEGACY_RES_FPS_PREF_STRING) &&
                !prefs.contains(BITRATE_PREF_STRING) &&
                !prefs.contains(BITRATE_PREF_OLD_STRING) &&
                DEFAULT_RESOLUTION.equals(prefs.getString(RESOLUTION_PREF_STRING, DEFAULT_RESOLUTION)) &&
                DEFAULT_FPS.equals(prefs.getString(FPS_PREF_STRING, DEFAULT_FPS)) &&
                DEFAULT_VIDEO_FORMAT.equals(prefs.getString(VIDEO_FORMAT_PREF_STRING, DEFAULT_VIDEO_FORMAT));
    }

    /**
     * Best measured starting point for this device: {resolution, fps, codec or null for "auto"}.
     * Null keeps the generic defaults.
     *
     * - TV, box, Fire TV: 1080p60 (bitrate then defaults to 20 Mbps, 15 on low-end Fire TV sticks).
     *   Fire TV 4K Max (MT8696): HEVC/H.264 ~6 ms, AV1 ~24 ms. TCL G10 (Realtek RTD2875P): HEVC
     *   7.8-8 ms, H.264 14 ms. So HEVC on Fire TV, MediaTek and Realtek TVs; AV1 is never offered
     *   on TVs unless forced. Realtek TVs get 1440p60 HEVC: see below.
     * - Dimensity phone: native resolution without the notch area, up to 120 fps, AV1 when there
     *   is a hardware AV1 decoder. Poco X6 Pro (Dimensity 8300): 2592x1220 @ 120, ~47 Mbps,
     *   117-118 fps with 6-7 ms decode.
     * - Other phones and tablets that aren't low-end: 1080p60.
     */
    public static String[] pickDeviceVideoDefaults(Context context) {
        if (com.limelight.lunimbo.setup.DeviceClass.isTv(context)) {
            String codec = null;
            if ((com.limelight.lunimbo.setup.DeviceClass.isFireTv(context) || isMediaTekSoc() || isRealtekSoc()) &&
                    com.limelight.lunimbo.setup.DeviceClass.hasHardwareDecoder("video/hevc")) {
                codec = "forceh265";
            }
            // TCL with a Realtek RTD6748: HEVC smears colours at 1080p and is clean at 1440p, with the
            // same delay. Another TCL (RTD2875P) was also played at 1440p without trouble.
            if (isRealtekSoc() && codec != null &&
                    com.limelight.lunimbo.setup.DeviceClass.hardwareDecoderHandles("video/hevc", 2560, 1440, 60)) {
                return new String[] {RES_1440P, "60", codec};
            }
            return new String[] {RES_1080P, "60", codec};
        }

        if (com.limelight.lunimbo.setup.DeviceClass.isLowEnd(context)) {
            return null;
        }

        int[] screen = getNativeResolutionWithoutCutout(context);
        if (screen == null) {
            return null;
        }

        if (com.limelight.lunimbo.setup.DeviceClass.isDimensity(context)) {
            boolean av1 = com.limelight.lunimbo.setup.DeviceClass.hasHardwareDecoder("video/av01");
            String mime = av1 ? "video/av01" : "video/hevc";
            int maxFps = Math.round(getMaxDisplayRefreshRate(context));
            int fps = 60;
            for (int candidate : new int[] {120, 90}) {
                if (maxFps >= candidate - 2 &&
                        com.limelight.lunimbo.setup.DeviceClass.hardwareDecoderHandles(mime, screen[0], screen[1], candidate)) {
                    fps = candidate;
                    break;
                }
            }
            return new String[] {screen[0] + "x" + screen[1], Integer.toString(fps), av1 ? "forceav1" : null};
        }

        // Screens of 1080 lines or more; smaller phones keep 720p
        if (screen[1] >= 1080) {
            return new String[] {RES_1080P, "60", null};
        }
        return null;
    }

    public static boolean isRealtekSoc() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MANUFACTURER != null &&
                    Build.SOC_MANUFACTURER.toLowerCase(java.util.Locale.US).contains("realtek")) {
                return true;
            }
        } catch (Throwable ignored) {}
        String hw = (Build.HARDWARE + " " + Build.BOARD).toLowerCase(java.util.Locale.US);
        return hw.contains("realtek") || hw.contains("rtd");
    }

    private static Display getDefaultDisplay(Context context) {
        android.hardware.display.DisplayManager dm =
                (android.hardware.display.DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        return dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
    }

    /** Whether the screen has a mode at least this tall (TVs often run their menus at 1080p). */
    public static boolean hasDisplayMode(Context context, int height) {
        Display display = getDefaultDisplay(context);
        if (display == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false;
        }
        for (Display.Mode mode : display.getSupportedModes()) {
            if (Math.min(mode.getPhysicalWidth(), mode.getPhysicalHeight()) >= height) {
                return true;
            }
        }
        return false;
    }

    /** Whether the screen has a mode at least this tall at this refresh rate or more (1080p120 on a TV). */
    public static boolean hasDisplayMode(Context context, int height, float minHz) {
        Display display = getDefaultDisplay(context);
        if (display == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false;
        }
        for (Display.Mode mode : display.getSupportedModes()) {
            if (Math.min(mode.getPhysicalWidth(), mode.getPhysicalHeight()) >= height && mode.getRefreshRate() >= minHz) {
                return true;
            }
        }
        return false;
    }

    /** The modes of the output in use, the current one first; empty before Android 6. */
    static java.util.List<com.limelight.lunimbo.video.OutputModes.Mode> outputModes(Context context) {
        java.util.List<com.limelight.lunimbo.video.OutputModes.Mode> modes = new java.util.ArrayList<>();
        Display display = getDefaultDisplay(context);
        if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            modes.add(outputMode(display.getMode()));
            for (Display.Mode mode : display.getSupportedModes()) {
                modes.add(outputMode(mode));
            }
        }
        return modes;
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.M)
    private static com.limelight.lunimbo.video.OutputModes.Mode outputMode(Display.Mode mode) {
        return new com.limelight.lunimbo.video.OutputModes.Mode(mode.getModeId(), mode.getPhysicalWidth(),
                mode.getPhysicalHeight(), mode.getRefreshRate());
    }

    /**
     * A TV, box or stick whose output has 1080p at 120 Hz and whose decoder says it takes it. Not Realtek:
     * on a TCL the decoder said so too, and 1080p120 took 246 ms.
     */
    public static boolean outputTakes1080p120(Context context) {
        return com.limelight.lunimbo.setup.DeviceClass.isTv(context) && !isRealtekSoc() &&
                hasDisplayMode(context, 1080, 118) &&
                com.limelight.lunimbo.setup.DeviceClass.hasHardwareDecoder("video/hevc") &&
                com.limelight.lunimbo.setup.DeviceClass.hardwareDecoderHandles("video/hevc", 1920, 1080, 120);
    }

    /** Whether it also has 120 Hz without going below this resolution, such as "3840x2160". */
    public static boolean outputTakes120At(Context context, String resolution) {
        return outputTakes1080p120(context) && com.limelight.lunimbo.video.OutputModes.maxHz(outputModes(context),
                getWidthFromResolutionString(resolution), getHeightFromResolutionString(resolution)) >= 118;
    }

    /**
     * A TV or box whose output has 4K at 60 Hz and whose decoder says it takes it. Not Fire TV: one took
     * 71 ms at 4K60, and another 34 at 1080p120.
     */
    public static boolean outputTakes4k60(Context context) {
        return com.limelight.lunimbo.setup.DeviceClass.isTv(context) &&
                !com.limelight.lunimbo.setup.DeviceClass.isFireTv(context) &&
                // Before Android 10 the decoder's answer can't be trusted, so not with little memory
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !com.limelight.lunimbo.setup.DeviceClass.isLowEnd(context)) &&
                hasDisplayMode(context, 2160, 59) &&
                com.limelight.lunimbo.setup.DeviceClass.hasHardwareDecoder("video/hevc") &&
                com.limelight.lunimbo.setup.DeviceClass.hardwareDecoderHandles("video/hevc", 3840, 2160, 60);
    }

    /** Whether the screen declares a mode at about this refresh rate. */
    static boolean hasRefreshRate(Context context, int hz) {
        Display display = getDefaultDisplay(context);
        if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (Display.Mode mode : display.getSupportedModes()) {
                if (Math.abs(mode.getRefreshRate() - hz) <= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    public static float getMaxDisplayRefreshRate(Context context) {
        Display display = getDefaultDisplay(context);
        if (display == null) {
            return 60;
        }
        float max = display.getRefreshRate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (Display.Mode mode : display.getSupportedModes()) {
                max = Math.max(max, mode.getRefreshRate());
            }
        }
        return max;
    }

    /**
     * Landscape {width, height} of the screen minus the notch / camera cutout: the same value as the
     * "Native" resolution entry in settings (not "Native full screen").
     */
    @SuppressWarnings("deprecation")
    private static int[] getNativeResolutionWithoutCutout(Context context) {
        Display display = getDefaultDisplay(context);
        if (display == null) {
            return null;
        }
        android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
        display.getRealMetrics(metrics);
        int widthInsets = 0, heightInsets = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.view.DisplayCutout cutout = display.getCutout();
            if (cutout != null) {
                widthInsets = cutout.getSafeInsetLeft() + cutout.getSafeInsetRight();
                heightInsets = cutout.getSafeInsetTop() + cutout.getSafeInsetBottom();
            }
        }
        int w = Math.max(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets);
        int h = Math.min(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets);
        if (w <= 0 || h <= 0) {
            return null;
        }
        // Decoders want even sizes
        return new int[] {w & ~1, h & ~1};
    }

    /**
     * LFR always used lowest-latency pacing whatever was chosen: keep that for whoever had it on.
     * @return the frame pacing to store, or null if it doesn't change
     */
    private static String framePacingWithoutLfr(Object lfr, Object framePacing) {
        if (!Boolean.TRUE.equals(lfr) || "warp".equals(framePacing) || "warp2".equals(framePacing)) {
            return null;
        }
        return "latency";
    }

    private static void migrateLfr(SharedPreferences prefs) {
        if (!prefs.contains(LOW_LATENCY_FRAME_BALANCE_PREF_STRING)) {
            return;
        }
        SharedPreferences.Editor ed = prefs.edit().remove(LOW_LATENCY_FRAME_BALANCE_PREF_STRING);
        String framePacing = framePacingWithoutLfr(prefs.getBoolean(LOW_LATENCY_FRAME_BALANCE_PREF_STRING, false),
                prefs.getString(FRAME_PACING_PREF_STRING, null));
        if (framePacing != null) {
            putFramePacing(ed, framePacing);
        }
        ed.apply();
    }

    /** Same migration for the options stored in a settings profile. */
    public static void migrateLfr(java.util.Map<String, Object> profileOptions) {
        if (profileOptions == null || !profileOptions.containsKey(LOW_LATENCY_FRAME_BALANCE_PREF_STRING)) {
            return;
        }
        String framePacing = framePacingWithoutLfr(profileOptions.remove(LOW_LATENCY_FRAME_BALANCE_PREF_STRING),
                profileOptions.get(FRAME_PACING_PREF_STRING));
        if (framePacing != null) {
            profileOptions.put(FRAME_PACING_PREF_STRING, framePacing);
            profileOptions.put(FRAME_PACING_MIGRATED_PREF_STRING, true);
        }
    }

    /**
     * Whoever turned "One frame per refresh" on in the first test builds has had it hidden and ignored
     * since then. It must not come back on by itself with an update: once, turn it off, except where
     * it was still shown and working (testers).
     */
    private static void forgetHiddenOneFramePerRefresh(Context context, SharedPreferences prefs) {
        if (prefs.getBoolean(ONE_FRAME_PER_REFRESH_SHOWN_PREF_STRING, false)) {
            return;
        }
        SharedPreferences.Editor ed = prefs.edit().putBoolean(ONE_FRAME_PER_REFRESH_SHOWN_PREF_STRING, true);
        if (!com.limelight.lunimbo.stats.AnonymousStats.isTesterOptionVisible(context)) {
            ed.remove(ONE_FRAME_PER_REFRESH_PREF_STRING);
        }
        ed.apply();
    }

    private static int getFramePacingValue(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);

        // Migrate legacy never drop frames option to the new location
        if (prefs.contains(LEGACY_DISABLE_FRAME_DROP_PREF_STRING)) {
            boolean legacyNeverDropFrames = prefs.getBoolean(LEGACY_DISABLE_FRAME_DROP_PREF_STRING, false);
            prefs.edit()
                    .remove(LEGACY_DISABLE_FRAME_DROP_PREF_STRING)
                    .putString(FRAME_PACING_PREF_STRING, legacyNeverDropFrames ? "balanced" : "latency")
                    .apply();
        }

        // The stored value never had any effect until now (Balanced was always used without LFR),
        // and installs got "latency" saved automatically as the old XML default. Move "latency"
        // to Balanced once, so updating keeps the behavior users had; later choices are respected.
        if (!prefs.getBoolean(FRAME_PACING_MIGRATED_PREF_STRING, false)) {
            SharedPreferences.Editor editor = prefs.edit().putBoolean(FRAME_PACING_MIGRATED_PREF_STRING, true);
            if ("latency".equals(prefs.getString(FRAME_PACING_PREF_STRING, DEFAULT_FRAME_PACING))) {
                editor.putString(FRAME_PACING_PREF_STRING, "balanced");
            }
            editor.apply();
        }

        String str = prefs.getString(FRAME_PACING_PREF_STRING, DEFAULT_FRAME_PACING);
        if (str.equals("latency")) {
            return FRAME_PACING_MIN_LATENCY;
        }
        else if (str.equals("balanced")) {
            return FRAME_PACING_BALANCED;
        }
        else if (str.equals("cap-fps")) {
            return FRAME_PACING_CAP_FPS;
        }
        else if (str.equals("smoothness")) {
            return FRAME_PACING_MAX_SMOOTHNESS;
        }
        else {
            // Should never get here
            return FRAME_PACING_MIN_LATENCY;
        }
    }

    private static AnalogStickForScrolling getAnalogStickForScrollingValue(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);

        String str = prefs.getString(ANALOG_SCROLLING_PREF_STRING, DEFAULT_ANALOG_STICK_FOR_SCROLLING);
        if (str.equals("right")) {
            return AnalogStickForScrolling.RIGHT;
        }
        else if (str.equals("left")) {
            return AnalogStickForScrolling.LEFT;
        }
        else {
            return AnalogStickForScrolling.NONE;
        }
    }

    public static void resetStreamingSettings(Context context) {
        // We consider resolution, FPS, bitrate, HDR, and video format as "streaming settings" here
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        prefs.edit()
                .remove(BITRATE_PREF_STRING)
                .remove(BITRATE_PREF_OLD_STRING)
                .remove(LEGACY_RES_FPS_PREF_STRING)
                .remove(RESOLUTION_PREF_STRING)
                .remove(FPS_PREF_STRING)
                .remove(VIDEO_FORMAT_PREF_STRING)
                .remove(ENABLE_HDR_PREF_STRING)
                .remove(UNLOCK_FPS_STRING)
                .remove(FULL_RANGE_PREF_STRING)
                .apply();
    }

//    public static void completeLanguagePreferenceMigration(Context context) {
//        // Put our language option back to default which tells us that we've already migrated it
//        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
//        prefs.edit().putString(LANGUAGE_PREF_STRING, DEFAULT_LANGUAGE).apply();
//    }

    public static boolean isShieldAtvFirmwareWithBrokenHdr() {
        // This particular Shield TV firmware crashes when using HDR
        // https://www.nvidia.com/en-us/geforce/forums/notifications/comment/155192/
        return Build.MANUFACTURER.equalsIgnoreCase("NVIDIA") &&
                Build.FINGERPRINT.contains("PPR1.180610.011/4079208_2235.1395");
    }

    private static int perfOverlaySize(String value) {
        try {
            return Math.max(100, Integer.parseInt(value));
        } catch (NumberFormatException e) {
            return 100;
        }
    }

    public static PreferenceConfiguration readPreferences(Context context) {
        return readPreferences(context, null);
    }

    public static PreferenceConfiguration readPreferences(Context context, SharedPreferences prefs) {
        migrateLfr(androidx.preference.PreferenceManager.getDefaultSharedPreferences(context));
        forgetHiddenOneFramePerRefresh(context,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(context));
        if (prefs == null) {
            prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        }
        PreferenceConfiguration config = new PreferenceConfiguration();

        // Migrate legacy preferences to the new locations
        if (prefs.contains(LEGACY_ENABLE_51_SURROUND_PREF_STRING)) {
            if (prefs.getBoolean(LEGACY_ENABLE_51_SURROUND_PREF_STRING, false)) {
                prefs.edit()
                        .remove(LEGACY_ENABLE_51_SURROUND_PREF_STRING)
                        .putString(AUDIO_CONFIG_PREF_STRING, "51")
                        .apply();
            }
        }

        // Stereo used to be the default, so a stored "2" is almost always the old default and not a
        // choice. Move it once to "auto" (which still gives stereo where 5.1 isn't supported).
        if (!prefs.getBoolean(AUDIO_AUTO_MIGRATED_PREF_STRING, false)) {
            SharedPreferences.Editor editor = prefs.edit().putBoolean(AUDIO_AUTO_MIGRATED_PREF_STRING, true);
            if ("2".equals(prefs.getString(AUDIO_CONFIG_PREF_STRING, null))) {
                editor.putString(AUDIO_CONFIG_PREF_STRING, "auto");
            }
            editor.apply();
        }

        String str = prefs.getString(LEGACY_RES_FPS_PREF_STRING, null);
        if (str != null) {
            if (str.equals("360p30")) {
                config.width = 640;
                config.height = 360;
                config.fps = 30;
            }
            else if (str.equals("360p60")) {
                config.width = 640;
                config.height = 360;
                config.fps = 60;
            }
            else if (str.equals("720p30")) {
                config.width = 1280;
                config.height = 720;
                config.fps = 30;
            }
            else if (str.equals("720p60")) {
                config.width = 1280;
                config.height = 720;
                config.fps = 60;
            }
            else if (str.equals("1080p30")) {
                config.width = 1920;
                config.height = 1080;
                config.fps = 30;
            }
            else if (str.equals("1080p60")) {
                config.width = 1920;
                config.height = 1080;
                config.fps = 60;
            }
            else if (str.equals("4K30")) {
                config.width = 3840;
                config.height = 2160;
                config.fps = 30;
            }
            else if (str.equals("4K60")) {
                config.width = 3840;
                config.height = 2160;
                config.fps = 60;
            }
            else {
                // Should never get here
                config.width = 1280;
                config.height = 720;
                config.fps = 60;
            }

            prefs.edit()
                    .remove(LEGACY_RES_FPS_PREF_STRING)
                    .putString(RESOLUTION_PREF_STRING, getResolutionString(config.width, config.height))
                    .putString(FPS_PREF_STRING, ""+config.fps)
                    .apply();
        }
        else {
            // Use the new preference location
            String resStr = prefs.getString(RESOLUTION_PREF_STRING, PreferenceConfiguration.DEFAULT_RESOLUTION);

            // Convert legacy resolution strings to the new style
            if (!resStr.contains("x")) {
                resStr = PreferenceConfiguration.convertFromLegacyResolutionString(resStr);
                prefs.edit().putString(RESOLUTION_PREF_STRING, resStr).apply();
            }

            config.width = PreferenceConfiguration.getWidthFromResolutionString(resStr);
            config.height = PreferenceConfiguration.getHeightFromResolutionString(resStr);
            config.fps = Float.parseFloat(prefs.getString(FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS));
        }

        if (prefs.contains(LEGACY_STRETCH_PREF_STRING)) {
            boolean stretch = prefs.getBoolean(LEGACY_STRETCH_PREF_STRING, false);
            prefs.edit()
                    .remove(LEGACY_STRETCH_PREF_STRING)
                    .putString(VIDEO_SCALE_MODE_PREF_STRING, stretch ? "stretch" : "fit")
                    .apply();
        }

        if (prefs.contains(LEGACY_ENFORCE_REFRESH_RATE_STRING)) {
            boolean enforce = prefs.getBoolean(LEGACY_ENFORCE_REFRESH_RATE_STRING, false);
            prefs.edit()
                    .remove(LEGACY_ENFORCE_REFRESH_RATE_STRING)
                    .putBoolean(ENFORCE_DISPLAY_MODE_PREF_STRING, enforce)
                    .apply();
        }

        if (!prefs.contains(SMALL_ICONS_PREF_STRING)) {
            // We need to write small icon mode's default to disk for the settings page to display
            // the current state of the option properly
            prefs.edit().putBoolean(SMALL_ICONS_PREF_STRING, getDefaultSmallMode(context)).apply();
        }

        if (!prefs.contains(GAMEPAD_MOTION_SENSORS_PREF_STRING) && Build.VERSION.SDK_INT == Build.VERSION_CODES.S) {
            // Android 12 has a nasty bug that causes crashes when the app touches the InputDevice's
            // associated InputDeviceSensorManager (just calling getSensorManager() is enough).
            // As a workaround, we will override the default value for the gamepad motion sensor
            // option to disabled on Android 12 to reduce the impact of this bug.
            // https://cs.android.com/android/_/android/platform/frameworks/base/+/8970010a5e9f3dc5c069f56b4147552accfcbbeb
            prefs.edit().putBoolean(GAMEPAD_MOTION_SENSORS_PREF_STRING, false).apply();
        }

        // This must happen after the preferences migration to ensure the preferences are populated
        config.bitrate = prefs.getInt(BITRATE_PREF_STRING, prefs.getInt(BITRATE_PREF_OLD_STRING, 0) * 1000);
        if (config.bitrate == 0) {
            config.bitrate = getDefaultBitrate(context);
        }

        // 0 (the default): a quarter of the bitrate, worked out in Game once per-game settings apply
        config.meteredBitrate = prefs.getInt(METERED_BITRATE_PREF_STRING, 0);
        config.meteredFitScreen = prefs.getBoolean(METERED_FIT_SCREEN_PREF_STRING, true);

        String audioConfig = prefs.getString(AUDIO_CONFIG_PREF_STRING, DEFAULT_AUDIO_CONFIG);
        config.audioConfigAuto = audioConfig.equals("auto");
        if (audioConfig.equals("71")) {
            config.audioConfiguration = MoonBridge.AUDIO_CONFIGURATION_71_SURROUND;
        }
        else if (audioConfig.equals("51")) {
            config.audioConfiguration = MoonBridge.AUDIO_CONFIGURATION_51_SURROUND;
        }
        else /* "2" or "auto" (resolved by Game when the stream starts) */ {
            config.audioConfiguration = MoonBridge.AUDIO_CONFIGURATION_STEREO;
        }

        config.videoScaleMode = getVideoScaleMode(context);

        config.videoFormat = getVideoFormatValue(context);
        config.framePacing = getFramePacingValue(context);
        // Big cores preference (non-root)
        config.preferBigCores = prefs.getBoolean(PREFER_BIG_CORES_PREF_STRING, false);
        config.vsyncPresentMode = prefs.getString(VSYNC_PRESENT_PREF_STRING, VSYNC_PRESENT_AUTO);
        config.evenMotion = prefs.getBoolean(EVEN_MOTION_PREF_STRING, false);
        config.oneFramePerRefresh = prefs.getBoolean(ONE_FRAME_PER_REFRESH_PREF_STRING, false);

        String warpFactorStr = prefs.getString(FRAME_PACING_PREF_STRING, "");
        if (warpFactorStr.equals("warp")) {
            config.framePacingWarpFactor = 2;
        } else if (warpFactorStr.equals("warp2")) {
            config.framePacingWarpFactor = 4;
        }

        config.analogStickForScrolling = getAnalogStickForScrollingValue(context);

        config.deadzonePercentage = prefs.getInt(DEADZONE_PREF_STRING, DEFAULT_DEADZONE);

        config.oscOpacity = prefs.getInt(OSC_OPACITY_PREF_STRING, DEFAULT_OPACITY);

        config.language = prefs.getString(LANGUAGE_PREF_STRING, DEFAULT_LANGUAGE);

        // Checkbox preferences
        config.disableWarnings = prefs.getBoolean(DISABLE_TOASTS_PREF_STRING, DEFAULT_DISABLE_TOASTS);
        config.enforceDisplayMode = prefs.getBoolean(ENFORCE_DISPLAY_MODE_PREF_STRING, DEFAULT_ENFORCE_DISPLAY_MODE);
        config.useVirtualDisplay = prefs.getBoolean(USE_VIRTUAL_DISPLAY_PREF_STRING, DEFAULT_USE_VIRTUAL_DISPLAY);
        config.enableUltraLowLatency = prefs.getBoolean(ENABLE_ULTRA_LOW_LATENCY_PREF_STRING, DEFAULT_ENABLE_ULTRA_LOW_LATENCY || com.limelight.lunimbo.setup.DeviceClass.isDimensity(context));
        config.mtkCodec2GameMode = prefs.getBoolean(MTK_CODEC2_GAME_MODE_PREF_STRING, false);
        config.enableAsyncDecoder = prefs.getBoolean(CHECKBOX_ENABLE_ASYNC_DECODER, false);
        config.enableSops = prefs.getBoolean(SOPS_PREF_STRING, DEFAULT_SOPS);
        config.playHostAudio = prefs.getBoolean(HOST_AUDIO_PREF_STRING, DEFAULT_HOST_AUDIO);
        config.smallIconMode = prefs.getBoolean(SMALL_ICONS_PREF_STRING, getDefaultSmallMode(context));
        config.multiController = prefs.getBoolean(MULTI_CONTROLLER_PREF_STRING, DEFAULT_MULTI_CONTROLLER);
        config.usbDriver = prefs.getBoolean(USB_DRIVER_PREF_SRING, DEFAULT_USB_DRIVER);

        // Read mouse mode and set touch settings accordingly
        String mouseMode = prefs.getString("mouse_mode_list", "0");
        int mouseModeInt = Integer.parseInt(mouseMode);
        switch (mouseModeInt) {
            case 0: // Multi-touch
                config.enableMultiTouchScreen = true;
                config.touchscreenTrackpad = false;
                break;
            case 1: // Normal mouse
            case 5: // Normal mouse with swapped buttons
                config.enableMultiTouchScreen = false;
                config.touchscreenTrackpad = false;
                break;
            case 2: // Trackpad (natural)
            case 3: // Trackpad (gaming)
                config.enableMultiTouchScreen = false;
                config.touchscreenTrackpad = true;
                break;
            case 4: // Touch mouse disabled
                config.enableMultiTouchScreen = false;
                config.touchscreenTrackpad = false;
                break;
        }
        config.onscreenController = prefs.getBoolean(ONSCREEN_CONTROLLER_PREF_STRING, DEFAULT_ONSCREEN_CONTROLLER);
        config.hideOSCWhenHasGamepad = prefs.getBoolean(CHECKBOX_HIDE_OSC_WHEN_HAS_GAMEPAD, DEFAULT_HIDE_OSC_WHEN_HAS_GAMEPAD);
        config.onlyL3R3 = prefs.getBoolean(ONLY_L3_R3_PREF_STRING, ONLY_L3_R3_DEFAULT);
        config.showGuideButton = prefs.getBoolean(SHOW_GUIDE_BUTTON_PREF_STRING, SHOW_GUIDE_BUTTON_DEFAULT);
        config.enableHdr = prefs.getBoolean(ENABLE_HDR_PREF_STRING, DEFAULT_ENABLE_HDR) && !isShieldAtvFirmwareWithBrokenHdr();
        config.enablePip = prefs.getBoolean(ENABLE_PIP_PREF_STRING, DEFAULT_ENABLE_PIP);
        try {
            config.idleDisconnectMinutes = Integer.parseInt(prefs.getString(IDLE_DISCONNECT_PREF_STRING, DEFAULT_IDLE_DISCONNECT));
        } catch (NumberFormatException e) {
            config.idleDisconnectMinutes = Integer.parseInt(DEFAULT_IDLE_DISCONNECT);
        }
        config.idleDisconnectQuitApp = prefs.getBoolean(IDLE_DISCONNECT_QUIT_APP_PREF_STRING, DEFAULT_IDLE_DISCONNECT_QUIT_APP);
        config.enablePerfOverlay = prefs.getBoolean(ENABLE_PERF_OVERLAY_STRING, DEFAULT_ENABLE_PERF_OVERLAY);
        config.enablePerfLogging = prefs.getBoolean(ENABLE_PERF_LOGGING, DEFAULT_ENABLE_PERF_LOGGING);
        config.enablePerfOverlayLite = prefs.getBoolean("checkbox_enable_perf_overlay_lite", true);
        config.enablePerfOverlayBottom = prefs.getBoolean("checkbox_enable_perf_overlay_bottom",DEFAULT_PERF_OVERLAY_BOTTOM);
        config.bindAllUsb = prefs.getBoolean(BIND_ALL_USB_STRING, DEFAULT_BIND_ALL_USB);
        config.mouseEmulation = prefs.getBoolean(MOUSE_EMULATION_STRING, DEFAULT_MOUSE_EMULATION);
        config.mouseNavButtons = prefs.getBoolean(MOUSE_NAV_BUTTONS_STRING, DEFAULT_MOUSE_NAV_BUTTONS);
        config.rememberMouseMode = prefs.getBoolean(REMEMBER_MOUSE_MODE_PREF_STRING, DEFAULT_REMEMBER_MOUSE_MODE);
        config.unlockFps = prefs.getBoolean(UNLOCK_FPS_STRING, DEFAULT_UNLOCK_FPS);
        config.vibrateOsc = prefs.getBoolean(VIBRATE_OSC_PREF_STRING, DEFAULT_VIBRATE_OSC);
        config.vibrateFallbackToDevice = prefs.getBoolean(VIBRATE_FALLBACK_PREF_STRING, DEFAULT_VIBRATE_FALLBACK);
        config.vibrateFallbackToDeviceStrength = prefs.getInt(VIBRATE_FALLBACK_STRENGTH_PREF_STRING, DEFAULT_VIBRATE_FALLBACK_STRENGTH);
        config.flipFaceButtons = prefs.getBoolean(FLIP_FACE_BUTTONS_PREF_STRING, DEFAULT_FLIP_FACE_BUTTONS);
//        config.touchscreenTrackpad = prefs.getBoolean(TOUCHSCREEN_TRACKPAD_PREF_STRING, DEFAULT_TOUCHSCREEN_TRACKPAD);
        config.enableLatencyToast = prefs.getBoolean(LATENCY_TOAST_PREF_STRING, DEFAULT_LATENCY_TOAST);
        config.enableBackMenu = prefs.getBoolean(CHECKBOX_ENABLE_QUIT_DIALOG,true);
        config.gamepadShortcuts = prefs.getBoolean(CHECKBOX_GAMEPAD_SHORTCUTS, true);
        config.enableFloatingButton = prefs.getBoolean(CHECKBOX_ENABLE_FLOATING_BUTTON,DEFAULT_ENABLE_FLOATING_BUTTON);
        config.showOverlayZoomToggleButton = prefs.getBoolean(CHECKBOX_SHOW_OVERLAY_ZOOM_TOGGLE_BUTTON, DEFAULT_SHOW_OVERLAY_TOGGLE_BUTTON);
        config.autoOrientation = prefs.getBoolean(CHECKBOX_AUTO_ORIENTATION,false);
        config.autoInvertVideoResolution = prefs.getBoolean(AUTO_INVERT_VIDEO_RESOLUTION_PREF_STRING, DEFAULT_AUTO_INVERT_VIDEO_RESOLUTION);
        config.resolutionScaleFactor = prefs.getInt(RESOLUTION_SCALE_FACTOR_PREF_STRING, DEFAULT_RESOLUTION_SCALE_FACTOR);

        config.resumeWithoutConfirm = prefs.getBoolean(RESUME_WITHOUT_CONFIRM_PREF_STRING, DEFAULT_RESUME_WITHOUT_CONFIRM);

        config.enableKeyboard = prefs.getBoolean(CHECKBOX_ENABLE_KEYBOARD,false);

        config.enableKeyboardVibrate = prefs.getBoolean(CHECKBOX_ENABLE_KEYBOARD_VIBRATE,false);
        //兼容joycon手柄
        config.enableJoyConFix = prefs.getBoolean("checkbox_enable_joyconfix",false);
        //全键盘透明度
        config.oscKeyboardOpacity = prefs.getInt("seekbar_keyboard_axi_opacity",DEFAULT_OPACITY);

        config.enableOnScreenStyleOfficial = prefs.getBoolean("checkbox_onscreen_style_official",false);

        config.enableNewAnalogStickOpacity = prefs.getInt("seekbar_osc_free_analog_stick_opacity",20);

        config.onscreenKeyboardHeight = prefs.getInt("seekbar_onscreen_keyboard_height",200);
        config.onscreenKeyboardAutoFitDisabled = prefs.getBoolean("onscreen_keyboard_autofit",false);
        config.onscreenKeyboardWidth = prefs.getInt("seekbar_onscreen_keyboard_width",1000);
        config.onscreenKeyboardAlignMode = prefs.getString(LIST_ONSCREEN_KEYBOARD_ALIGN_MODE, DEFAULT_ONSCREEN_KEYBOARD_ALIGN_MODE);

        config.enableNewAnalogStick=prefs.getBoolean(CHECKBOX_CHECKBOX_ENABLE_ANALOG_STICK_NEW,false);

        config.enableFullExDisplay=prefs.getBoolean("checkbox_enable_fullexdisplay",false);

        config.alignDisplayTopCenter =prefs.getBoolean("checkbox_enable_view_top_center",false);

        config.touchSensitivityX =prefs.getInt(SEEKBAR_TOUCH_SENSITIVITY,100);

        config.touchSensitivityY=prefs.getInt("seekbar_touch_sensitivity_opacity_y",100);

        config.touchSensitivityRotationAuto=prefs.getBoolean("checkbox_enable_touch_sensitivity_rotation_auto",true);

        config.touchSensitivityGlobal=prefs.getBoolean("checkbox_enable_global_touch_sensitivity",false);

        config.enableTouchSensitivity=prefs.getBoolean("checkbox_enable_touch_sensitivity",false);

        config.enableMouseLocalCursor=prefs.getBoolean("checkbox_mouse_local_cursor",false);

        config.enableMultiTouchGestures = prefs.getBoolean("checkbox_multi_touch_gestures", false);


        config.enablePerfOverlayLiteDialog=prefs.getBoolean("checkbox_enable_perf_overlay_lite_dialog",false);

        config.disableDefaultExtraKeys =prefs.getBoolean("checkbox_enable_clear_default_special_button", false);

        config.enableDeviceRumble=prefs.getBoolean("checkbox_enable_device_rumble", false);

        config.enableCommitText = prefs.getBoolean(CHECKBOX_ENABLE_COMMIT_TEXT, DEFAULT_ENABLE_COMMIT_TEXT);

        config.enableKeyboardSquare=prefs.getBoolean("checkbox_enable_keyboard_square",false);

        config.touchPadSensitivity=prefs.getInt("seekbar_touchpad_sensitivity_opacity",100);

        config.touchPadYSensitity=prefs.getInt("seekbar_touchpad_sensitivity_y_opacity",100);

        config.trackpadSensitivityX = prefs.getInt(SEEKBAR_TRACKPAD_SENSITIVITY_X, DEFAULT_TRACKPAD_SENSITIVITY_X);
        config.trackpadSensitivityY = prefs.getInt(SEEKBAR_TRACKPAD_SENSITIVITY_Y, DEFAULT_TRACKPAD_SENSITIVITY_Y);
        config.trackpadDragDropVibration = prefs.getBoolean(CHECKBOX_TRACKPAD_DRAG_DROP_VIBRATION, DEFAULT_TRACKPAD_DRAG_DROP_VIBRATION);
        config.trackpadDragDropThreshold = prefs.getInt(SEEKBAR_TRACKPAD_DRAG_DROP_THRESHOLD, DEFAULT_TRACKPAD_DRAG_DROP_THRESHOLD);
        config.trackpadSwapAxis = prefs.getBoolean(CHECKBOX_TRACKPAD_SWAP_AXIS, DEFAULT_TRACKPAD_SWAP_AXIS);

        config.absoluteMouseMode = prefs.getBoolean(ABSOLUTE_MOUSE_MODE_PREF_STRING, DEFAULT_ABSOLUTE_MOUSE_MODE);
        config.enableBatteryReport = prefs.getBoolean(CHECKBOX_ENABLE_BATTERY_REPORT, DEFAULT_GAMEPAD_ENABLE_BATTERY_REPORT);
        config.forceQwerty = prefs.getBoolean(CHECKBOX_FORCE_QWERTY, DEFAULT_FORCE_QWERTY);
        config.backAsMeta = prefs.getBoolean(CHECKBOX_BACK_AS_META, DEFAULT_SEND_META_ON_PHYSICAL_BACK);
        config.ignoreSynthEvents = prefs.getBoolean(CHECKBOX_IGNORE_SYNTH_EVENTS, DEFAULT_IGNORE_SYNTH_EVENTS);
        config.backAsGuide = prefs.getBoolean(CHECKBOX_BACK_AS_GUIDE, DEFAULT_BACK_AS_GUIDE);
        config.smartClipboardSync = prefs.getBoolean(CHECKBOX_SMART_CLIPBOARD_SYNC, DEFAULT_SMART_CLIPBOARD_SYNC);
        config.smartClipboardSyncToast = prefs.getBoolean(CHECKBOX_SMART_CLIPBOARD_SYNC_TOAST, DEFAULT_SMART_CLIPBOARD_SYNC_TOAST);
        config.hideClipboardContent = prefs.getBoolean(CHECKBOX_HIDE_CLIPBOARD_CONTENT, DEFAULT_HIDE_CLIPBOARD_CONTENT);
        config.stickyModifierKey = prefs.getBoolean(CHECKBOX_ENABLE_STICKY_MODIFIER_KEY_VIRTUAL_KEYBOARD, DEFAULT_ENABLE_STICKY_MODIFIER_KEY_VIRTUAL_KEYBOARD);
        config.enableAudioFx = prefs.getBoolean(ENABLE_AUDIO_FX_PREF_STRING, DEFAULT_ENABLE_AUDIO_FX);
        config.reduceRefreshRate = prefs.getBoolean(REDUCE_REFRESH_RATE_PREF_STRING, DEFAULT_REDUCE_REFRESH_RATE);
        config.fullRange = prefs.getBoolean(FULL_RANGE_PREF_STRING, DEFAULT_FULL_RANGE);
        config.gamepadTouchpadAsMouse = prefs.getBoolean(GAMEPAD_TOUCHPAD_AS_MOUSE_PREF_STRING, DEFAULT_GAMEPAD_TOUCHPAD_AS_MOUSE);
        config.gamepadMotionSensors = prefs.getBoolean(GAMEPAD_MOTION_SENSORS_PREF_STRING, DEFAULT_GAMEPAD_MOTION_SENSORS);
        config.gamepadMotionSensorsFallbackToDevice = prefs.getBoolean(GAMEPAD_MOTION_FALLBACK_PREF_STRING, DEFAULT_GAMEPAD_MOTION_FALLBACK);
        config.forceMotionSensorsFallbackToDevice = prefs.getBoolean(FORCE_MOTION_SENSORS_FALLBACK_PREF_STRING, DEFAULT_FORCE_MOTION_SENSORS_FALLBACK);
        config.enableRumble = prefs.getBoolean(ENABLE_RUMBLE_PREF_STRING, DEFAULT_ENABLE_RUMBLE);
        config.rumbleStrength = prefs.getInt("seekbar_rumble_strength", 100);
        config.perfOverlaySize = perfOverlaySize(prefs.getString("list_perf_overlay_size", "100"));
        config.preventPacketLoss = prefs.getBoolean(PREVENT_PACKET_LOSS_PREF_STRING, DEFAULT_PREVENT_PACKET_LOSS);

        // Read custom values
        config.customResolution = prefs.getString(CUSTOM_RESOLUTION_PREF_STRING, null);
        config.customRefreshRate = prefs.getString(CUSTOM_REFRESH_RATE_PREF_STRING, null);
//        config.customBitrate = prefs.getString(CUSTOM_BITRATE_PREF_STRING, null);

        config.rememberZoomPan = prefs.getBoolean(CHECKBOX_REMEMBER_ZOOM_PAN, DEFAULT_REMEMBER_ZOOM_PAN);
        config.zoomScale = prefs.getFloat(NUMBER_ZOOM_SCALE, DEFAULT_ZOOM_SCALE);
        config.panOffsetX = prefs.getFloat(NUMBER_PAN_OFFSET_X, DEFAULT_PAN_OFFSET);
        config.panOffsetY = prefs.getFloat(NUMBER_PAN_OFFSET_Y, DEFAULT_PAN_OFFSET);

        return config;
    }
}
