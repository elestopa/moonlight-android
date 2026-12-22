package com.limelight.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;

import org.junit.Test;

/** The updater must install the renamed app (Lunimbo) from the old package, and nothing else. */
public class PackageMigrationTest {
    private static final String LUNIMBO = "com.limelight.lunimbo";

    private static Context app(String pkg) {
        Context context = mock(Context.class);
        when(context.getPackageName()).thenReturn(pkg);
        return context;
    }

    @Test
    public void readsPackageFromReleaseNotes() {
        assertEquals(LUNIMBO, PackageMigration.packageFromNotes(
                "## Novedades\n- x\n\n<!-- diana-package: com.limelight.lunimbo -->\n"));
        assertNull(PackageMigration.packageFromNotes("## Novedades\n- x"));
        assertNull(PackageMigration.packageFromNotes(null));
    }

    @Test
    public void oldAppInstallsOnlyTheNewPackage() {
        Context old = app("com.limelight.noirdebug");
        assertEquals(LUNIMBO, PackageMigration.installTarget(old, LUNIMBO));
        assertEquals("com.limelight.noirdebug", PackageMigration.installTarget(old, null));
        assertEquals("com.limelight.noirdebug", PackageMigration.installTarget(old, "com.example.other"));
    }

    @Test
    public void newAppUpdatesItself() {
        assertEquals(LUNIMBO, PackageMigration.installTarget(app(LUNIMBO), LUNIMBO));
        assertEquals(LUNIMBO, PackageMigration.installTarget(app(LUNIMBO), null));
    }
}
