package com.limelight.preferences;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;

import com.limelight.lunimbo.update.UpdateChecker;

/** "Check for updates" entry: looks for a newer Diana now and offers to install it in place. */
public class CheckUpdatePreference extends Preference {
    public CheckUpdatePreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public CheckUpdatePreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public CheckUpdatePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public CheckUpdatePreference(@NonNull Context context) {
        super(context);
    }

    @Override
    protected void onClick() {
        Context context = getContext();
        while (context instanceof ContextWrapper && !(context instanceof Activity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (context instanceof Activity) {
            UpdateChecker.checkNow((Activity) context);
        }
    }
}
