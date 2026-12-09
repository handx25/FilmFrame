package cn.whiteframe.album;

import android.graphics.Bitmap;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/** Counts the bytes from the real JPEG encoder without retaining a JPEG buffer. */
public final class JpegSizeEstimator {
    private JpegSizeEstimator() { }
    public static long measure(Bitmap bitmap,int quality) throws IOException {
        Counter counter=new Counter();
        if(!bitmap.compress(Bitmap.CompressFormat.JPEG,quality,counter))throw new IOException("无法计算 JPG 大小");
        return counter.bytes;
    }
    public static String format(long bytes) {
        if(bytes<1024)return bytes+" B";
        if(bytes<1024L*1024)return String.format(Locale.ROOT,"%.0f KB",bytes/1024.0);
        return String.format(Locale.ROOT,"%.1f MB",bytes/(1024.0*1024));
    }
    private static final class Counter extends OutputStream {
        long bytes;
        @Override public void write(int value){bytes++;}
        @Override public void write(byte[] data,int offset,int length){bytes+=length;}
    }
}
