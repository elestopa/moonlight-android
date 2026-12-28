package com.limelight.lunimbo.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.limelight.PcView;
import com.limelight.R;
import com.limelight.TestLogSuppressor;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.preferences.GlPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.util.ReflectionHelpers;

/** New versions must be told on devices that never close the app, such as TVs, without nagging. */
@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class UpdateNoticeTest {
    private static final int NEWER = 999999;

    @BeforeClass
    public static void suppressInvalidIdLogs() {
        TestLogSuppressor.install();
    }

    // Not Shadows.shadowOf(): its overloads need classes that aren't in the test classpath
    private static ShadowPackageManager packageManager(Context context) {
        return Shadow.extract(context.getPackageManager());
    }

    // DeviceClass remembers its answer, also for the other tests
    @Before
    @After
    public void forgetDeviceClass() {
        ReflectionHelpers.setStaticField(DeviceClass.class, "cachedIsTv", null);
    }

    @Test
    public void sameVersionIsNotOfferedAgainForHours() {
        assertTrue(UpdateChecker.shouldOffer(454, -1, 0));
        assertFalse(UpdateChecker.shouldOffer(454, 454, UpdateChecker.CHECK_INTERVAL_MS));
        assertTrue(UpdateChecker.shouldOffer(454, 454, UpdateChecker.SAME_BUILD_NOTICE_MS));
        // A version newer than the one put off is told at once
        assertTrue(UpdateChecker.shouldOffer(455, 454, 0));
    }

    @Test
    public void notesAreASummaryOfEveryGroup() {
        String notes = UpdateChecker.extractNotes("## Descargar\n- no\n\n## Novedades\n\n### Uno *(experimental)*\n" +
                "- **La opción está a la vista, apagada.** Cuando dos llegan, espera.\n" +
                "- **Qué ganas:** unos 8.000 fotogramas, p. ej. en un juego. Lo demás igual.\n- **Tercero.** Fuera.\n" +
                "- **Sin probar:** partidas largas. Avisa.\n\n### Dos\n- **Arreglado** en teles.\n");
        assertEquals("Uno (experimental)\n• La opción está a la vista, apagada.\n" +
                "• Qué ganas: unos 8.000 fotogramas, p. ej. en un juego.\n• Sin probar: partidas largas.\n\n" +
                "Dos\n• Arreglado en teles.", notes);
    }

    @Test
    public void notesWithoutGroupsAreKeptWhole() {
        assertEquals("• Uno. Dos. sigue\n• Tres", UpdateChecker.extractNotes("## Novedades\n- Uno. Dos.\nsigue\n- Tres"));
    }

    @Test
    public void tvShowsTheUpdateButtonUntilSkipped() {
        Context context = ApplicationProvider.getApplicationContext();
        packageManager(context).setSystemFeature(PackageManager.FEATURE_LEANBACK, true);
        assertTrue(DeviceClass.isTv(context));
        // Without a cached renderer PcView first shows an OpenGL screen and has no button yet
        GlPreferences gl = GlPreferences.readPreferences(context);
        gl.glRenderer = "test";
        gl.savedFingerprint = Build.FINGERPRINT;
        gl.writePreferences();
        SharedPreferences prefs = context.getSharedPreferences("diana_update_checker", Context.MODE_PRIVATE);
        prefs.edit().putInt("available_build", NEWER).putString("available_name", "Lunimbo " + NEWER).commit();

        PcView activity = Robolectric.buildActivity(PcView.class).create().get();
        ExtendedFloatingActionButton button = activity.findViewById(R.id.updateButton);
        activity.onUpdateStateChanged();
        assertEquals(View.VISIBLE, button.getVisibility());
        // With its text, not only the icon
        assertTrue(button.isExtended());

        prefs.edit().putInt("skipped_build", NEWER).commit();
        activity.onUpdateStateChanged();
        assertEquals(View.GONE, button.getVisibility());
    }

    @Test
    public void summaryAppearsOnceAfterAnUpdateAndNotOnANewInstall() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        PackageInfo info = packageManager(context)
                .getInternalMutablePackageInfo(context.getPackageName());
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        SharedPreferences prefs = context.getSharedPreferences(WhatsNew.PREFS, Context.MODE_PRIVATE);

        info.firstInstallTime = 1000;
        info.lastUpdateTime = 1000;
        assertFalse(WhatsNew.maybeShow(activity));

        prefs.edit().clear().commit();
        info.lastUpdateTime = 100_000_000L;
        assertTrue(WhatsNew.maybeShow(activity));
        assertFalse(WhatsNew.maybeShow(activity));
    }
}
