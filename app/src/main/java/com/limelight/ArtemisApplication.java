package com.limelight;

import android.app.Application;
import android.widget.Toast;

import com.limelight.profiles.ProfilesManager;

public class ArtemisApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Keeps the last crash for Settings > Send a report > Bug report
        com.limelight.lunimbo.stats.CrashLog.install(this);
        // Before anything opens settings or the PC list: bring them over from the old package
        com.limelight.lunimbo.update.PackageMigration.importFromLegacyIfNeeded(this);
        ProfilesManager profilesManager = ProfilesManager.getInstance();
        if (!profilesManager.load(this)) {
            Toast.makeText(this, R.string.profile_manager_failed_to_load, Toast.LENGTH_LONG).show();
        }
    }
}