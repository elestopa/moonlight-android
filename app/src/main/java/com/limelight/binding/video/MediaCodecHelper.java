package com.limelight.binding.video;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaCodecInfo.CodecCapabilities;
import android.media.MediaCodecInfo.CodecProfileLevel;
import android.media.MediaFormat;
import android.os.Build;

import androidx.annotation.VisibleForTesting;

import com.limelight.LimeLog;
import com.limelight.preferences.PreferenceConfiguration;

public class MediaCodecHelper {

    private static final List<String> preferredDecoders;

    private static final List<String> blacklistedDecoderPrefixes;
    private static final List<String> spsFixupBitstreamFixupDecoderPrefixes;
    private static final List<String> blacklistedAdaptivePlaybackPrefixes;
    private static final List<String> baselineProfileHackPrefixes;
    private static final List<String> directSubmitPrefixes;
    private static final List<String> constrainedHighProfilePrefixes;
    private static final List<String> whitelistedHevcDecoders;
    private static final List<String> refFrameInvalidationAvcPrefixes;
    private static final List<String> refFrameInvalidationHevcPrefixes;
    private static final List<String> useFourSlicesPrefixes;
    private static final List<String> qualcommDecoderPrefixes;
    private static final List<String> tegraDecoderPrefixes;

    private static final List<String> mtkDecoderPrefixes; //ALONSOJR1980
    private static final List<String> kirinDecoderPrefixes;
    private static final List<String> exynosDecoderPrefixes;
    private static final List<String> amlogicDecoderPrefixes;
    private static final List<String> realtekDecoderPrefixes;
    private static final List<String> knownVendorLowLatencyOptions;

    public static final boolean SHOULD_BYPASS_SOFTWARE_BLOCK =
            Build.HARDWARE.equals("ranchu") || Build.HARDWARE.equals("cheets") || Build.BRAND.equals("Android-x86");

    private static boolean isLowEndSnapdragon = false;
    private static boolean isAdreno620 = false;
    private static boolean isFireDevice = false;
    private static boolean initialized = false;

    static {
        directSubmitPrefixes = new LinkedList<>();

        // These decoders have low enough input buffer latency that they
        // can be directly invoked from the receive thread
        directSubmitPrefixes.add("omx.qcom");
        directSubmitPrefixes.add("omx.sec");
        directSubmitPrefixes.add("omx.exynos");
        directSubmitPrefixes.add("omx.intel");
        directSubmitPrefixes.add("omx.brcm");
        directSubmitPrefixes.add("omx.TI");
        directSubmitPrefixes.add("omx.arc");
        directSubmitPrefixes.add("omx.nvidia");

        // All Codec2 decoders
        directSubmitPrefixes.add("c2.");
    }

    static {
        refFrameInvalidationAvcPrefixes = new LinkedList<>();

        refFrameInvalidationHevcPrefixes = new LinkedList<>();
        refFrameInvalidationHevcPrefixes.add("omx.exynos");
        refFrameInvalidationHevcPrefixes.add("c2.exynos");

        // Qualcomm and NVIDIA may be added at runtime
    }

    static {
        preferredDecoders = new LinkedList<>();
    }

    static {
        blacklistedDecoderPrefixes = new LinkedList<>();

        // Blacklist software decoders that don't support H264 high profile except on systems
        // that are expected to only have software decoders (like emulators).
        if (!SHOULD_BYPASS_SOFTWARE_BLOCK) {
            blacklistedDecoderPrefixes.add("omx.google");
            blacklistedDecoderPrefixes.add("AVCDecoder");

            // We want to avoid ffmpeg decoders since they're usually software decoders,
            // but we'll defer to the Android 10 isSoftwareOnly() API on newer devices
            // to determine if we should use these or not.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                blacklistedDecoderPrefixes.add("OMX.ffmpeg");
            }
        }

