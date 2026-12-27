// EGL_ANDROID_get_frame_timestamps, which has no Java API. Everything acts on the current surface.
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <jni.h>

static PFNEGLGETNEXTFRAMEIDANDROIDPROC getNextFrameId;
static PFNEGLGETFRAMETIMESTAMPSANDROIDPROC getFrameTimestamps;
static PFNEGLGETFRAMETIMESTAMPSUPPORTEDANDROIDPROC isSupported;

// Bits: 1 = the functions exist and could be turned on, 2 = time on screen, 4 = latch time
JNIEXPORT jint JNICALL
Java_com_limelight_fluidity_FrameTimestamps_enable(JNIEnv *env, jclass clazz) {
    EGLDisplay display = eglGetCurrentDisplay();
    EGLSurface surface = eglGetCurrentSurface(EGL_DRAW);
    getNextFrameId = (PFNEGLGETNEXTFRAMEIDANDROIDPROC) eglGetProcAddress("eglGetNextFrameIdANDROID");
    getFrameTimestamps = (PFNEGLGETFRAMETIMESTAMPSANDROIDPROC) eglGetProcAddress("eglGetFrameTimestampsANDROID");
    isSupported = (PFNEGLGETFRAMETIMESTAMPSUPPORTEDANDROIDPROC)
            eglGetProcAddress("eglGetFrameTimestampSupportedANDROID");
    if (!getNextFrameId || !getFrameTimestamps || !isSupported ||
            !eglSurfaceAttrib(display, surface, EGL_TIMESTAMPS_ANDROID, EGL_TRUE)) {
        return 0;
    }
    return 1 | (isSupported(display, surface, EGL_DISPLAY_PRESENT_TIME_ANDROID) ? 2 : 0) |
           (isSupported(display, surface, EGL_COMPOSITION_LATCH_TIME_ANDROID) ? 4 : 0);
}

// Id of the frame that the next eglSwapBuffers() will send; 0 if it failed
JNIEXPORT jlong JNICALL
Java_com_limelight_fluidity_FrameTimestamps_nextFrameId(JNIEnv *env, jclass clazz) {
    EGLuint64KHR id = 0;
    if (!getNextFrameId(eglGetCurrentDisplay(), eglGetCurrentSurface(EGL_DRAW), &id)) {
        eglGetError();
        return 0;
    }
    return (jlong) id;
}

// Time on screen (ns, CLOCK_MONOTONIC like System.nanoTime()), -2 pending, -1 never happened,
// -3 the system no longer remembers that frame
JNIEXPORT jlong JNICALL
Java_com_limelight_fluidity_FrameTimestamps_presentTime(JNIEnv *env, jclass clazz, jlong frameId) {
    EGLint name = EGL_DISPLAY_PRESENT_TIME_ANDROID;
    EGLnsecsANDROID value = 0;
    if (!getFrameTimestamps(eglGetCurrentDisplay(), eglGetCurrentSurface(EGL_DRAW),
                            (EGLuint64KHR) frameId, 1, &name, &value)) {
        eglGetError();
        return -3;
    }
    return value;
}
