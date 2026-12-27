LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := fluidity
LOCAL_SRC_FILES := timestamps.c
LOCAL_LDLIBS := -lEGL
include $(BUILD_SHARED_LIBRARY)
