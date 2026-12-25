package com.limelight.lunimbo.setup;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;

import java.util.List;

/**
 * Finds out whether the system file picker is a real one. Android TV ships a placeholder
 * (com.android.tv.frameworkpackagestubs) that answers the picker intents, shows "You don't have
 * an app that can do this" and returns "cancelled", so ActivityNotFoundException never comes.
 */
public class FilePicker {
    // The placeholder closes itself at once. Nobody opens a picker and cancels it this fast
    private static final long INSTANT_CANCEL_MS = 1000;

    /**
     * Points the intent at a real picker if the placeholder would win over it (it has a higher
     * priority). Returns false if the placeholder is all there is. With no picker at all it
     * returns true: startActivity will throw ActivityNotFoundException as usual.
     */
    public static boolean prepare(Context context, Intent intent) {
        List<ResolveInfo> handlers = context.getPackageManager().queryIntentActivities(intent, 0);
        if (handlers.isEmpty() || !isPlaceholder(handlers.get(0).activityInfo)) {
            return true;
        }
        ActivityInfo real = firstReal(handlers);
        if (real == null) {
            return false;
        }
        intent.setClassName(real.packageName, real.name);
        return true;
    }

    static ActivityInfo firstReal(List<ResolveInfo> handlers) {
        for (ResolveInfo handler : handlers) {
            if (handler.activityInfo.exported && !isPlaceholder(handler.activityInfo)) {
                return handler.activityInfo;
            }
        }
        return null;
    }

    static boolean isPlaceholder(ActivityInfo activity) {
        // com.android.tv.frameworkpackagestubs on TVs, com.android.frameworkpackagestubs elsewhere
        return activity.packageName.endsWith(".frameworkpackagestubs");
    }

    /** For placeholders under another name: the picker came back cancelled before anyone could use it. */
    public static boolean cancelledInstantly(long openedAtMs, long nowMs) {
        return openedAtMs > 0 && nowMs - openedAtMs < INSTANT_CANCEL_MS;
    }
}
