package com.limelight.utils;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.os.Process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.limelight.LimeLog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Hands this app's data (files/, databases/, shared_prefs/) as a zip to Diana under its new
 * package name, see {@link PackageMigration}. Only apps signed with our own key get it: anything
 * else is refused, because the data holds the client certificate that the PCs trust.
 */
public class MigrationProvider extends ContentProvider {
    public static final String AUTHORITY_SUFFIX = ".migration";
    public static final String PATH_BUNDLE = "bundle";

    private static final String[] DIRS = {"files", "databases", "shared_prefs"};

    public static boolean isExportedPath(String name) {
        if (name.contains("..")) {
            return false;
        }
        for (String dir : DIRS) {
            if (name.startsWith(dir + "/")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Nullable
    @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) throws FileNotFoundException {
        if (!PATH_BUNDLE.equals(uri.getLastPathSegment()) || !"r".equals(mode)) {
            throw new FileNotFoundException(uri.toString());
        }
        int caller = Binder.getCallingUid();
        if (caller != Process.myUid() && getContext().getPackageManager()
                .checkSignatures(caller, Process.myUid()) != PackageManager.SIGNATURE_MATCH) {
            LimeLog.warning("MigrationProvider: refused uid " + caller + " (different signing key)");
            throw new SecurityException("Different signing key");
        }
        final File dataDir = new File(getContext().getApplicationInfo().dataDir);
        final ParcelFileDescriptor[] pipe;
        try {
            pipe = ParcelFileDescriptor.createPipe();
        } catch (Exception e) {
            throw new FileNotFoundException(e.toString());
        }
        new Thread(() -> {
            try (OutputStream raw = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]);
                 ZipOutputStream zip = new ZipOutputStream(raw)) {
                for (String dir : DIRS) {
                    addDir(zip, new File(dataDir, dir), dir);
                }
            } catch (Exception e) {
                LimeLog.warning("MigrationProvider: export failed: " + e);
            }
        }, "MigrationExport").start();
        return pipe[0];
    }

    private static void addDir(ZipOutputStream zip, File dir, String prefix) throws Exception {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        byte[] buf = new byte[32 * 1024];
        for (File f : children) {
            String name = prefix + "/" + f.getName();
            if (f.isDirectory()) {
                addDir(zip, f, name);
                continue;
            }
            zip.putNextEntry(new ZipEntry(name));
            try (InputStream in = new FileInputStream(f)) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    zip.write(buf, 0, n);
                }
            }
            zip.closeEntry();
        }
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                        @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        return null;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return "application/zip";
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection,
                      @Nullable String[] selectionArgs) {
        return 0;
    }
}
