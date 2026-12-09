package cn.whiteframe.album;

import android.content.*;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;

public final class GalleryWriter {
    public static void save(Context context, Bitmap image, String name) throws IOException {
        save(context, image, name, 95);
    }
    public static void save(Context context, Bitmap image, String name, int quality) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver resolver = context.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FilmFrame");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("相册无法创建图片");
            try {
                try (OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null || !image.compress(Bitmap.CompressFormat.JPEG, quality, out)) throw new IOException("图片写入失败");
                }
                values.clear();
                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                if (resolver.update(uri, values, null, null) < 1) throw new IOException("相册保存失败");
            } catch (IOException | RuntimeException failure) {
                try { resolver.delete(uri, null, null); } catch (RuntimeException ignored) { }
                throw failure;
            }
        } else {
            File folder = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "FilmFrame");
            if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("无法创建相册文件夹");
            File file = new File(folder, name);
            try (OutputStream out = new FileOutputStream(file)) {
                if (!image.compress(Bitmap.CompressFormat.JPEG, quality, out)) throw new IOException("图片写入失败");
            } catch (IOException | RuntimeException failure) {
                file.delete();
                throw failure;
            }
            MediaScannerConnection.scanFile(context, new String[]{file.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
        }
    }
}