        // Force these decoders disabled because:
        // 1) They are software decoders, so the performance is terrible
        // 2) They crash with our HEVC stream anyway (at least prior to CSD batching)
        blacklistedDecoderPrefixes.add("OMX.qcom.video.decoder.hevcswvdec");
        blacklistedDecoderPrefixes.add("OMX.SEC.hevc.sw.dec");
    }

    static {
        // If a decoder qualifies for reference frame invalidation,
        // these entries will be ignored for those decoders.
        spsFixupBitstreamFixupDecoderPrefixes = new LinkedList<>();
        spsFixupBitstreamFixupDecoderPrefixes.add("omx.nvidia");
        spsFixupBitstreamFixupDecoderPrefixes.add("omx.qcom");
        spsFixupBitstreamFixupDecoderPrefixes.add("omx.brcm");

        baselineProfileHackPrefixes = new LinkedList<>();
        baselineProfileHackPrefixes.add("omx.intel");

        blacklistedAdaptivePlaybackPrefixes = new LinkedList<>();
        // The Intel decoder on Lollipop on Nexus Player would increase latency badly
        // if adaptive playback was enabled so let's avoid it to be safe.
        blacklistedAdaptivePlaybackPrefixes.add("omx.intel");
        // The MediaTek decoder crashes at 1080p when adaptive playback is enabled
        // on some Android TV devices with HEVC only.
        blacklistedAdaptivePlaybackPrefixes.add("omx.mtk");

        constrainedHighProfilePrefixes = new LinkedList<>();
        constrainedHighProfilePrefixes.add("omx.intel");
    }

    static {
        whitelistedHevcDecoders = new LinkedList<>();

        // Allow software HEVC decoding in the official AOSP emulator
        if (Build.HARDWARE.equals("ranchu")) {
            whitelistedHevcDecoders.add("omx.google");
        }

        // Exynos seems to be the only HEVC decoder that works reliably
        whitelistedHevcDecoders.add("omx.exynos");

        // On Darcy (Shield 2017), HEVC runs fine with no fixups required. For some reason,
        // other X1 implementations require bitstream fixups. However, since numReferenceFrames
        // has been supported in GFE since late 2017, we'll go ahead and enable HEVC for all
        // device models.
        //
        // NVIDIA does partial HEVC acceleration on the Shield Tablet. I don't know
        // whether the performance is good enough to use for streaming, but they're
        // using the same omx.nvidia.h265.decode name as the Shield TV which has a
        // fully accelerated HEVC pipeline. AFAIK, the only K1 devices with this
        // partially accelerated HEVC decoder are the Shield Tablet and Xiaomi MiPad,
        // so I'll check for those here.
        //
        // In case there are some that I missed, I will also exclude pre-Oreo OSes since
        // only Shield ATV got an Oreo update and any newer Tegra devices will not ship
        // with an old OS like Nougat.
        if (!Build.DEVICE.equalsIgnoreCase("shieldtablet") &&
                !Build.DEVICE.equalsIgnoreCase("mocha") &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            whitelistedHevcDecoders.add("omx.nvidia");
        }

        // Plot twist: On newer Sony devices (BRAVIA_ATV2, BRAVIA_ATV3_4K, BRAVIA_UR1_4K) the H.264 decoder crashes
        // on several configurations (> 60 FPS and 1440p) that work with HEVC, so we'll whitelist those devices for HEVC.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.DEVICE.startsWith("BRAVIA_")) {
            whitelistedHevcDecoders.add("omx.mtk");
        }

        // Amlogic requires 1 reference frame for HEVC to avoid hanging. Since it's been years
        // since GFE added support for maxNumReferenceFrames, we'll just enable all Amlogic SoCs
        // running Android 9 or later.
        //
        // NB: We don't do this on Sabrina (GCWGTV) because H.264 is lower latency when we use
        // vendor.low-latency.enable. We will still use HEVC if decoderCanMeetPerformancePointWithHevcAndNotAvc()
        // determines it's the only way to meet the performance requirements.
        //
        // With the Android 12 update, Sabrina now uses HEVC (with RFI) based upon FEATURE_LowLatency
        // support, which provides equivalent latency to H.264 now.
        //
        // FIXME: Should we do this for all Amlogic S905X SoCs?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !Build.DEVICE.equalsIgnoreCase("sabrina")) {
            whitelistedHevcDecoders.add("omx.amlogic");
        }

        // Realtek SoCs are used inside many Android TV devices and can only do 4K60 with HEVC.
        // We'll enable those HEVC decoders by default and see if anything breaks.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            whitelistedHevcDecoders.add("omx.realtek");
        }

        // These theoretically have good HEVC decoding capabilities (potentially better than
        // their AVC decoders), but haven't been tested enough
        //whitelistedHevcDecoders.add("omx.rk");

        // Let's see if HEVC decoders are finally stable with C2
        whitelistedHevcDecoders.add("c2.");

        // Based on GPU attributes queried at runtime, the omx.qcom/c2.qti prefix will be added
        // during initialization to avoid SoCs with broken HEVC decoders.
    }

    static {
        useFourSlicesPrefixes = new LinkedList<>();

        // Software decoders will use 4 slices per frame to allow for slice multithreading
        useFourSlicesPrefixes.add("omx.google");
        useFourSlicesPrefixes.add("AVCDecoder");
        useFourSlicesPrefixes.add("omx.ffmpeg");
        useFourSlicesPrefixes.add("c2.android");

        // Old Qualcomm decoders are detected at runtime
    }

    static {
        knownVendorLowLatencyOptions = new LinkedList<>();

        knownVendorLowLatencyOptions.add("vendor.qti-ext-dec-low-latency.enable");
        knownVendorLowLatencyOptions.add("vendor.hisi-ext-low-latency-video-dec.video-scene-for-low-latency-req");
        knownVendorLowLatencyOptions.add("vendor.rtc-ext-dec-low-latency.enable");
        knownVendorLowLatencyOptions.add("vendor.low-latency.enable");
        //derflacco
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.low-latency.strict.enable");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.early.output.enable");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.no.reorder.enable");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.disable.reorder");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.output.delay.frames");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.dpb.output.delay.frames");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.buffer.fetch.timeout.ms");
        knownVendorLowLatencyOptions.add("vendor.mtk.vdec.no.clock.adjust");
    }

    static {
        qualcommDecoderPrefixes = new LinkedList<>();

        qualcommDecoderPrefixes.add("omx.qcom");
        qualcommDecoderPrefixes.add("c2.qti");
        qualcommDecoderPrefixes.add("c2.qcom");
    }

    static {
        tegraDecoderPrefixes = new LinkedList<>();

        tegraDecoderPrefixes.add("omx.nvidia");
        tegraDecoderPrefixes.add("c2.nvidia");
    }

    //ALONSOJR1980
    static {
        mtkDecoderPrefixes = new LinkedList<>();

        mtkDecoderPrefixes.add("omx.mtk");
        mtkDecoderPrefixes.add("c2.mtk");
    }

    static {
        kirinDecoderPrefixes = new LinkedList<>();

        kirinDecoderPrefixes.add("omx.hisi");
        kirinDecoderPrefixes.add("c2.hisi"); // Unconfirmed
    }

    static {
        exynosDecoderPrefixes = new LinkedList<>();

        exynosDecoderPrefixes.add("omx.exynos");
        exynosDecoderPrefixes.add("c2.exynos");
    }

    static {
        realtekDecoderPrefixes = new LinkedList<>();
        realtekDecoderPrefixes.add("omx.realtek");
        realtekDecoderPrefixes.add("c2.realtek");

        amlogicDecoderPrefixes = new LinkedList<>();

        amlogicDecoderPrefixes.add("omx.amlogic");
        amlogicDecoderPrefixes.add("c2.amlogic"); // Unconfirmed
    }

    //derflacco
    public static boolean isNvidiaDecoder(String decoderName) {
        return isDecoderInList(tegraDecoderPrefixes, decoderName);
    }

    public static boolean isQualcommDecoder(String decoderName) {
        return isDecoderInList(qualcommDecoderPrefixes, decoderName);
    }

    public static boolean isRealtekDecoder(String decoderName) {
        return decoderName != null && isDecoderInList(realtekDecoderPrefixes, decoderName);
    }

    // Decoders that hung at startup when we asked for low latency. We remember them so the
    // next connection starts without it. The list lives in the app's preferences.
    private static final String LOW_LATENCY_PREFS = "decoder_low_latency";
    private static final String LOW_LATENCY_BLOCKED_KEY = "blocked";
    private static final java.util.Set<String> lowLatencyBlocked =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static android.content.SharedPreferences lowLatencyPrefs;

    private static void loadLowLatencyBlocklist(Context context) {
        try {
            lowLatencyPrefs = context.getApplicationContext()
                    .getSharedPreferences(LOW_LATENCY_PREFS, Context.MODE_PRIVATE);
            java.util.Set<String> saved = lowLatencyPrefs.getStringSet(LOW_LATENCY_BLOCKED_KEY, null);
            if (saved != null) {
                // Only Realtek decoders are blocked (see fallBackFromLowLatencyIfHung()). Test
                // builds could block any decoder, so older entries for others are ignored here.
                for (String name : saved) {
                    if (name != null && (name.startsWith("omx.realtek") || name.startsWith("c2.realtek"))) {
                        lowLatencyBlocked.add(name);
                    }
                }
                LimeLog.info("Low latency disabled for decoders that hung before: " + lowLatencyBlocked);
            }
        } catch (Throwable t) {
            LimeLog.warning("Unable to read low latency blocklist: " + t);
        }
    }

    // Realtek's Codec2 decoders (TCL G10 / RTD2875P, Android 14) switch to an internal tunnel
    // mode when asked for low latency and stop returning frames right after every start, so they
    // never get it. The older OMX Realtek decoder (TCL G07 / RTD2851A, Android 11) handles it well:
    // the video goes to the hardware video plane instead of being composited, with fewer late
    // frames. Any other decoder gets it unless it hung with it before (see blockLowLatency()).
    public static boolean isLowLatencyAllowed(String decoderName) {
        if (decoderName == null) {
            return true;
        }
        final String name = decoderName.toLowerCase();
        if (name.startsWith("c2.realtek")) {
            return false;
        }
        return !lowLatencyBlocked.contains(name);
    }

    // Called when a decoder configured with low latency produced no frame at all after starting.
    // Returns true if the decoder wasn't blocked yet.
    public static boolean blockLowLatency(String decoderName) {
        if (decoderName == null) {
            return false;
        }
        if (!lowLatencyBlocked.add(decoderName.toLowerCase())) {
            return false;
        }
        LimeLog.warning("Disabling low latency for " + decoderName + " from now on: no frames after start");
        try {
            if (lowLatencyPrefs != null) {
                lowLatencyPrefs.edit()
                        .putStringSet(LOW_LATENCY_BLOCKED_KEY, new java.util.HashSet<>(lowLatencyBlocked))
                        .apply();
            }
        } catch (Throwable t) {
            LimeLog.warning("Unable to save low latency blocklist: " + t);
        }
        return true;
    }


    private static boolean isPowerVR(String glRenderer) {
        return glRenderer.toLowerCase().contains("powervr");
    }

    /**
     * MediaTek chips with a PowerVR GE8xxx GPU (GE8100, GE8300, GE8320: Helio P22/P35/G25/G35 and
     * similar tablets and TV boxes). Moonlight found that HEVC reference frame invalidation hangs
     * their decoder, so packet loss is recovered with a full IDR frame there. Amazon devices are
     * added to the RFI list separately, because they were tested and work.
     */
    static boolean mediaTekHevcRfiHangs(String glRenderer) {
        return glRenderer != null && glRenderer.toLowerCase(Locale.US).matches(".*powervr.*\\bge8\\d{3}\\b.*");
    }

    /**
     * Amlogic's Codec2 HEVC decoder on Android 14 TV boxes (Xiaomi TV Stick and TV Box S 3rd Gen,
     * onn 4K, Homatics 4K Pro V2, Strong Leap S3+ V2...) accepts the low latency options, but then
     * the screen only updates a few times per second while the stats still say 60 fps. As
     * configure() succeeds, retrying with fewer options never notices it. H.264 and AV1 are fine.
     *
     * Limited to Android 14+ because every report is from there, and never on Fire TV, where
     * Amlogic decoders need low latency to work with HEVC.
     *
     * https://github.com/moonlight-stream/moonlight-android/issues/1584
     * https://github.com/moonlight-stream/moonlight-android/issues/1610
     * https://github.com/ClassicOldSong/moonlight-android/pull/603
     */
    static boolean amlogicHevcLowLatencyStalls(String decoderName, String mimeType, boolean fireDevice, int sdk) {
        return decoderName != null && !fireDevice && sdk >= 34 &&
                "video/hevc".equalsIgnoreCase(mimeType) &&
                decoderName.toLowerCase(Locale.US).startsWith("c2.amlogic");
    }

    private static boolean amlogicHevcLowLatencyStalls(String decoderName, String mimeType) {
        return amlogicHevcLowLatencyStalls(decoderName, mimeType, isFireDevice, Build.VERSION.SDK_INT) ||
                decoderName != null && hungWithLowLatency.contains(decoderName.toLowerCase(Locale.US));
    }

    // Amlogic decoders that kept hanging in a stream with the low latency options. Not saved: the
    // options are only a suspect, so each time the app starts they get another chance.
    private static final java.util.Set<String> hungWithLowLatency =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /**
     * Whether an Amlogic decoder that keeps hanging can still be tried without the low latency
     * options. Seen on a Technicolor box with Android 9 (OMX.amlogic.hevc.decoder.awesome): 4 fps
     * shown of 55. Moonlight already knew an Amlogic TV, the MITV4-ANSM0, that gives no HEVC frames
     * with vdec-lowlatency. Never on Fire TV, where that same option is what keeps HEVC from hanging.
     */
    static boolean canDropLowLatency(String decoderName, String mimeType, boolean fireDevice) {
        return decoderName != null && !fireDevice && isDecoderInList(amlogicDecoderPrefixes, decoderName) &&
                !amlogicHevcLowLatencyStalls(decoderName, mimeType);
    }

    static boolean canDropLowLatency(String decoderName, String mimeType) {
        return canDropLowLatency(decoderName, mimeType, isFireDevice);
    }

    /** From now on, and until the app is closed, this decoder is configured without them. */
    static void dropLowLatency(String decoderName) {
        hungWithLowLatency.add(decoderName.toLowerCase(Locale.US));
    }

    @VisibleForTesting
    static void forgetDroppedLowLatency() {
        hungWithLowLatency.clear();
    }

    /**
     * On MediaTek Fire TVs, the queue depth keys give wrong colors with AV1 (seen by the Nightjar
     * fork), so the queue and timeout keys are left out there.
     */
    static boolean mtkQueueKeysAllowed(String mimeType, boolean fireDevice) {
        return !(fireDevice && "video/av01".equalsIgnoreCase(mimeType));
    }

    private static String getAdrenoVersionString(String glRenderer) {
        glRenderer = glRenderer.toLowerCase().trim();

        if (!glRenderer.contains("adreno")) {
            return null;
        }

        Pattern modelNumberPattern = Pattern.compile("(.*)([0-9]{3})(.*)");

        Matcher matcher = modelNumberPattern.matcher(glRenderer);
        if (!matcher.matches()) {
            return null;
        }

        String modelNumber = matcher.group(2);
        LimeLog.info("Found Adreno GPU: "+modelNumber);
        return modelNumber;
    }

    private static boolean isLowEndSnapdragonRenderer(String glRenderer) {
        String modelNumber = getAdrenoVersionString(glRenderer);
        if (modelNumber == null) {
            // Not an Adreno GPU
            return false;
        }

        // The current logic is to identify low-end SoCs based on a zero in the x0x place.
        return modelNumber.charAt(1) == '0';
    }

    private static int getAdrenoRendererModelNumber(String glRenderer) {
        String modelNumber = getAdrenoVersionString(glRenderer);
        if (modelNumber == null) {
            // Not an Adreno GPU
            return -1;
        }

        return Integer.parseInt(modelNumber);
    }

    // This is a workaround for some broken devices that report
    // only GLES 3.0 even though the GPU is an Adreno 4xx series part.
    // An example of such a device is the Huawei Honor 5x with the
    // Snapdragon 616 SoC (Adreno 405).
    private static boolean isGLES31SnapdragonRenderer(String glRenderer) {
        // Snapdragon 4xx and higher support GLES 3.1
        return getAdrenoRendererModelNumber(glRenderer) >= 400;
    }

    public static void initialize(Context context, String glRenderer) {
        if (initialized) {
            return;
        }

        loadLowLatencyBlocklist(context);

        // Older Sony ATVs (SVP-DTV15) have broken MediaTek codecs (decoder hangs after rendering the first frame).
        // I know the Fire TV 2 and 3 works, so I'll whitelist Amazon devices which seem to actually be tested.
        // We still have to check Build.MANUFACTURER to catch Amazon Fire tablets.
        if (context.getPackageManager().hasSystemFeature("amazon.hardware.fire_tv") ||
                Build.MANUFACTURER.equalsIgnoreCase("Amazon")) {
            isFireDevice = true;

            // HEVC and RFI have been confirmed working on Fire TV 2, Fire TV Stick 2, Fire TV 4K Max,
            // Fire HD 8 2020, and Fire HD 8 2022 models.
            //
            // This is probably a good enough sample to conclude that all MediaTek Fire OS devices
            // are likely to be okay.
            whitelistedHevcDecoders.add("omx.mtk");
            refFrameInvalidationHevcPrefixes.add("omx.mtk");
            refFrameInvalidationHevcPrefixes.add("c2.mtk");

            // This requires setting vdec-lowlatency on the Fire TV 3, otherwise the decoder
            // never produces any output frames. See comment above for details on why we only
            // do this for Fire TV devices.
            whitelistedHevcDecoders.add("omx.amlogic");

            // Fire TV 3 seems to produce random artifacts on HEVC streams after packet loss.
            // Enabling RFI turns these artifacts into full decoder output hangs, so let's not enable
            // that for Fire OS 6 Amlogic devices. We will leave HEVC enabled because that's the only
            // way these devices can hit 4K. Hopefully this is just a problem with the BSP used in
            // the Fire OS 6 Amlogic devices, so we will leave this enabled for Fire OS 7+.
            //
            // Apart from a few TV models, the main Amlogic-based Fire TV devices are the Fire TV
            // Cubes and Fire TV 3. This check will exclude the Fire TV 3 and Fire TV Cube 1, but
            // allow the newer Fire TV Cubes to use HEVC RFI.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                refFrameInvalidationHevcPrefixes.add("omx.amlogic");
                refFrameInvalidationHevcPrefixes.add("c2.amlogic");
            }
        }

        ActivityManager activityManager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        ConfigurationInfo configInfo = activityManager.getDeviceConfigurationInfo();
        if (configInfo.reqGlEsVersion != ConfigurationInfo.GL_ES_VERSION_UNDEFINED) {
            LimeLog.info("OpenGL ES version: "+configInfo.reqGlEsVersion);

            isLowEndSnapdragon = isLowEndSnapdragonRenderer(glRenderer);
            isAdreno620 = getAdrenoRendererModelNumber(glRenderer) == 620;

            // Tegra K1 and later can do reference frame invalidation properly
            if (configInfo.reqGlEsVersion >= 0x30000) {
                LimeLog.info("Added omx.nvidia/c2.nvidia to reference frame invalidation support list");
                refFrameInvalidationAvcPrefixes.add("omx.nvidia");

                // Exclude HEVC RFI on Pixel C and Tegra devices prior to Android 11. Misbehaving RFI
                // on these devices can cause hundreds of milliseconds of latency, so it's not worth
                // using it unless we're absolutely sure that it will not cause increased latency.
                if (!Build.DEVICE.equalsIgnoreCase("dragon") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    refFrameInvalidationHevcPrefixes.add("omx.nvidia");
                }

                refFrameInvalidationAvcPrefixes.add("c2.nvidia"); // Unconfirmed
                refFrameInvalidationHevcPrefixes.add("c2.nvidia"); // Unconfirmed

                LimeLog.info("Added omx.qcom/c2.qti to reference frame invalidation support list");
                refFrameInvalidationAvcPrefixes.add("omx.qcom");
                refFrameInvalidationHevcPrefixes.add("omx.qcom");
                refFrameInvalidationAvcPrefixes.add("c2.qti");
                refFrameInvalidationHevcPrefixes.add("c2.qti");

                refFrameInvalidationAvcPrefixes.add("c2.mtk"); //derflacco
                refFrameInvalidationAvcPrefixes.add("omx.mtk"); //derflacco
                if (!mediaTekHevcRfiHangs(glRenderer)) {
                    refFrameInvalidationHevcPrefixes.add("c2.mtk"); //derflacco
                    refFrameInvalidationHevcPrefixes.add("omx.mtk"); //derflacco
                }
                else {
                    LimeLog.info("Not using HEVC reference frame invalidation on MediaTek with " + glRenderer);
                }
                refFrameInvalidationHevcPrefixes.add("c2.qcom"); //derflacco
            }

            // Qualcomm's early HEVC decoders break hard on our HEVC stream. The best check to
            // tell the good from the bad decoders are the generation of Adreno GPU included:
            // 3xx - bad
            // 4xx - good
            //
            // The "good" GPUs support GLES 3.1, but we can't just check that directly
            // (see comment on isGLES31SnapdragonRenderer).
            //
            if (isGLES31SnapdragonRenderer(glRenderer)) {
                LimeLog.info("Added omx.qcom/c2.qti to HEVC decoders based on GLES 3.1+ support");
                whitelistedHevcDecoders.add("omx.qcom");
                whitelistedHevcDecoders.add("c2.qti");
            }
            else {
                blacklistedDecoderPrefixes.add("OMX.qcom.video.decoder.hevc");

                // These older decoders need 4 slices per frame for best performance
                useFourSlicesPrefixes.add("omx.qcom");
            }

            // Older MediaTek SoCs have issues with HEVC rendering but the newer chips with
            // PowerVR GPUs have good HEVC support.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isPowerVR(glRenderer)) {
                LimeLog.info("Added omx.mtk to HEVC decoders based on PowerVR GPU");
                whitelistedHevcDecoders.add("omx.mtk");

                // This SoC (MT8176 in GPD XD+) supports AVC RFI too, but the maxNumReferenceFrames setting
                // required to make it work adds a huge amount of latency. However, RFI on HEVC causes
                // decoder hangs on the newer GE8100, GE8300, and GE8320 GPUs, so we limit it to the
                // Series6XT GPUs where we know it works.
                if (glRenderer.contains("GX6")) {
                    LimeLog.info("Added omx.mtk/c2.mtk to RFI list for HEVC");
                    refFrameInvalidationHevcPrefixes.add("omx.mtk");
                    refFrameInvalidationHevcPrefixes.add("c2.mtk");
                }
            }
        }

        initialized = true;
    }

    private static boolean isDecoderInList(List<String> decoderList, String decoderName) {
        if (!initialized) {
            throw new IllegalStateException("MediaCodecHelper must be initialized before use");
        }

        for (String badPrefix : decoderList) {
            if (decoderName.length() >= badPrefix.length()) {
                String prefix = decoderName.substring(0, badPrefix.length());
                if (prefix.equalsIgnoreCase(badPrefix)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Ultra Low Latency only changes anything on a hardware decoder that supports Android 11's
     * standard low-latency mode: without the option we'd use that mode alone, with it we add
     * the vendor keys on top. Elsewhere the vendor keys are always sent, so the option does nothing.
     */
    public static boolean ultraLowLatencyHasEffect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        try {
            String[] mimes = {"video/avc", "video/hevc", "video/av01"};
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder() || !info.isHardwareAccelerated()) {
                    continue;
                }
                for (String type : info.getSupportedTypes()) {
                    for (String mime : mimes) {
                        if (mime.equalsIgnoreCase(type) && decoderSupportsAndroidRLowLatency(info, mime)) {
                            return true;
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Unknown: keep the option available
            return true;
        }
        return false;
    }

    private static boolean decoderSupportsAndroidRLowLatency(MediaCodecInfo decoderInfo, String mimeType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                if (decoderInfo.getCapabilitiesForType(mimeType).isFeatureSupported(CodecCapabilities.FEATURE_LowLatency)) {
                    LimeLog.info("Low latency decoding mode supported (FEATURE_LowLatency)");
                    return true;
                }
            } catch (Exception e) {
                // Tolerate buggy codecs
                e.printStackTrace();
            }
        }

        return false;
    }

    private static boolean decoderSupportsKnownVendorLowLatencyOption(String decoderName) {
        // It's only possible to probe vendor parameters on Android 12 and above.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaCodec testCodec = null;
            try {
                // Unfortunately we have to create an actual codec instance to get supported options.
                testCodec = MediaCodec.createByCodecName(decoderName);

                // See if any of the vendor parameters match ones we know about
                for (String supportedOption : testCodec.getSupportedVendorParameters()) {
                    for (String knownLowLatencyOption : knownVendorLowLatencyOptions) {
                        if (supportedOption.equalsIgnoreCase(knownLowLatencyOption)) {
                            LimeLog.info(decoderName + " supports known low latency option: " + supportedOption);
                            return true;
                        }
                    }
                }
            } catch (Exception e) {
                // Tolerate buggy codecs
                e.printStackTrace();
            } finally {
                if (testCodec != null) {
                    testCodec.release();
                }
            }
        }
        return false;
    }

    private static boolean decoderSupportsMaxOperatingRate(String decoderName) {
        // Operate at maximum rate to lower latency as much as possible on
        // some Qualcomm platforms. We could also set KEY_PRIORITY to 0 (realtime)
        // but that will actually result in the decoder crashing if it can't satisfy
        // our (ludicrous) operating rate requirement. This seems to cause reliable
        // crashes on the Xiaomi Mi 10 lite 5G and Redmi K30i 5G on Android 10, so
        // we'll disable it on Snapdragon 765G and all non-Qualcomm devices to be safe.
        //
        // NB: Even on Android 10, this optimization still provides significant
        // performance gains on Pixel 2.
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                (
                        isDecoderInList(qualcommDecoderPrefixes, decoderName)
                                || isDecoderInList(refFrameInvalidationHevcPrefixes, decoderName) ||
                                isDecoderInList(refFrameInvalidationAvcPrefixes,  decoderName)
                ) && !isAdreno620;
    }

    // From this try on no vendor option is set, so a decoder that rejects them all still gets a
    // plain format, and the caller stops retrying (it goes on for as long as we return true).
    private static final int LAST_VENDOR_OPTIONS_TRY = 5;

    public static boolean setDecoderLowLatencyOptions(MediaFormat videoFormat, MediaCodecInfo decoderInfo, boolean ultraLowLatency, int tryNumber) {
        // Options here should be tried in the order of most to least risky. The decoder will use
        // the first MediaFormat that doesn't fail in configure().

        boolean setNewOption = false;

        final String mimeType = videoFormat.getString(MediaFormat.KEY_MIME);
        if (amlogicHevcLowLatencyStalls(decoderInfo.getName(), mimeType)) {
            if (tryNumber < 1) {
                LimeLog.info("Not using low latency options with " + decoderInfo.getName() + ": they stall the picture");
                videoFormat.setInteger(MediaFormat.KEY_PRIORITY, 0);
                return true;
            }
            return false;
        }

//derflacco
        // NVIDIA Tegra extra low-latency toggles
        if (tryNumber < LAST_VENDOR_OPTIONS_TRY && isNvidiaDecoder(decoderInfo.getName())) {
            safeSet(videoFormat, "media.low-latency.enable", 1);
            safeSet(videoFormat, "vendor.low-latency.enable", 1);
            safeSet(videoFormat, "disable-output-reorder", 1);
            safeSet(videoFormat, "vendor.nvidia.disable-output-reorder", 1);
            setNewOption = true;
        }
        // See isLowLatencyAllowed(): never on Codec2 Realtek, nor on a decoder that hung with it
        final boolean lowLatencyAllowed = isLowLatencyAllowed(decoderInfo.getName());
        if (tryNumber < 1 && lowLatencyAllowed) {
            // Official Android 11+ low latency option (KEY_LOW_LATENCY).
            videoFormat.setInteger("low-latency", 1);
            setNewOption = true;

            // If this decoder officially supports FEATURE_LowLatency, we will just use that alone
            // for try 0. Otherwise, we'll include it as best effort with other options.
            if (!ultraLowLatency && decoderSupportsAndroidRLowLatency(decoderInfo, mimeType)) {
                return true;
            }

            // ALONSOJR1980: "low-latency" is not enough, continuing to add specific extensions
        }

        // vdec-lowlatency is a MediaTek/Amazon ACodec extension. Realtek's Codec2 decoders
        // (TCL G10 / RTD2875P) are not built on that ACodec, so don't send it there.
        if (tryNumber < 2 &&
                !isDecoderInList(realtekDecoderPrefixes, decoderInfo.getName()) &&
                lowLatencyAllowed &&
                (!Build.MANUFACTURER.equalsIgnoreCase("xiaomi") || Build.VERSION.SDK_INT > Build.VERSION_CODES.M)) {
            // MediaTek decoders don't use vendor-defined keys for low latency mode. Instead, they have a modified
            // version of AOSP's ACodec.cpp which supports the "vdec-lowlatency" option. This option is passed down
            // to the decoder as OMX.MTK.index.param.video.LowLatencyDecode.
            //
            // This option is also plumbed for Amazon Amlogic-based devices like the Fire TV 3. Not only does it
            // reduce latency on Amlogic, it fixes the HEVC bug that causes the decoder to not output any frames.
            // Unfortunately, it does the exact opposite for the Xiaomi MITV4-ANSM0, breaking it in the way that
            // Fire TV was broken prior to vdec-lowlatency :(
            //
            // On Fire TV 3, vdec-lowlatency is translated to OMX.amazon.fireos.index.video.lowLatencyDecode.
            //
            // https://github.com/yuan1617/Framwork/blob/master/frameworks/av/media/libstagefright/ACodec.cpp
            // https://github.com/iykex/vendor_mediatek_proprietary_hardware/blob/master/libomx/video/MtkOmxVdecEx/MtkOmxVdecEx.h
            videoFormat.setInteger("vdec-lowlatency", 1);
            setNewOption = true;
        }

        if (tryNumber < 3) {
            if (MediaCodecHelper.decoderSupportsMaxOperatingRate(decoderInfo.getName())) {
                videoFormat.setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE);
                setNewOption = true;
            }
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                videoFormat.setInteger(MediaFormat.KEY_PRIORITY, 0);
                setNewOption = true;
            }
        }

        // MediaCodec supports vendor-defined format keys using the "vendor.<extension name>.<parameter name>" syntax.
        // These allow access to functionality that is not exposed through documented MediaFormat.KEY_* values.
        // https://cs.android.com/android/platform/superproject/+/master:hardware/qcom/sdm845/media/mm-video-v4l2/vidc/common/inc/vidc_vendor_extensions.h;l=67
        //
        // MediaCodec vendor extension support was introduced in Android 8.0:
        // https://cs.android.com/android/_/android/platform/frameworks/av/+/01c10f8cdcd58d1e7025f426a72e6e75ba5d7fc2
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Try vendor-specific low latency options
            //
            // NOTE: Update knownVendorLowLatencyOptions if you modify this code!
            if (isDecoderInList(qualcommDecoderPrefixes, decoderInfo.getName())) {
                // Examples of Qualcomm's vendor extensions for Snapdragon 845:
                // https://cs.android.com/android/platform/superproject/+/master:hardware/qcom/sdm845/media/mm-video-v4l2/vidc/vdec/src/omx_vdec_extensions.hpp
                // https://cs.android.com/android/_/android/platform/hardware/qcom/sm8150/media/+/0621ceb1c1b19564999db8293574a0e12952ff6c
                //
                // We will first try both, then try vendor.qti-ext-dec-low-latency.enable alone if that fails
                if (tryNumber < 4) {
                    // 1 = output in decode order, 0 = wait to output in display order
                    // (omx_vdec_extensions.hpp: enable ? QOMX_VIDEO_DECODE_ORDER : QOMX_VIDEO_DISPLAY_ORDER).
                    // 0 also makes the Snapdragon 8 Gen 2 HEVC decoder stop returning frames.
                    safeSet(videoFormat, "vendor.qti-ext-dec-picture-order.enable", 1);
                    setNewOption = true;
                }
                if (tryNumber < 5) {
                    videoFormat.setInteger("vendor.qti-ext-dec-low-latency.enable", 1);

                    //ALONSOJR1980 - CONFIRMED WORKING: Snapdragon Elite, SD8 gen 3, SD8 gen 2
                    //latency-wise, software fencing is the most important flag for latest Snapdragons
                    videoFormat.setInteger("vendor.qti-ext-output-sw-fence-enable.value", 1); //Snapdragon 8 gen 2
                    videoFormat.setInteger("vendor.qti-ext-output-fence.enable", 1); // Snapdragon 8s Gen 3 and Elite
                    videoFormat.setInteger("vendor.qti-ext-output-fence.fence_type", 1); // Snapdragon 8s Gen 3 and ELite / 0 = none, 1 = sw, 2 = hw, 3 = hybrid. Best option = 1
                    ////////////////////////////////////////////////////////////////////////////////

                    setNewOption = true;
                }
            }
            // ALONSOJR1980
//            else if (isDecoderInList(mtkDecoderPrefixes, decoderInfo.getName())) {
//                if (tryNumber < 4) {
//
//                    videoFormat.setInteger("vendor.mtk.vdec.cpu.boost.mode.value", 2);
//                    videoFormat.setInteger("vendor.mtk.ext.dolby.vision.cpu-boost", 1);
//                    videoFormat.setInteger("vendor.mtk.vdec.bq.guard.interval.time.value", 2);
//                    videoFormat.setInteger("vendor.mtk.vdec.buffer.fetch.timeout.ms.value", 2);
            else if (isDecoderInList(mtkDecoderPrefixes, decoderInfo.getName())) {
                if (tryNumber < 4) {
                    // --- PRESET: MTK Low-Latency (safe & balanced, no duplicates) ---

                    // Boost/DVFS: moderate profile
                    safeSet(videoFormat, "vdec-lowlatency", 1);
                    safeSet(videoFormat, "vendor.mtk.vdec.cpu.boost.mode", 2);
                    safeSet(videoFormat, "vendor.mtk.vdec.cpu.boost.mode.value", 2);
                    safeSet(videoFormat, "vendor.mtk.vdec.dvfs.mode", 2);
                    safeSet(videoFormat, "vendor.mtk.vdec.dvfs.level", 2);

                    // Pipeline / code path
                    safeSet(videoFormat, "vendor.mtk.vdec.low-latency.mode", 1);    // Enable low-latency path
                    // safeSet(videoFormat, "vendor.mtk.vdec.ultra-low-latency", 0);   // ULL off for stability
                    safeSet(videoFormat, "vendor.mtk.vdec.disable-idle", 1);        // Prevent clock downscaling

                    // Prebuffering, queue and timeouts (moderate)
                    if (mtkQueueKeysAllowed(mimeType, isFireDevice)) {
                        safeSet(videoFormat, "vendor.mtk.vdec.preload.frame.count", 1);
                        safeSet(videoFormat, "vendor.mtk.vdec.buffer.fetch.timeout.ms", 4);
                        safeSet(videoFormat, "vendor.mtk.vdec.bq.guard.interval.time", 4);
                        // Codec2 MediaTek decoders declare these parameters with a ".value" field
                        // (confirmed on Dimensity 8300 via getSupportedVendorParameters()); the names
                        // without the suffix are not declared and have no effect there.
                        safeSet(videoFormat, "vendor.mtk.vdec.buffer.fetch.timeout.ms.value", 4);
                        safeSet(videoFormat, "vendor.mtk.vdec.bq.guard.interval.time.value", 4);
                        safeSet(videoFormat, "vendor.mtk.vdec.input.max.queue.depth", 3);
                        safeSet(videoFormat, "vendor.mtk.vdec.output.max.queue.depth", 3);
                    }

                    // Pacing: controlled by the app
                    safeSet(videoFormat, "vendor.mtk.vdec.vsync.adjust.enable", 0);
                    safeSet(videoFormat, "vendor.mtk.vdec.pq", 0); // se supportato, disattiva PQ

                    // Skip/drop: only NVOP
                    safeSet(videoFormat, "vendor.mtk.vdec.nvop.skip", 1);
                    safeSet(videoFormat, "vendor.mtk.vdec.skip.mode", 0);
                    safeSet(videoFormat, "vendor.mtk.vdec.drop.nonref.frame", 0);
                    safeSet(videoFormat, "vendor.mtk.vdec.frame-drop.policy", 0);

                    // Standard Android hints
                    safeSet(videoFormat, MediaFormat.KEY_OPERATING_RATE, (int) Short.MAX_VALUE);
                    safeSet(videoFormat, MediaFormat.KEY_PRIORITY, 0);
                    setNewOption = true;
                }
            }

            else if (isDecoderInList(kirinDecoderPrefixes, decoderInfo.getName())) {
                if (tryNumber < 4) {
                    // Kirin low latency options
                    // https://developer.huawei.com/consumer/cn/forum/topic/0202325564295980115
                    videoFormat.setInteger("vendor.hisi-ext-low-latency-video-dec.video-scene-for-low-latency-req", 1);
                    videoFormat.setInteger("vendor.hisi-ext-low-latency-video-dec.video-scene-for-low-latency-rdy", -1);
                    setNewOption = true;
                }
            }
            else if (isDecoderInList(exynosDecoderPrefixes, decoderInfo.getName())) {
                if (tryNumber < 4) {
                    // Exynos low latency option for H.264 decoder
                    videoFormat.setInteger("vendor.rtc-ext-dec-low-latency.enable", 1);
                    setNewOption = true;
                }
            }
            else if (isDecoderInList(amlogicDecoderPrefixes, decoderInfo.getName())) {
                if (tryNumber < 4) {
                    // Amlogic low latency vendor extension
                    // https://github.com/codewalkerster/android_vendor_amlogic_common_prebuilt_libstagefrighthw/commit/41fefc4e035c476d58491324a5fe7666bfc2989e
                    videoFormat.setInteger("vendor.low-latency.enable", 1);
                    setNewOption = true;
                }
            }
        }


        // derflacco — final best-effort vendor extras (QTI/OMX.qcom/NVIDIA), like MTK block above
        try {
            final String __decName = (decoderInfo != null) ? decoderInfo.getName() : null;
            if (__decName != null && tryNumber < LAST_VENDOR_OPTIONS_TRY) {
                final String __dn = __decName.toLowerCase(java.util.Locale.US);
                if (isNvidiaDecoder(__decName) || isQualcommDecoder(__decName) || __dn.startsWith("omx.qcom")) {
                    applyExtraVendorOptions(videoFormat, __decName);
                    setNewOption = true;
                }
            }
        } catch (Throwable ignored) {}
        return setNewOption;
    }

    private static final java.util.Map<String, List<String>> declaredVendorParamsCache = new java.util.HashMap<>();

    // Vendor parameters a decoder declares (Android 12+). Empty if unknown. Cached per decoder name,
    // since probing needs a throwaway codec instance.
    public static List<String> getDeclaredVendorParameters(String decoderName) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || decoderName == null) {
            return new LinkedList<>();
        }
        synchronized (declaredVendorParamsCache) {
            List<String> cached = declaredVendorParamsCache.get(decoderName);
            if (cached != null) {
                return cached;
            }
            List<String> result = new LinkedList<>();
            MediaCodec testCodec = null;
            try {
                testCodec = MediaCodec.createByCodecName(decoderName);
                result.addAll(testCodec.getSupportedVendorParameters());
            } catch (Throwable t) {
                LimeLog.info("VendorParams: probing " + decoderName + " failed: " + t);
            } finally {
                if (testCodec != null) {
                    try { testCodec.release(); } catch (Throwable ignored) {}
                }
            }
            declaredVendorParamsCache.put(decoderName, result);
            return result;
        }
    }

    private static final String MTK_C2_GAME_MODE = "vendor.mtk-codec2.game-mode";
    private static final String MTK_C2_LOW_LATENCY_MODE = "vendor.mtk-codec2.low-latency-mode";

    /**
     * MediaTek Codec2 game mode for MediaTek TVs (Pentonic: TCL C6K/C7K/C8K, Philips 8xx, Sony Bravia 7...).
     * On those TVs the picture pipeline can drop every other frame ("Drop input by factor 1/2" in
     * logcat) so a 60 fps stream shows at 30. Users fixed it with these two keys set to 1, the
     * standard low-latency key removed, and KEY_OPERATING_RATE set to the stream fps instead of
     * the maximum (moonlight-stream/moonlight-android#1406). It may add about one frame of latency
     * (pabragin/moonlight-tcl), so it's opt-in.
     *
     * On Android 12+ it's only applied when the decoder declares the keys, so it can't change
     * anything on decoders that don't have them. Older Android can't be probed, so it's applied
     * as requested there.
     *
     * @return true if the options were applied
     */
    /**
     * True if some hardware MediaTek video decoder here can take the game mode keys, so the option
     * is worth showing. Android 12+ asks the decoders; older Android can't be asked, so MediaTek
     * TVs (where the half-frame-rate problem was seen) get it and nobody else.
     */
    public static boolean mtkCodec2GameModeAvailable(boolean mediaTekTv) {
        try {
            String[] mimes = {"video/avc", "video/hevc", "video/av01"};
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder() || !isDecoderInList(mtkDecoderPrefixes, info.getName())) {
                    continue;
                }
                boolean video = false;
                for (String type : info.getSupportedTypes()) {
                    for (String mime : mimes) {
                        video |= mime.equalsIgnoreCase(type);
                    }
                }
                if (!video) {
                    continue;
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    return mediaTekTv;
                }
                for (String p : getDeclaredVendorParameters(info.getName())) {
                    if (p.equalsIgnoreCase(MTK_C2_GAME_MODE) || p.equalsIgnoreCase(MTK_C2_LOW_LATENCY_MODE)) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            // Unknown: show it only where it was meant for
            return mediaTekTv;
        }
        return false;
    }

    public static boolean applyMtkCodec2GameMode(MediaFormat videoFormat, MediaCodecInfo decoderInfo, int streamFps) {
        String name = decoderInfo.getName();
        if (!isDecoderInList(mtkDecoderPrefixes, name)) {
            LimeLog.info("MtkGameMode: " + name + " is not a MediaTek decoder, skipping");
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            List<String> declared = getDeclaredVendorParameters(name);
            boolean hasGame = false, hasLowLat = false;
            for (String p : declared) {
                if (p.equalsIgnoreCase(MTK_C2_GAME_MODE)) hasGame = true;
                if (p.equalsIgnoreCase(MTK_C2_LOW_LATENCY_MODE)) hasLowLat = true;
            }
            if (!hasGame && !hasLowLat) {
                LimeLog.info("MtkGameMode: " + name + " does not declare " + MTK_C2_GAME_MODE + ", skipping");
                return false;
            }
            if (hasGame) videoFormat.setInteger(MTK_C2_GAME_MODE, 1);
            if (hasLowLat) videoFormat.setInteger(MTK_C2_LOW_LATENCY_MODE, 1);
        }
        else {
            videoFormat.setInteger(MTK_C2_GAME_MODE, 1);
            videoFormat.setInteger(MTK_C2_LOW_LATENCY_MODE, 1);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            videoFormat.removeKey("low-latency");
        }
        else {
            videoFormat.setInteger("low-latency", 0);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && streamFps > 0) {
            videoFormat.setInteger(MediaFormat.KEY_OPERATING_RATE, streamFps);
        }
        LimeLog.info("MtkGameMode: applied to " + name + " (operating rate " + streamFps + ")");
        return true;
    }

    public static boolean decoderSupportsFusedIdrFrame(MediaCodecInfo decoderInfo, String mimeType) {
        // If adaptive playback is supported, we can submit new CSD together with a keyframe
        try {
            if (decoderInfo.getCapabilitiesForType(mimeType).
                    isFeatureSupported(CodecCapabilities.FEATURE_AdaptivePlayback)) {
                LimeLog.info("Decoder supports fused IDR frames (FEATURE_AdaptivePlayback)");
                return true;
            }
        } catch (Exception e) {
            // Tolerate buggy codecs
            e.printStackTrace();
        }

        return false;
    }

    public static boolean decoderSupportsAdaptivePlayback(MediaCodecInfo decoderInfo, String mimeType) {
        if (isDecoderInList(blacklistedAdaptivePlaybackPrefixes, decoderInfo.getName())) {
            LimeLog.info("Decoder blacklisted for adaptive playback");
            return false;
        }

        try {
            if (decoderInfo.getCapabilitiesForType(mimeType).
                    isFeatureSupported(CodecCapabilities.FEATURE_AdaptivePlayback))
            {
                // This will make getCapabilities() return that adaptive playback is supported
                LimeLog.info("Adaptive playback supported (FEATURE_AdaptivePlayback)");
                return true;
            }
        } catch (Exception e) {
            // Tolerate buggy codecs
            e.printStackTrace();
        }

        return false;
    }

    public static boolean decoderNeedsConstrainedHighProfile(String decoderName) {
        return isDecoderInList(constrainedHighProfilePrefixes, decoderName);
    }

    public static boolean decoderCanDirectSubmit(String decoderName) {
        return isDecoderInList(directSubmitPrefixes, decoderName) && !isExynos4Device();
    }

    public static boolean decoderNeedsSpsBitstreamRestrictions(String decoderName) {
        return isDecoderInList(spsFixupBitstreamFixupDecoderPrefixes, decoderName);
    }

    public static boolean decoderNeedsBaselineSpsHack(String decoderName) {
        return isDecoderInList(baselineProfileHackPrefixes, decoderName);
    }

    public static byte getDecoderOptimalSlicesPerFrame(String decoderName) {
        if (isDecoderInList(useFourSlicesPrefixes, decoderName)) {
            // 4 slices per frame reduces decoding latency on older Qualcomm devices
            return 4;
        }
        else {
            // 1 slice per frame produces the optimal encoding efficiency
            return 1;
        }
    }

    public static boolean decoderSupportsRefFrameInvalidationAvc(String decoderName, int videoHeight) {
        // Reference frame invalidation is broken on low-end Snapdragon SoCs at 1080p.
        if (videoHeight > 720 && isLowEndSnapdragon) {
            return false;
        }

        // This device seems to crash constantly at 720p, so try disabling
        // RFI to see if we can get that under control.
        if (Build.DEVICE.equals("b3") || Build.DEVICE.equals("b5")) {
            return false;
        }

        return isDecoderInList(refFrameInvalidationAvcPrefixes, decoderName);
    }

    public static boolean decoderSupportsRefFrameInvalidationHevc(MediaCodecInfo decoderInfo) {
        // Without low latency mode, several reference frames can add a lot of latency on Amlogic
        // (see below), so packet loss is recovered with a full IDR frame there.
        if (amlogicHevcLowLatencyStalls(decoderInfo.getName(), "video/hevc")) {
            return false;
        }

        // HEVC decoders seem to universally support RFI, but it can have huge latency penalties
        // for some decoders due to the number of references frames being > 1. Old Amlogic
        // decoders are known to have this problem.
        //
        // If the decoder supports FEATURE_LowLatency or any vendor low latency option,
        // we will use that as an indication that it can handle HEVC RFI without excessively
        // buffering frames.
        if (decoderSupportsAndroidRLowLatency(decoderInfo, "video/hevc") ||
                decoderSupportsKnownVendorLowLatencyOption(decoderInfo.getName())) {
            LimeLog.info("Enabling HEVC RFI based on low latency option support");
            return true;
        }

        return isDecoderInList(refFrameInvalidationHevcPrefixes, decoderInfo.getName());
    }

    public static boolean decoderSupportsRefFrameInvalidationAv1(MediaCodecInfo decoderInfo) {
                final String mime = "video/av01";
                try {
                       if (decoderSupportsAndroidRLowLatency(decoderInfo, mime) ||
                                    decoderSupportsKnownVendorLowLatencyOption(decoderInfo.getName()) ||
                                   decoderSupportsAdaptivePlayback(decoderInfo, mime)) {
                                LimeLog.info("Enabling AV1 RFI (low-latency/adaptive/vendor ok)");
                                return true;
                           }
                  } catch (Throwable t) {
                        try { t.printStackTrace(); } catch (Throwable ignored) {}
                   }
                return false;
            }

    public static boolean decoderIsWhitelistedForHevc(MediaCodecInfo decoderInfo) {
        //
        // Software decoders are terrible and we never want to use them.
        // We want to catch decoders like:
        // OMX.qcom.video.decoder.hevcswvdec
        // OMX.SEC.hevc.sw.dec
        //
        if (decoderInfo.getName().contains("sw")) {
            LimeLog.info("Disallowing HEVC on software decoder: " + decoderInfo.getName());
            return false;
        }
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && (!decoderInfo.isHardwareAccelerated() || decoderInfo.isSoftwareOnly())) {
            LimeLog.info("Disallowing HEVC on software decoder: " + decoderInfo.getName());
            return false;
        }

        // If this device is media performance class 12 or higher, we will assume any hardware
        // HEVC decoder present is fast and modern enough for streaming.
        //
        // [5.3/H-1-1] MUST NOT drop more than 2 frames in 10 seconds (i.e less than 0.333 percent frame drop) for a 1080p 60 fps video session under load.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            LimeLog.info("Media performance class: " + Build.VERSION.MEDIA_PERFORMANCE_CLASS);
            if (Build.VERSION.MEDIA_PERFORMANCE_CLASS >= Build.VERSION_CODES.S) {
                LimeLog.info("Allowing HEVC based on media performance class");
                return true;
            }
        }

        // If the decoder supports FEATURE_LowLatency, we will assume it is fast and modern enough
        // to be preferable for streaming over H.264 decoders.
        if (decoderSupportsAndroidRLowLatency(decoderInfo, "video/hevc")) {
            LimeLog.info("Allowing HEVC based on FEATURE_LowLatency support");
            return true;
        }

        // Otherwise, we use our list of known working HEVC decoders
        return isDecoderInList(whitelistedHevcDecoders, decoderInfo.getName());
    }

    public static boolean isDecoderWhitelistedForAv1(MediaCodecInfo decoderInfo) {
        // Google didn't have official support for AV1 (or more importantly, a CTS test) until
        // Android 10, so don't use any decoder before then.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false;
        }

        //
        // Software decoders are terrible and we never want to use them.
        // We want to catch decoders like:
        // OMX.qcom.video.decoder.hevcswvdec
        // OMX.SEC.hevc.sw.dec
        //
        if (decoderInfo.getName().contains("sw")) {
            LimeLog.info("Disallowing AV1 on software decoder: " + decoderInfo.getName());
            return false;
        }
        else if (!decoderInfo.isHardwareAccelerated() || decoderInfo.isSoftwareOnly()) {
            LimeLog.info("Disallowing AV1 on software decoder: " + decoderInfo.getName());
            return false;
        }

        // TODO: Test some AV1 decoders
        return false;
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("NewApi")
    private static LinkedList<MediaCodecInfo> getMediaCodecList() {
        LinkedList<MediaCodecInfo> infoList = new LinkedList<>();

        MediaCodecList mcl = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
        Collections.addAll(infoList, mcl.getCodecInfos());

        return infoList;
    }

    @SuppressWarnings("RedundantThrows")
    public static String dumpDecoders() throws Exception {
        String str = "";
        for (MediaCodecInfo codecInfo : getMediaCodecList()) {
            // Skip encoders
            if (codecInfo.isEncoder()) {
                continue;
            }

            str += "Decoder: "+codecInfo.getName()+"\n";
            for (String type : codecInfo.getSupportedTypes()) {
                str += "\t"+type+"\n";
                CodecCapabilities caps = codecInfo.getCapabilitiesForType(type);

                for (CodecProfileLevel profile : caps.profileLevels) {
                    str += "\t\t"+profile.profile+" "+profile.level+"\n";
                }
            }
        }
        return str;
    }

    private static MediaCodecInfo findPreferredDecoder() {
        // This is a different algorithm than the other findXXXDecoder functions,
        // because we want to evaluate the decoders in our list's order
        // rather than MediaCodecList's order

        if (!initialized) {
            throw new IllegalStateException("MediaCodecHelper must be initialized before use");
        }

        for (String preferredDecoder : preferredDecoders) {
            for (MediaCodecInfo codecInfo : getMediaCodecList()) {
                // Skip encoders
                if (codecInfo.isEncoder()) {
                    continue;
                }

                // Check for preferred decoders
                if (preferredDecoder.equalsIgnoreCase(codecInfo.getName())) {
                    LimeLog.info("Preferred decoder choice is "+codecInfo.getName());
                    return codecInfo;
                }
            }
        }

        return null;
    }

    private static boolean isCodecBlacklisted(MediaCodecInfo codecInfo) {
        // Use the new isSoftwareOnly() function on Android Q
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (!SHOULD_BYPASS_SOFTWARE_BLOCK && codecInfo.isSoftwareOnly()) {
                LimeLog.info("Skipping software-only decoder: "+codecInfo.getName());
                return true;
            }
        }

        // Check for explicitly blacklisted decoders
        if (isDecoderInList(blacklistedDecoderPrefixes, codecInfo.getName())) {
            LimeLog.info("Skipping blacklisted decoder: "+codecInfo.getName());
            return true;
        }

        return false;
    }

    public static MediaCodecInfo findFirstDecoder(String mimeType) {
        for (MediaCodecInfo codecInfo : getMediaCodecList()) {
            // Skip encoders
            if (codecInfo.isEncoder()) {
                continue;
            }

            // Skip compatibility aliases on Q+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (codecInfo.isAlias()) {
                    continue;
                }
            }

            // Find a decoder that supports the specified video format
            for (String mime : codecInfo.getSupportedTypes()) {
                if (mime.equalsIgnoreCase(mimeType)) {
                    // Skip blacklisted codecs
                    if (isCodecBlacklisted(codecInfo)) {
                        continue;
                    }

                    LimeLog.info("First decoder choice is "+codecInfo.getName());
                    return codecInfo;
                }
            }
        }

        return null;
    }

    public static MediaCodecInfo findProbableSafeDecoder(String mimeType, int requiredProfile) {
        // First look for a preferred decoder by name
        MediaCodecInfo info = findPreferredDecoder();
        if (info != null) {
            return info;
        }

        // Now look for decoders we know are safe
        try {
            // If this function completes, it will determine if the decoder is safe
            return findKnownSafeDecoder(mimeType, requiredProfile);
        } catch (Exception e) {
            // Some buggy devices seem to throw exceptions
            // from getCapabilitiesForType() so we'll just assume
            // they're okay and go with the first one we find
            return findFirstDecoder(mimeType);
        }
    }

    // We declare this method as explicitly throwing Exception
    // since some bad decoders can throw IllegalArgumentExceptions unexpectedly
    // and we want to be sure all callers are handling this possibility
    @SuppressWarnings("RedundantThrows")
    private static MediaCodecInfo findKnownSafeDecoder(String mimeType, int requiredProfile) throws Exception {
        // Some devices (Exynos devces, at least) have two sets of decoders.
        // The first set of decoders are C2 which do not support FEATURE_LowLatency,
        // but the second set of OMX decoders do support FEATURE_LowLatency. We want
        // to pick the OMX decoders despite the fact that C2 is listed first.
        // On some Qualcomm devices (like Pixel 4), there are separate low latency decoders
        // (like c2.qti.hevc.decoder.low_latency) that advertise FEATURE_LowLatency while
        // the standard ones (like c2.qti.hevc.decoder) do not. Like Exynos, the decoders
        // with FEATURE_LowLatency support are listed after the standard ones.
        for (int i = 0; i < 2; i++) {
            for (MediaCodecInfo codecInfo : getMediaCodecList()) {
                // Skip encoders
                if (codecInfo.isEncoder()) {
                    continue;
                }

                // Skip compatibility aliases on Q+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (codecInfo.isAlias()) {
                        continue;
                    }
                }

                // Find a decoder that supports the requested video format
                for (String mime : codecInfo.getSupportedTypes()) {
                    if (mime.equalsIgnoreCase(mimeType)) {
                        LimeLog.info("Examining decoder capabilities of " + codecInfo.getName() + " (round " + (i + 1) + ")");

                        // Skip blacklisted codecs
                        if (isCodecBlacklisted(codecInfo)) {
                            continue;
                        }

                        CodecCapabilities caps = codecInfo.getCapabilitiesForType(mime);

                        if (i == 0 && !decoderSupportsAndroidRLowLatency(codecInfo, mime)) {
                            LimeLog.info("Skipping decoder that lacks FEATURE_LowLatency for round 1");
                            continue;
                        }

                        if (requiredProfile != -1) {
                            for (CodecProfileLevel profile : caps.profileLevels) {
                                if (profile.profile == requiredProfile) {
                                    LimeLog.info("Decoder " + codecInfo.getName() + " supports required profile");
                                    return codecInfo;
                                }
                            }

                            LimeLog.info("Decoder " + codecInfo.getName() + " does NOT support required profile");
                        } else {
                            return codecInfo;
                        }
                    }
                }
            }
        }

        return null;
    }

    public static String readCpuinfo() throws Exception {
        StringBuilder cpuInfo = new StringBuilder();
        try (final BufferedReader br = new BufferedReader(new FileReader(new File("/proc/cpuinfo")))) {
            for (;;) {
                int ch = br.read();
                if (ch == -1)
                    break;
                cpuInfo.append((char)ch);
            }

            return cpuInfo.toString();
        }
    }

    private static boolean stringContainsIgnoreCase(String string, String substring) {
        return string.toLowerCase(Locale.ENGLISH).contains(substring.toLowerCase(Locale.ENGLISH));
    }

    public static boolean isExynos4Device() {
        try {
            // Try reading CPU info too look for 
            String cpuInfo = readCpuinfo();

            // SMDK4xxx is Exynos 4 
            if (stringContainsIgnoreCase(cpuInfo, "SMDK4")) {
                LimeLog.info("Found SMDK4 in /proc/cpuinfo");
                return true;
            }

            // If we see "Exynos 4" also we'll count it
            if (stringContainsIgnoreCase(cpuInfo, "Exynos 4")) {
                LimeLog.info("Found Exynos 4 in /proc/cpuinfo");
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            File systemDir = new File("/sys/devices/system");
            File[] files = systemDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (stringContainsIgnoreCase(f.getName(), "exynos4")) {
                        LimeLog.info("Found exynos4 in /sys/devices/system");
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return false;
    }




    // ====== Decoder/Vendor Key Audit (lightweight) ======
    // Collects vendor keys we attempt to set and whether they appear accepted.
    // Enable with beginDecoderAudit(format) before applying vendor options; call
    // finalizeDecoderAudit(decoderName, codec, format) after start() to attempt runtime setParameters checks.
    private static final java.util.ArrayList<String> __auditKey = new java.util.ArrayList<>(64);
    private static final java.util.ArrayList<String> __auditVal = new java.util.ArrayList<>(64);
    private static final java.util.ArrayList<Integer> __auditTry = new java.util.ArrayList<>(64);
    private static volatile int __auditCurrentTry = -1;

    // 0=int, 1=bool, 2=long, 3=string
    private static final java.util.ArrayList<Integer> __auditType = new java.util.ArrayList<>(64);
    private static final java.util.ArrayList<Boolean> __auditPutOk = new java.util.ArrayList<>(64);
    private static volatile boolean __auditEnabled = false;

    private static void __vAudit(String msg) {
        try { com.limelight.LimeLog.info("[DecoderAudit] " + msg); } catch (Throwable ignored) {}
        try { android.util.Log.i("DecoderAudit", msg); } catch (Throwable ignored) {}
    }

    public static void beginDecoderAudit(android.media.MediaFormat format) {
        __auditEnabled = true;
        try { __auditKey.clear(); __auditVal.clear(); __auditType.clear(); __auditPutOk.clear(); __auditTry.clear(); __auditCurrentTry = -1; } catch (Throwable ignored) {}
        // Log a compact snapshot of key format params we care about up front
        try {
            String mime = null; int w = -1, h = -1, op = -1, prio = -1;
            try { mime = format.containsKey(android.media.MediaFormat.KEY_MIME) ? format.getString(android.media.MediaFormat.KEY_MIME) : null; } catch (Throwable ignored2) {}
            try { w = format.containsKey(android.media.MediaFormat.KEY_WIDTH) ? format.getInteger(android.media.MediaFormat.KEY_WIDTH) : -1; } catch (Throwable ignored2) {}
            try { h = format.containsKey(android.media.MediaFormat.KEY_HEIGHT) ? format.getInteger(android.media.MediaFormat.KEY_HEIGHT) : -1; } catch (Throwable ignored2) {}
            try { op = format.containsKey(android.media.MediaFormat.KEY_OPERATING_RATE) ? format.getInteger(android.media.MediaFormat.KEY_OPERATING_RATE) : -1; } catch (Throwable ignored2) {}
            try { prio = format.containsKey(android.media.MediaFormat.KEY_PRIORITY) ? format.getInteger(android.media.MediaFormat.KEY_PRIORITY) : -1; } catch (Throwable ignored2) {}
            __vAudit("BEGIN mime=" + (mime==null?"<null>":mime) + " size=" + w + "x" + h + " operatingRate=" + op + " priority=" + prio);
        } catch (Throwable ignored) {}
    }
    // Track current configuration try number for audit aggregation
    public static void auditSetTryNumber(int tryNumber) {
        __auditCurrentTry = tryNumber;
        try { __vAudit("TRY " + tryNumber); } catch (Throwable ignored) {}
    }


    private static void __auditRecord(String key, Object value, int type, boolean putOk) {
        if (!__auditEnabled) return;
        try {
            __auditKey.add(key);
            __auditVal.add(String.valueOf(value));
            __auditType.add(type);
            __auditPutOk.add(putOk);
        } catch (Throwable ignored) {}
    }

    public static void finalizeDecoderAudit(String decoderName, android.media.MediaCodec codec, android.media.MediaFormat baseFormat, android.media.MediaFormat inputFormat, android.media.MediaFormat outputFormat){
        if (!__auditEnabled) return;
        StringBuilder sb = new StringBuilder(256);
        try {
            sb.append("SELECTED=").append(decoderName == null ? "<unknown>" : decoderName);
            try {
                int op = baseFormat.containsKey(android.media.MediaFormat.KEY_OPERATING_RATE) ? baseFormat.getInteger(android.media.MediaFormat.KEY_OPERATING_RATE) : -1;
                int prio = baseFormat.containsKey(android.media.MediaFormat.KEY_PRIORITY) ? baseFormat.getInteger(android.media.MediaFormat.KEY_PRIORITY) : -1;
                sb.append(" operatingRate=").append(op).append(" priority=").append(prio);
            } catch (Throwable ignored2) {}
        } catch (Throwable ignored) {}



        // Deduplicate attempts, track presence in input/output, and test runtime setParameters once per key
        java.util.LinkedHashMap<String, int[]> agg = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, java.util.HashSet<Integer>> tries = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, String> rtStatus = new java.util.LinkedHashMap<>();

        for (int i = 0; i < __auditKey.size(); i++) {
            String k = __auditKey.get(i);
            String v = __auditVal.get(i);
            boolean putOk = __auditPutOk.get(i) != null ? __auditPutOk.get(i) : false;
            int tnum = (i < __auditTry.size() && __auditTry.get(i) != null) ? __auditTry.get(i) : -1;

            // presence in formats
            String inState = "n/a";
            String outState = "n/a";
            try { if (inputFormat != null) inState = inputFormat.containsKey(k) ? "in" : "n/a"; } catch (Throwable ignored) {}
            try { if (outputFormat != null) outState = outputFormat.containsKey(k) ? "out" : "n/a"; } catch (Throwable ignored) {}

            String key = k + "=" + v;
            int[] arr = agg.get(key);
            if (arr == null) { arr = new int[]{0,0,0,0}; agg.put(key, arr); tries.put(key, new java.util.HashSet<Integer>()); }
            arr[0] += 1;                 // count
            arr[1] |= putOk ? 1 : 0;     // any put ok
            arr[2] |= "in".equals(inState) ? 1 : 0;   // present in input
            arr[3] |= "out".equals(outState) ? 1 : 0; // present in output
            tries.get(key).add(tnum);

            // runtime check only once per unique key
            if (!rtStatus.containsKey(key)) {
                String runtime = "n/a";
                if (codec != null) {
                    try {
                        android.os.Bundle b = new android.os.Bundle();
                        // Guess type from stored type array by scanning same (k,v) pair
                        int typeGuess = -1;
                        for (int j = 0; j < __auditKey.size(); j++) {
                            if (__auditKey.get(j).equals(k) && __auditVal.get(j).equals(v)) { typeGuess = __auditType.get(j); break; }
                        }
                        switch (typeGuess) {
                            case 0: // int
                                try { b.putInt(k, Integer.parseInt(v)); } catch (Throwable ignored) { b.putInt(k, 1); }
                                break;
                            case 1: // bool
                                b.putInt(k, ("true".equalsIgnoreCase(v) || "1".equals(v)) ? 1 : 0);
                                break;
                            case 2: // long
                                try { b.putLong(k, Long.parseLong(v)); } catch (Throwable ignored) { b.putLong(k, 1L); }
                                break;
                            case 3: // string
                                b.putString(k, v);
                                break;
                            default:
                                // fallback try as int
                                try { b.putInt(k, Integer.parseInt(v)); } catch (Throwable ignored) { b.putString(k, v); }
                        }
                        try {
                            codec.setParameters(b);
                            runtime = "ok";
                        } catch (Throwable t2) {
                            runtime = "fail";
                        }
                    } catch (Throwable ignored) {}
                }
                rtStatus.put(key, runtime);
            }
        }

        java.util.ArrayList<String> results = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String,int[]> e : agg.entrySet()) {
            String key = e.getKey();
            int[] arr = e.getValue();
            java.util.Set<Integer> ts = tries.get(key);
            String rt = rtStatus.containsKey(key) ? rtStatus.get(key) : "n/a";
            StringBuilder tag = new StringBuilder();
            tag.append(key);
            if (arr[0] > 1) tag.append(" x").append(arr[0]);
            tag.append(" (put=").append((arr[1]==1) ? "ok" : "fail")
               .append(", rt=").append(rt)
               .append(", fmt=").append(arr[2]==1 ? "in" : "-").append("/").append(arr[3]==1 ? "out" : "-")
               .append(", T=").append(ts==null||ts.isEmpty() ? "-" : ts.toString())
               .append(")");
            results.add(tag.toString());
        }
    // Emit final line
        try {
            if (!results.isEmpty()) {
                sb.append(" | ATTEMPTS(").append(results.size()).append(")=");
                for (int i = 0; i < results.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(results.get(i));
                }
            } else {
                sb.append(" | ATTEMPTS(0)=<none>");
            }
            __vAudit(sb.toString());
        } catch (Throwable ignored6) {}

        __auditEnabled = false;
        try { __auditKey.clear(); __auditVal.clear(); __auditType.clear(); __auditPutOk.clear(); } catch (Throwable ignored7) {}
    }

    // Back-compat overload
    /**
     * Logs the vendor parameters that the decoder really declares (Android 12+), and which of the
     * vendor.* keys we put in the MediaFormat are NOT declared by the decoder. Codec2 silently drops
     * undeclared vendor keys, so those keys have no effect on that device.
     *
     * Useful on MediaTek (c2.mtk.*) phones and TVs, where most known low-latency keys are unverified.
     * Logcat filter: "VendorParams".
     */
    public static void logSupportedVendorParameters(MediaCodec codec, MediaFormat configuredFormat) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || codec == null) {
            return;
        }

        String name = "<unknown>";
        try {
            name = codec.getName();
        } catch (Throwable ignored) {}

        java.util.List<String> supported;
        try {
            supported = codec.getSupportedVendorParameters();
        } catch (Throwable t) {
            LimeLog.info("VendorParams: " + name + " getSupportedVendorParameters() failed: " + t);
            return;
        }

        if (supported == null || supported.isEmpty()) {
            LimeLog.info("VendorParams: " + name + " declares no vendor parameters");
        }
        else {
            java.util.List<String> sorted = new java.util.ArrayList<>(supported);
            java.util.Collections.sort(sorted);
            LimeLog.info("VendorParams: " + name + " declares " + sorted.size() + " vendor parameters:");
            for (String param : sorted) {
                LimeLog.info("VendorParams:   " + param);
            }
        }

        // Cross-check the vendor keys we set (MediaFormat.getKeys() is Android 10+, always true here)
        if (configuredFormat != null) {
            java.util.HashSet<String> supportedLower = new java.util.HashSet<>();
            if (supported != null) {
                for (String param : supported) {
                    supportedLower.add(param.toLowerCase(java.util.Locale.US));
                }
            }

            java.util.List<String> accepted = new java.util.ArrayList<>();
            java.util.List<String> ignored = new java.util.ArrayList<>();
            try {
                for (String key : configuredFormat.getKeys()) {
                    if (!key.startsWith("vendor.")) {
                        continue;
                    }
                    // Vendor parameters are declared as "vendor.<ext>.<param>"; a key may also
                    // name a sub-field ("vendor.<ext>.<param>.value"), so accept prefix matches.
                    String keyLower = key.toLowerCase(java.util.Locale.US);
                    boolean found = supportedLower.contains(keyLower);
                    if (!found) {
                        for (String param : supportedLower) {
                            if (keyLower.startsWith(param + ".")) {
                                found = true;
                                break;
                            }
                        }
                    }
                    (found ? accepted : ignored).add(key);
                }
            } catch (Throwable ignored2) {}

            LimeLog.info("VendorParams: " + name + " set+declared: " + accepted);
            LimeLog.info("VendorParams: " + name + " set but NOT declared (no effect): " + ignored);
        }
    }

    public static void finalizeDecoderAudit(String decoderName, android.media.MediaCodec codec, android.media.MediaFormat finalFormat) {
        finalizeDecoderAudit(decoderName, codec, finalFormat, null, null);
    }

