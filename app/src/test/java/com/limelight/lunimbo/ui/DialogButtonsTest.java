package com.limelight.lunimbo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
import android.widget.Button;

import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

/** With real text sizes: the buttons of the update notice were cut at the bottom on a Poco X6 Pro. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class DialogButtonsTest {
    private static AlertDialog show(boolean styled) {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class);
        Activity activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            text.append("Una línea larga de novedades para llenar la pantalla entera. ");
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_testing_title)
                .setMessage(text)
                .setPositiveButton(R.string.updater_update_now, null)
                .setNeutralButton(R.string.update_available_skip, null)
                .setNegativeButton(R.string.update_available_later, null)
                .create();
        dialog.show();
        if (styled) {
            TvFocus.style(dialog);
        }
        Shadow.<ShadowLooper>extract(Looper.getMainLooper()).idle();
        return dialog;
    }

    /** Like the preview of the report: its own view instead of a message. */
    private static AlertDialog showReport() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class);
        Activity activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        android.widget.TextView text = new android.widget.TextView(activity);
        text.setText(new String(new char[80]).replace("\0", "- Una línea del informe\n"));
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(text);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.title_device_report)
                .setView(scroll)
                .setPositiveButton(R.string.report_upload, null)
                .setNeutralButton(R.string.report_qr_offline, null)
                .setNegativeButton(R.string.report_more, null)
                .create();
        dialog.show();
        TvFocus.style(dialog);
        Shadow.<ShadowLooper>extract(Looper.getMainLooper()).idle();
        return dialog;
    }

    /** Seen on a Fire TV: the last button, "QR without internet", was cut. */
    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    public void norInTheReportOnATv() {
        AlertDialog dialog = showReport();
        assertEquals("", cut(dialog));
        for (int which : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button b = dialog.getButton(which);
            assertTrue(b.getText() + ": " + b.getLayout().getHeight() + " in " + b.getHeight() + ", " + b.getLineCount() + " lines",
                    b.getLayout().getHeight() + b.getPaddingTop() + b.getPaddingBottom() <= b.getHeight());
        }
    }

    private static String cut(AlertDialog dialog) {
        StringBuilder cut = new StringBuilder();
        for (int which : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button b = dialog.getButton(which);
            assertTrue(b.getHeight() > 0);
            Rect visible = new Rect();
            if (!b.getLocalVisibleRect(visible) || visible.height() < b.getHeight()) {
                cut.append(b.getText()).append(' ').append(visible.height()).append('/').append(b.getHeight()).append("; ");
            }
        }
        return cut.toString();
    }

    private static void textIsLeft(AlertDialog dialog) {
        View message = dialog.findViewById(android.R.id.message);
        Rect visible = new Rect();
        assertTrue(message.getLocalVisibleRect(visible));
        assertTrue("only " + visible.height(), visible.height() > 40 * message.getResources().getDisplayMetrics().density);
    }

    @Test
    @Config(qualifiers = "es-w393dp-h851dp-xxhdpi")
    public void stackedButtonsAreNotCutOnAPhone() {
        // What Android does on its own, so that the check below means something
        assertNotEquals("", cut(show(false)));
        AlertDialog dialog = show(true);
        assertEquals("", cut(dialog));
        textIsLeft(dialog);
    }

    @Test
    @Config(qualifiers = "es-w393dp-h851dp-xxhdpi", fontScale = 1.3f)
    public void norWithLargeText() {
        AlertDialog dialog = show(true);
        assertEquals("", cut(dialog));
        textIsLeft(dialog);
    }

    @Test
    @Config(qualifiers = "es-w851dp-h393dp-land-xxhdpi")
    public void norOnAPhoneOnItsSide() {
        AlertDialog dialog = show(true);
        assertEquals("", cut(dialog));
        textIsLeft(dialog);
    }

    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    public void norOnATv() {
        AlertDialog dialog = show(true);
        assertEquals("", cut(dialog));
        textIsLeft(dialog);
    }
}
