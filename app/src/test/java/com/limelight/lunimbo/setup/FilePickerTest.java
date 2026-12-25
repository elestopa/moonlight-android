package com.limelight.lunimbo.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** Android TV's placeholder picker can't save anything: it must not be taken for a real one. */
public class FilePickerTest {
    private static ResolveInfo handler(String pkg, boolean exported) {
        ResolveInfo info = new ResolveInfo();
        info.activityInfo = new ActivityInfo();
        info.activityInfo.packageName = pkg;
        info.activityInfo.name = pkg + ".Picker";
        info.activityInfo.exported = exported;
        return info;
    }

    private static final ResolveInfo TV_STUB = handler("com.android.tv.frameworkpackagestubs", true);
    private static final ResolveInfo PICKER = handler("com.google.android.documentsui", true);

    @Test
    public void recognisesThePlaceholder() {
        assertTrue(FilePicker.isPlaceholder(TV_STUB.activityInfo));
        assertTrue(FilePicker.isPlaceholder(handler("com.android.frameworkpackagestubs", true).activityInfo));
        assertFalse(FilePicker.isPlaceholder(PICKER.activityInfo));
    }

    @Test
    public void picksTheRealOneBehindThePlaceholder() {
        assertNull(FilePicker.firstReal(Collections.singletonList(TV_STUB)));
        assertNull(FilePicker.firstReal(Arrays.asList(TV_STUB, handler("com.example.files", false))));
        assertEquals(PICKER.activityInfo, FilePicker.firstReal(Arrays.asList(TV_STUB, PICKER)));
    }

    @Test
    public void onlyAnInstantCancelMeansNoPicker() {
        assertTrue(FilePicker.cancelledInstantly(5000, 5300));
        assertFalse(FilePicker.cancelledInstantly(5000, 8000));
        // Unknown start time, for example if the screen was recreated meanwhile
        assertFalse(FilePicker.cancelledInstantly(0, 300));
    }
}
