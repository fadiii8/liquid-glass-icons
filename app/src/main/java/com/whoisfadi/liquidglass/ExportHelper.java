package com.whoisfadi.liquidglass;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Writes rendered icons to the gallery (or an app folder on older Android). */
public final class ExportHelper {

    private ExportHelper() {
    }

    public static String fileName(String pkg) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < pkg.length(); i++) {
            char c = pkg.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                builder.append(c);
            } else {
                builder.append('_');
            }
        }
        builder.append(".png");
        return builder.toString();
    }

    public static Uri savePng(Context context, Bitmap bitmap, String name) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = context.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/LiquidGlass");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("MediaStore rejected the image");
            }
            OutputStream stream = resolver.openOutputStream(uri);
            if (stream == null) {
                throw new IOException("Could not open " + uri);
            }
            try {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            } finally {
                stream.close();
            }

            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, done, null, null);
            return uri;
        }

        File dir = new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "LiquidGlass");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Could not create " + dir);
        }
        File file = new File(dir, name);
        FileOutputStream stream = new FileOutputStream(file);
        try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } finally {
            stream.close();
        }
        MediaScannerConnection.scanFile(
                context,
                new String[]{file.getAbsolutePath()},
                new String[]{"image/png"},
                null);
        return Uri.fromFile(file);
    }

    public static Uri saveToCache(Context context, Bitmap bitmap, String name) throws IOException {
        File dir = new File(context.getCacheDir(), "share");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Could not create the share folder");
        }
        File file = new File(dir, name);
        FileOutputStream stream = new FileOutputStream(file);
        try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } finally {
            stream.close();
        }
        return FileProvider.getUriForFile(
                context,
                context.getPackageName() + ".fileprovider",
                file);
    }
}