// --- Helpers to safely set vendor-specific flags without crashing ---

    private static void safeSet(MediaFormat format, String key, int value) {
        try {
            format.setInteger(key, value);
            __auditRecord(key, value, 0, true);
        } catch (Throwable ignored) {
            __auditRecord(key, value, 0, false);
            // key not supported, ignore
        }
    }

    private static void safeSet(MediaFormat format, String key, boolean value) {
        try {
            format.setInteger(key, value ? 1 : 0);
            __auditRecord(key, value, 1, true);
        } catch (Throwable ignored) {
            __auditRecord(key, value, 0, false);
            // key not supported, ignore
        }
    }

    private static void safeSet(MediaFormat format, String key, long value) {
        try {
            format.setLong(key, value);
            __auditRecord(key, value, 2, true);
        } catch (Throwable ignored) {
            __auditRecord(key, value, 0, false);
            // key not supported, ignore
        }
    }

    private static void safeSet(MediaFormat format, String key, String value) {
        try {
            format.setString(key, value);
            __auditRecord(key, value, 3, true);
        } catch (Throwable ignored) {
            __auditRecord(key, value, 0, false);
            // key not supported, ignore
        }
    }

    //derflacco
    public static void applyExtraVendorOptions(MediaFormat videoFormat, String decoderName) {
        if (videoFormat == null || decoderName == null) return;
        // NVIDIA Tegra (Shield TV): enable generic low-latency + disable frame reordering
        if (isNvidiaDecoder(decoderName)) {
            safeSet(videoFormat, "media.low-latency.enable", 1);
            safeSet(videoFormat, "vendor.low-latency.enable", 1); // fallback generic vendor key
            safeSet(videoFormat, "disable-output-reorder", 1);
            safeSet(videoFormat, "vendor.nvidia.disable-output-reorder", 1); // in case vendor namespace is required
            safeSet(videoFormat, MediaFormat.KEY_OPERATING_RATE, (int) Short.MAX_VALUE);
            safeSet(videoFormat, MediaFormat.KEY_PRIORITY, 0);
        }
        // Legacy Qualcomm OMX decoders. Everything else Qualcomm needs is in setDecoderLowLatencyOptions():
        // these run last, so repeating a key here would override the value and the retries there.
        // Left out on purpose:
        // - vendor.qti-ext-dec-frame-drop.enable: lets the decoder drop frames without telling us.
        // - KEY_PRIORITY 0 together with the maximum KEY_OPERATING_RATE: crashes some Snapdragons
        //   (see decoderSupportsMaxOperatingRate()).
        if (decoderName.toLowerCase(java.util.Locale.US).startsWith("omx.qcom")) {
            // Reduce DPB output delay on older OMX stacks
            safeSet(videoFormat, "vendor.qti-ext-dec-dpb-output-delay.enable", 0);
            // 0 = decode every picture type
            safeSet(videoFormat, "vendor.qti-ext-dec-picture-type.enable", 0); //ignored in logs
        }
    }

    public static boolean isMediaTekDecoder(String decoderName) {
        return isDecoderInList(mtkDecoderPrefixes, decoderName);
    }

    /** Apply framework low-latency after codec.start() on API 30+. */
    public static void applyFrameworkLowLatencyPostStart(final android.media.MediaCodec codec, String mimeType) {
        if (codec == null) return;
        // See setDecoderLowLatencyOptions(): this mode hangs or stalls some decoders
        if (!isLowLatencyAllowed(codec.getName()) ||
                amlogicHevcLowLatencyStalls(codec.getName(), mimeType)) return;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            try {
                android.os.Bundle b = new android.os.Bundle();
                b.putInt("low-latency", 1);   // A11+ parameter key
                codec.setParameters(b);
                try { LimeLog.info("Applied post-start low-latency parameter"); } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
        }
    }
// --- end helpers ---
}
