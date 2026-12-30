package com.limelight.utils;

import java.util.ArrayList;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.Button;

import com.limelight.R;
import com.limelight.lunimbo.net.ConnectHelpDialog;
import com.limelight.lunimbo.ui.TvFocus;

public class Dialog implements Runnable {
    private final String title;
    private final CharSequence message;
    private final Activity activity;
    private final Runnable runOnDismiss;
    // What Help does, when it isn't the web page. It has to run runOnDismiss itself.
    private Runnable help;
    // The pairing PIN: it only hides, and there is no Help to press and lose it
    private boolean pin;

    private AlertDialog alert;

    private static final ArrayList<Dialog> rundownDialogs = new ArrayList<>();

    private Dialog(Activity activity, String title, CharSequence message, Runnable runOnDismiss)
    {
        this.activity = activity;
        this.title = title;
        this.message = message;
        this.runOnDismiss = runOnDismiss;
    }

    public static void closeDialogs()
    {
        synchronized (rundownDialogs) {
            for (Dialog d : rundownDialogs) {
                if (d.alert.isShowing()) {
                    d.alert.dismiss();
                }
            }

            rundownDialogs.clear();
        }
        ConnectHelpDialog.closeAll();
    }

    public static void displayDialog(final Activity activity, String title, String message, final boolean endAfterDismiss)
    {
        activity.runOnUiThread(new Dialog(activity, title, message, new Runnable() {
            @Override
            public void run() {
                if (endAfterDismiss) {
                    activity.finish();
                }
            }
        }));
    }

    public static void displayDialog(Activity activity, String title, String message, Runnable runOnDismiss)
    {
        activity.runOnUiThread(new Dialog(activity, title, message, runOnDismiss));
    }

    /** The PIN stays valid when it is hidden: onHide says so. */
    public static void displayPinDialog(Activity activity, String title, CharSequence message, Runnable onHide)
    {
        Dialog dialog = new Dialog(activity, title, message, onHide);
        dialog.pin = true;
        activity.runOnUiThread(dialog);
    }

    /** A failed connection: Help looks for the cause with that PC, instead of opening the web page. */
    public static void displayConnectionDialog(final Activity activity, String title, String message,
                                               String host, int port, final boolean endAfterDismiss)
    {
        Runnable end = () -> {
            if (endAfterDismiss) {
                activity.finish();
            }
        };
        Dialog dialog = new Dialog(activity, title, message, end);
        dialog.help = () -> ConnectHelpDialog.start(activity, host, port, end);
        activity.runOnUiThread(dialog);
    }

    @Override
    public void run() {
        // If we're dying, don't bother creating a dialog
        if (activity.isFinishing())
            return;

        alert = new AlertDialog.Builder(activity).create();

        alert.setTitle(title);
        alert.setMessage(message);
        alert.setCancelable(false);
        alert.setCanceledOnTouchOutside(false);
 
        alert.setButton(AlertDialog.BUTTON_POSITIVE, activity.getResources().getText(pin ? R.string.pair_hide : android.R.string.ok), new DialogInterface.OnClickListener() {
              public void onClick(DialogInterface dialog, int which) {
                  synchronized (rundownDialogs) {
                      rundownDialogs.remove(Dialog.this);
                      alert.dismiss();
                  }

                  runOnDismiss.run();
              }
        });
        if (!pin) alert.setButton(AlertDialog.BUTTON_NEUTRAL, activity.getResources().getText(R.string.help), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                synchronized (rundownDialogs) {
                    rundownDialogs.remove(Dialog.this);
                    alert.dismiss();
                }

                if (help != null) {
                    help.run();
                    return;
                }

                runOnDismiss.run();

                HelpLauncher.launchTroubleshooting(activity);
            }
        });
        alert.setOnShowListener(new DialogInterface.OnShowListener(){

            @Override
            public void onShow(DialogInterface dialog) {
                // Set focus to the OK button by default
                Button button = alert.getButton(AlertDialog.BUTTON_POSITIVE);
                button.setFocusable(true);
                button.setFocusableInTouchMode(true);
                button.requestFocus();
            }
        });

        synchronized (rundownDialogs) {
            rundownDialogs.add(this);
            alert.show();
            TvFocus.style(alert);
        }
    }

}
