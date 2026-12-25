package com.limelight.lunimbo.ui;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import com.google.gson.Gson;
import com.limelight.AppView;
import com.limelight.Game;
import com.limelight.LimeLog;
import com.limelight.PosterContentProvider;
import com.limelight.R;
import com.limelight.ShortcutTrampoline;
import com.limelight.grid.assets.DiskAssetLoader;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;
import com.limelight.lunimbo.setup.DeviceClass;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * "Seguir jugando": puts the most recently played games on the TV home screen so
 * they can be started again with one click of the remote.
 *
 * - Google TV / Android TV (8.0+): an entry in the system "Watch Next" /
 *   "Continue watching" row (on top of Moonlight's own per-PC preview channel).
 * - Fire TV (Fire OS 7/8): Fire OS does not have the Watch Next row for apps
 *   outside the Amazon catalogue, so we use its recommendations API instead:
 *   one recommendation notification per game, which Fire OS shows in the
 *   home screen rows instead of the notification list.
 *
 * Everything here is best-effort: launchers that do not support it just ignore
 * the data, and any failure is logged and swallowed.
 */
public final class HomeScreenGames {

    public static final String PREF_STRING = "checkbox_home_continue_playing";
    public static final boolean DEFAULT_ENABLED = true;

    /** How many recent games we keep on the home screen. */
    static final int MAX_RECENTS = 5;

    private static final String RECENTS_PREF = "diana_home_recents";
    private static final String FIRE_CHANNEL_ID = "diana_recent_games";
    private static final String FIRE_NOTIFICATION_TAG = "diana_recent_game";

    // TvContract constants that are not public on every API level we compile for
    private static final int TYPE_GAME = 12;
    private static final int ASPECT_RATIO_MOVIE_POSTER = 5;

    // Amazon recommendation extras (Fire TV)
    private static final String AMZ_DISPLAY_NAME = "com.amazon.extra.DISPLAY_NAME";
    private static final String AMZ_RANK = "com.amazon.extra.RANK";
    private static final String AMZ_LAST_WATCHED = "com.amazon.extra.LAST_WATCHED_DATETIME";
    private static final String AMZ_LONG_DESCRIPTION = "com.amazon.extra.LONG_DESCRIPTION";
    private static final String AMZ_CAPTION = "com.amazon.extra.CONTENT_CAPTION_AVAILABILITY";

    // Android recommendation extras (what androidx ContentRecommendation writes)
    private static final String EXTRA_CONTENT_TYPE = "android.contentType";
    private static final String CONTENT_TYPE_GAME = "android.contentType.game";
    private static final String EXTRA_CONTENT_MATURITY = "android.contentMaturity";
    private static final String CONTENT_MATURITY_ALL = "android.contentMaturity.all";
    private static final String EXTRA_CONTENT_STATUS = "android.contentStatus";
    private static final int CONTENT_STATUS_READY = 1;

    /** What we remember about a recently played game. */
    static final class Recent {
        String pcName;
        String pcUuid;
        String appName;
        String appUuid;
        int appId;
        boolean hdr;
        long playedAt;

        String key() {
            return pcUuid + ":" + appId;
        }
    }

    private HomeScreenGames() {}

    public static boolean isEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(PREF_STRING, DEFAULT_ENABLED);
    }

    /** True if this device has a home screen we know how to fill. */
    public static boolean isSupported(Context context) {
        if (DeviceClass.isFireTv(context)) {
            return true;
        }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    private static boolean useFireTvRecommendations(Context context) {
        // Fire OS 7 and 8 (Android 9 and 11) only have the notification-based API.
        // Amazon documents preview channels for its Android 14 based releases,
        // and those are already covered by Moonlight's preview channel.
        return DeviceClass.isFireTv(context) && Build.VERSION.SDK_INT < 34;
    }

    private static boolean useWatchNext(Context context) {
        return !DeviceClass.isFireTv(context) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    /**
     * Called when a game starts streaming. Does disk and content provider work,
     * so it runs on its own thread.
     */
    public static void reportGamePlayed(Context context, ComputerDetails computer, NvApp app) {
        if (computer == null || computer.uuid == null || app == null) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        final Recent recent = new Recent();
        recent.pcName = computer.name;
        recent.pcUuid = computer.uuid;
        recent.appName = app.getAppName();
        recent.appUuid = app.getAppUUID();
        recent.appId = app.getAppId();
        recent.hdr = app.isHdrSupported();
        recent.playedAt = System.currentTimeMillis();

        new Thread(() -> {
            try {
                if (!isSupported(appContext)) {
                    return;
                }
                if (!isEnabled(appContext)) {
                    clearAll(appContext);
                    return;
                }
                List<Recent> recents = addRecent(appContext, recent);
                if (useFireTvRecommendations(appContext)) {
                    postAllFireTv(appContext, recents);
                }
                else if (useWatchNext(appContext)) {
                    upsertWatchNext(appContext, recent);
                    pruneWatchNext(appContext, recents);
                }
            } catch (Throwable t) {
                LimeLog.warning("HomeScreenGames: could not update the home screen: " + t);
            }
        }, "HomeScreenGames").start();
    }

    /** Fire TV clears recommendations on reboot: put them back. */
    public static void restoreAfterBoot(Context context) {
        try {
            if (!useFireTvRecommendations(context) || !isEnabled(context)) {
                return;
            }
            postAllFireTv(context, loadRecents(context));
        } catch (Throwable t) {
            LimeLog.warning("HomeScreenGames: restore after boot failed: " + t);
        }
    }

    /** A game was hidden or deleted: take it off the home screen. */
    public static void removeGame(Context context, ComputerDetails computer, NvApp app) {
        if (computer == null || computer.uuid == null || app == null) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        final String key = computer.uuid + ":" + app.getAppId();
        new Thread(() -> removeMatching(appContext, key), "HomeScreenGames").start();
    }

    /** A PC was removed: take all of its games off the home screen. */
    public static void removeComputer(Context context, ComputerDetails computer) {
        if (computer == null || computer.uuid == null) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        final String prefix = computer.uuid + ":";
        new Thread(() -> removeMatching(appContext, prefix), "HomeScreenGames").start();
    }

    private static synchronized void removeMatching(Context context, String keyPrefix) {
        try {
            List<Recent> recents = loadRecents(context);
            Iterator<Recent> it = recents.iterator();
            while (it.hasNext()) {
                Recent r = it.next();
                if (r.key().equals(keyPrefix) || (keyPrefix.endsWith(":") && r.key().startsWith(keyPrefix))) {
                    it.remove();
                    removeFromHomeScreen(context, r);
                }
            }
            saveRecents(context, recents);
        } catch (Throwable t) {
            LimeLog.warning("HomeScreenGames: remove failed: " + t);
        }
    }

    /** The option was switched off: remove everything we put on the home screen. */
    public static synchronized void clearAll(Context context) {
        try {
            List<Recent> recents = loadRecents(context);
            for (Recent r : recents) {
                removeFromHomeScreen(context, r);
            }
            saveRecents(context, new ArrayList<>());
            if (useWatchNext(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Also anything left over from an older list
                context.getContentResolver().delete(TvContract.WatchNextPrograms.CONTENT_URI, null, null);
            }
        } catch (Throwable t) {
            LimeLog.warning("HomeScreenGames: clear failed: " + t);
        }
    }

    private static void removeFromHomeScreen(Context context, Recent r) {
        if (useFireTvRecommendations(context)) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(FIRE_NOTIFICATION_TAG, notificationId(r));
            }
        }
        else if (useWatchNext(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Long id = findWatchNextId(context, r.key());
            if (id != null) {
                context.getContentResolver().delete(TvContract.buildWatchNextProgramUri(id), null, null);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Recents list (kept in SharedPreferences, newest first)
    // ---------------------------------------------------------------------

    static List<Recent> loadRecents(Context context) {
        String json = PreferenceManager.getDefaultSharedPreferences(context).getString(RECENTS_PREF, null);
        if (json == null) {
            return new ArrayList<>();
        }
        try {
            Recent[] list = new Gson().fromJson(json, Recent[].class);
            return list != null ? new ArrayList<>(Arrays.asList(list)) : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static void saveRecents(Context context, List<Recent> recents) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().putString(RECENTS_PREF, new Gson().toJson(recents)).apply();
    }

    /**
     * Puts the game first in the list. Games that fall off the end are also
     * removed from the home screen.
     */
    static List<Recent> mergeRecent(List<Recent> recents, Recent recent, List<Recent> droppedOut) {
        List<Recent> result = new ArrayList<>();
        result.add(recent);
        for (Recent r : recents) {
            if (r.key().equals(recent.key())) {
                continue;
            }
            if (result.size() < MAX_RECENTS) {
                result.add(r);
            }
            else if (droppedOut != null) {
                droppedOut.add(r);
            }
        }
        return result;
    }

    /** Same as {@link #clearAll(Context)}, off the calling thread. */
    public static void clearAllAsync(Context context) {
        final Context appContext = context.getApplicationContext();
        new Thread(() -> clearAll(appContext), "HomeScreenGames").start();
    }

    private static synchronized List<Recent> addRecent(Context context, Recent recent) {
        List<Recent> dropped = new ArrayList<>();
        List<Recent> recents = mergeRecent(loadRecents(context), recent, dropped);
        saveRecents(context, recents);
        for (Recent r : dropped) {
            removeFromHomeScreen(context, r);
        }
        return recents;
    }

    private static Intent createLaunchIntent(Context context, Recent r) {
        // Same extras as ServerHelper.createAppShortcutIntent(), but without needing an Activity
        Intent i = new Intent(context, ShortcutTrampoline.class);
        i.putExtra(AppView.NAME_EXTRA, r.pcName);
        i.putExtra(AppView.UUID_EXTRA, r.pcUuid);
        i.putExtra(Game.EXTRA_APP_NAME, r.appName);
        i.putExtra(Game.EXTRA_APP_UUID, r.appUuid);
        i.putExtra(Game.EXTRA_APP_ID, "" + r.appId);
        i.putExtra(Game.EXTRA_APP_HDR, r.hdr);
        i.setAction(Intent.ACTION_DEFAULT);
        return i;
    }

    // ---------------------------------------------------------------------
    // Google TV / Android TV: Watch Next
    // ---------------------------------------------------------------------

    @TargetApi(Build.VERSION_CODES.O)
    private static void upsertWatchNext(Context context, Recent r) {
        ContentValues values = new ContentValues();
        values.put(TvContract.WatchNextPrograms.COLUMN_TYPE, TYPE_GAME);
        values.put(TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE,
                TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE);
        values.put(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS, r.playedAt);
        values.put(TvContract.WatchNextPrograms.COLUMN_TITLE, r.appName);
        values.put(TvContract.WatchNextPrograms.COLUMN_SHORT_DESCRIPTION,
                context.getString(R.string.home_continue_playing_description, r.pcName));
        values.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, ASPECT_RATIO_MOVIE_POSTER);
        values.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI,
                PosterContentProvider.createBoxArtUri(r.pcUuid, "" + r.appId).toString());
        values.put(TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
                createLaunchIntent(context, r).toUri(Intent.URI_INTENT_SCHEME));
        values.put(TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, r.key());

        Long id = findWatchNextId(context, r.key());
        if (id != null) {
            context.getContentResolver().update(TvContract.buildWatchNextProgramUri(id), values, null, null);
            return;
        }
        try {
            Uri uri = context.getContentResolver().insert(TvContract.WatchNextPrograms.CONTENT_URI, values);
            LimeLog.info("HomeScreenGames: Watch Next entry " + (uri != null ? ContentUris.parseId(uri) : "not") + " added");
        } catch (IllegalArgumentException e) {
            // Launchers that claim Leanback support without implementing Watch Next
            LimeLog.warning("HomeScreenGames: Watch Next not available: " + e);
        }
    }

    /** Keeps Watch Next to the games still in our recents list. */
    @TargetApi(Build.VERSION_CODES.O)
    private static void pruneWatchNext(Context context, List<Recent> recents) {
        List<String> keep = new ArrayList<>();
        for (Recent r : recents) {
            keep.add(r.key());
        }
        try (Cursor cursor = context.getContentResolver().query(
                TvContract.WatchNextPrograms.CONTENT_URI,
                new String[] {TvContract.WatchNextPrograms._ID, TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID},
                null, null, null)) {
            if (cursor == null) {
                return;
            }
            while (cursor.moveToNext()) {
                String providerId = cursor.getString(1);
                if (providerId == null || !keep.contains(providerId)) {
                    context.getContentResolver().delete(
                            TvContract.buildWatchNextProgramUri(cursor.getLong(0)), null, null);
                }
            }
        }
    }

    /**
     * Returns our Watch Next row for this game. If the user removed it from the
     * home screen (browsable = 0), we delete it so it can be added again fresh.
     */
    @TargetApi(Build.VERSION_CODES.O)
    private static Long findWatchNextId(Context context, String key) {
        try (Cursor cursor = context.getContentResolver().query(
                TvContract.WatchNextPrograms.CONTENT_URI,
                new String[] {TvContract.WatchNextPrograms._ID,
                        TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID,
                        TvContract.WatchNextPrograms.COLUMN_BROWSABLE},
                null, null, null)) {
            if (cursor == null) {
                return null;
            }
            while (cursor.moveToNext()) {
                if (key.equals(cursor.getString(1))) {
                    long id = cursor.getLong(0);
                    if (cursor.getInt(2) != 0) {
                        return id;
                    }
                    context.getContentResolver().delete(TvContract.buildWatchNextProgramUri(id), null, null);
                }
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Fire TV: recommendations
    // ---------------------------------------------------------------------

    private static int notificationId(Recent r) {
        return r.key().hashCode();
    }

    private static void ensureFireChannel(Context context, NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(FIRE_CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(FIRE_CHANNEL_ID,
                    context.getString(R.string.home_continue_playing_channel),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }
    }

    private static void postAllFireTv(Context context, List<Recent> recents) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        ensureFireChannel(context, nm);
        // Newest gets rank 0 so Fire OS puts it first
        for (int rank = 0; rank < recents.size(); rank++) {
            Recent r = recents.get(rank);
            Bitmap image = buildFireTvImage(context, r);
            try {
                nm.notify(FIRE_NOTIFICATION_TAG, notificationId(r), buildFireTvNotification(context, r, rank, image));
            } finally {
                if (image != null) {
                    image.recycle();
                }
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static Notification buildFireTvNotification(Context context, Recent r, int rank, Bitmap image) {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, FIRE_CHANNEL_ID);
        }
        else {
            builder = new Notification.Builder(context);
        }

        Intent launch = createLaunchIntent(context, r);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pending = PendingIntent.getActivity(context, notificationId(r), launch, flags);

        String description = context.getString(R.string.home_continue_playing_description, r.pcName);

        Bundle extras = new Bundle();
        extras.putStringArray(EXTRA_CONTENT_TYPE, new String[] {CONTENT_TYPE_GAME});
        extras.putString(EXTRA_CONTENT_MATURITY, CONTENT_MATURITY_ALL);
        extras.putInt(EXTRA_CONTENT_STATUS, CONTENT_STATUS_READY);
        extras.putString(AMZ_DISPLAY_NAME, truncate(appLabel(context), 15));
        extras.putInt(AMZ_RANK, rank);
        extras.putLong(AMZ_LAST_WATCHED, r.playedAt);
        extras.putString(AMZ_LONG_DESCRIPTION, description);
        extras.putInt(AMZ_CAPTION, 0);

        builder.setCategory(Notification.CATEGORY_RECOMMENDATION)
                .setContentTitle(r.appName)
                .setContentText(description)
                .setContentInfo(appLabel(context))
                .setSmallIcon(R.drawable.app_icon)
                .setContentIntent(pending)
                .setAutoCancel(false)
                .setLocalOnly(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setSortKey(String.format("%02d", rank))
                .setGroup(FIRE_CHANNEL_ID)
                .addExtras(extras);
        if (image != null) {
            builder.setLargeIcon(image);
        }
        return builder.build();
    }

    private static String appLabel(Context context) {
        return context.getApplicationInfo().loadLabel(context.getPackageManager()).toString();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    /**
     * Fire TV wants a 16:9 picture with the title in it. We draw the box art on
     * the left and the game name on the right.
     */
    static Bitmap buildFireTvImage(Context context, Recent r) {
        final int w = 640, h = 360;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);

        Paint bg = new Paint();
        bg.setShader(new LinearGradient(0, 0, w, h,
                Color.rgb(0x1E, 0x14, 0x38), Color.rgb(0x0B, 0x08, 0x16), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, bg);

        int textLeft = 32;
        Bitmap boxArt = loadBoxArt(context, r);
        if (boxArt != null) {
            int artH = h - 48;
            int artW = Math.round(artH * (boxArt.getWidth() / (float) boxArt.getHeight()));
            artW = Math.min(artW, w / 2);
            RectF dst = new RectF(24, 24, 24 + artW, 24 + artH);
            canvas.drawBitmap(boxArt, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
            boxArt.recycle();
            textLeft = 24 + artW + 28;
        }

        // Violet accent bar, Diana's focus colour
        Paint accent = new Paint();
        accent.setColor(Color.rgb(0x9B, 0x5C, 0xFF));
        canvas.drawRect(textLeft, 96, textLeft + 56, 102, accent);

        TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(Color.WHITE);
        title.setTextSize(40);
        title.setFakeBoldText(true);
        int textWidth = w - textLeft - 28;
        StaticLayout titleLayout = new StaticLayout(
                TextUtils.ellipsize(r.appName, title, textWidth * 3f, TextUtils.TruncateAt.END),
                title, textWidth, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0f, false);
        canvas.save();
        canvas.translate(textLeft, 120);
        titleLayout.draw(canvas);
        canvas.restore();

        TextPaint sub = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        sub.setColor(Color.rgb(0xC9, 0xB8, 0xFF));
        sub.setTextSize(26);
        String subText = TextUtils.ellipsize(
                context.getString(R.string.home_continue_playing_description, r.pcName),
                sub, textWidth, TextUtils.TruncateAt.END).toString();
        canvas.drawText(subText, textLeft, 120 + titleLayout.getHeight() + 40, sub);

        return out;
    }

    private static Bitmap loadBoxArt(Context context, Recent r) {
        try {
            File file = new DiskAssetLoader(context).getFile(r.pcUuid, r.appId);
            if (!file.exists()) {
                return null;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            int sample = 1;
            while (opts.outHeight / (sample * 2) >= 312) {
                sample *= 2;
            }
            opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }
}
