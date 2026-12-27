// EGL_ANDROID_get_frame_timestamps, which has no Java API. Everything acts on the current surface.
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <stdint.h>

static PFNEGLGETNEXTFRAMEIDANDROIDPROC getNextFrameId;
static PFNEGLGETFRAMETIMESTAMPSANDROIDPROC getFrameTimestamps;
static PFNEGLGETFRAMETIMESTAMPSUPPORTEDANDROIDPROC isSupported;

// The start of Android's ANativeWindow (system/window.h), the same since Android 1. There is no
// public way to ask for more buffers with OpenGL, and a decoder has many more than OpenGL gets.
struct Window {
    int magic, version;
    void *reserved[4];
    void (*incRef)(void *);
    void (*decRef)(void *);
    uint32_t flags;
    int minSwapInterval, maxSwapInterval;
    float xdpi, ydpi;
    intptr_t oem[4];
    void *setSwapInterval, *oldDequeue, *oldLock, *oldQueue, *query;
    int (*perform)(struct Window *, int, ...);
};
#define WINDOW_MAGIC 0x5f776e64 // '_wnd'
#define SET_BUFFER_COUNT 4

// 0 if it worked. Before drawing the first frame
JNIEXPORT jint JNICALL
Java_com_limelight_fluidity_FrameTimestamps_setBuffers(JNIEnv *env, jclass clazz, jobject surface, jint count) {
    ANativeWindow *window = ANativeWindow_fromSurface(env, surface);
    if (!window) {
        return -1;
    }
    struct Window *w = (struct Window *) window;
    int result = w->magic == WINDOW_MAGIC && w->perform ? w->perform(w, SET_BUFFER_COUNT, (size_t) count) : -2;
    ANativeWindow_release(window);
    return result;
}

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

// Time on screen, or when the system took it to compose the picture (ns, CLOCK_MONOTONIC like System.nanoTime()), -2 pending, -1 never happened,
// -3 the system no longer remembers that frame
JNIEXPORT jlong JNICALL
Java_com_limelight_fluidity_FrameTimestamps_time(JNIEnv *env, jclass clazz, jlong frameId, jboolean latch) {
    EGLint name = latch ? EGL_COMPOSITION_LATCH_TIME_ANDROID : EGL_DISPLAY_PRESENT_TIME_ANDROID;
    EGLnsecsANDROID value = 0;
    if (!getFrameTimestamps(eglGetCurrentDisplay(), eglGetCurrentSurface(EGL_DRAW),
                            (EGLuint64KHR) frameId, 1, &name, &value)) {
        eglGetError();
        return -3;
    }
    return value;
}
