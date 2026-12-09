package cn.whiteframe.album;

import android.content.ContentResolver;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.*;

public final class FrameRenderer {
    public static Bitmap decode(ContentResolver resolver, Uri uri, int maxDimension) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) { BitmapFactory.decodeStream(in, null, opts); }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) throw new IOException("无法读取该图片格式");
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / (opts.inSampleSize * 2) >= maxDimension) opts.inSampleSize *= 2;
        int sampledLongest = (int) Math.ceil(Math.max(opts.outWidth, opts.outHeight) / (double) opts.inSampleSize);
        if (sampledLongest > maxDimension) {
            opts.inScaled = true;
            opts.inDensity = sampledLongest;
            opts.inTargetDensity = maxDimension;
        }
        opts.inJustDecodeBounds = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap image;
        try (InputStream in = resolver.openInputStream(uri)) { image = BitmapFactory.decodeStream(in, null, opts); }
        if (image == null) throw new IOException("图片已移动或格式不受支持");
        int orientation = 1;
        try (InputStream in = resolver.openInputStream(uri)) {
            orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        } catch (IOException | RuntimeException ignored) { }
        Matrix matrix = new Matrix();
        switch (orientation) {
            case 2: matrix.setScale(-1, 1); break;
            case 3: matrix.setRotate(180); break;
            case 4: matrix.setScale(1, -1); break;
            case 5: matrix.setRotate(90); matrix.postScale(-1, 1); break;
            case 6: matrix.setRotate(90); break;
            case 7: matrix.setRotate(-90); matrix.postScale(-1, 1); break;
            case 8: matrix.setRotate(-90); break;
        }
        if (!matrix.isIdentity()) {
            Bitmap rotated = Bitmap.createBitmap(image, 0, 0, image.getWidth(), image.getHeight(), matrix, true);
            if (rotated != image) image.recycle();
            image = rotated;
        }
        // Keep a strict upper bound even for unusually large panoramas.
        if (Math.max(image.getWidth(), image.getHeight()) > maxDimension) {
            float scale = (float) maxDimension / Math.max(image.getWidth(), image.getHeight());
            Bitmap small = Bitmap.createScaledBitmap(image, Math.max(1, Math.round(image.getWidth()*scale)), Math.max(1, Math.round(image.getHeight()*scale)), true);
            if (small != image) image.recycle();
            image = small;
        }
        return image;
    }

    public static Bitmap render(Bitmap source, int margin, int border) {
        return render(source, margin, border, 1080);
    }
    public static Bitmap render(Bitmap source, int margin, int border, int outputSize) {
        return render(source,new FrameGeometry(source.getWidth(), source.getHeight(), margin, border, outputSize));
    }
    public static Bitmap render(Bitmap source,double marginPercent,double borderPercent,int width,int height) {
        return render(source,new FrameGeometry(source.getWidth(),source.getHeight(),marginPercent,borderPercent,width,height));
    }
    public static Bitmap render(Bitmap source,double marginPercent,double borderPercent,int width,int height,int backgroundMode) {
        return render(source,new FrameGeometry(source.getWidth(),source.getHeight(),marginPercent,borderPercent,width,height),backgroundMode);
    }
    public static Bitmap render(Bitmap source,double marginPercent,double borderPercent,int width,int height,int backgroundMode,int borderColor) {
        return render(source,new FrameGeometry(source.getWidth(),source.getHeight(),marginPercent,borderPercent,width,height),backgroundMode,borderColor);
    }
    public static Bitmap render(Bitmap source,double marginPercent,double borderPercent,int width,int height,int backgroundMode,int borderColor,PhotoShadow.Spec shadow) {
        return render(source,PhotoShadow.geometry(source.getWidth(),source.getHeight(),marginPercent,borderPercent,width,height,shadow),backgroundMode,borderColor,shadow);
    }
    public static Bitmap render(Bitmap source,double horizontal,double vertical,double border,int width,int height,int backgroundMode,int borderColor,PhotoShadow.Spec shadow,double cornerPercent) {
        FrameGeometry g=PhotoShadow.geometry(source.getWidth(),source.getHeight(),horizontal,vertical,border,width,height,shadow);
        return render(source,g,backgroundMode,borderColor,shadow,cornerPercent);
    }
    private static Bitmap render(Bitmap source,FrameGeometry g) {
        return render(source,g,0);
    }
    private static Bitmap render(Bitmap source,FrameGeometry g,int backgroundMode) {
        return render(source,g,backgroundMode,Color.BLACK);
    }
    private static Bitmap render(Bitmap source,FrameGeometry g,int backgroundMode,int borderColor) {
        return render(source,g,backgroundMode,borderColor,PhotoShadow.Spec.NONE);
    }
    private static Bitmap render(Bitmap source,FrameGeometry g,int backgroundMode,int borderColor,PhotoShadow.Spec spec) {
        return render(source,g,backgroundMode,borderColor,spec,0);
    }
    public static Bitmap render(Bitmap source,FrameGeometry g,int backgroundMode,int borderColor,PhotoShadow.Spec spec,double cornerPercent) {return render(source,g,backgroundMode,borderColor,spec,cornerPercent,70);}
    public static Bitmap render(Bitmap source,FrameGeometry g,int backgroundMode,int borderColor,PhotoShadow.Spec spec,double cornerPercent,int frostBlur) {
        Bitmap frosted=null;PhotoShadow.Layer shadow=null;
        try {
            if(backgroundMode==2) frosted=FrostedBackground.create(source,g.canvasWidth,g.canvasHeight,frostBlur);
            shadow=PhotoShadow.create(g,spec,cornerPercent);
            Bitmap result=Bitmap.createBitmap(g.canvasWidth,g.canvasHeight,Bitmap.Config.ARGB_8888);
            draw(new Canvas(result),source,g,backgroundMode,frosted,borderColor,shadow,cornerPercent,frostBlur); return result;
        } finally {if(frosted!=null) frosted.recycle();if(shadow!=null)shadow.recycle();}
    }
    public static void draw(Canvas canvas,Bitmap source,FrameGeometry g,int backgroundMode,Bitmap frosted) {
        draw(canvas,source,g,backgroundMode,frosted,Color.BLACK);
    }
    public static void draw(Canvas canvas,Bitmap source,FrameGeometry g,int backgroundMode,Bitmap frosted,int borderColor) {
        draw(canvas,source,g,backgroundMode,frosted,borderColor,null);
    }
    public static void draw(Canvas canvas,Bitmap source,FrameGeometry g,int backgroundMode,Bitmap frosted,int borderColor,PhotoShadow.Layer shadow) {
        draw(canvas,source,g,backgroundMode,frosted,borderColor,shadow,0);
    }
    public static float cornerRadius(FrameGeometry g,double percent) {
        if(!Double.isFinite(percent)||percent<0||percent>50)throw new IllegalArgumentException("Invalid corner radius");
        return (float)(Math.min(g.width,g.height)*percent/100.0);
    }
    public static void draw(Canvas canvas,Bitmap source,FrameGeometry g,int backgroundMode,Bitmap frosted,int borderColor,PhotoShadow.Layer shadow,double cornerPercent) {draw(canvas,source,g,backgroundMode,frosted,borderColor,shadow,cornerPercent,70);}
    public static void draw(Canvas canvas,Bitmap source,FrameGeometry g,int backgroundMode,Bitmap frosted,int borderColor,PhotoShadow.Layer shadow,double cornerPercent,int frostBlur) {
        int border = g.border;float radius=cornerRadius(g,cornerPercent);
        canvas.drawColor(backgroundMode==1?Color.BLACK:Color.WHITE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if(backgroundMode==2&&frosted!=null) {
            canvas.drawBitmap(frosted,null,new Rect(0,0,g.canvasWidth,g.canvasHeight),paint);paint.setAlpha(255);
        }
        if(shadow!=null)shadow.draw(canvas);
        paint.setColor(borderColor);
        if(border>0) canvas.drawRoundRect(g.left-border, g.top-border, g.left+g.width+border, g.top+g.height+border, radius>0?radius+border:0,radius>0?radius+border:0,paint);
        // Transparent source pixels are flattened onto white as well.
        paint.setColor(Color.WHITE);
        Rect destination = new Rect(g.left, g.top, g.left+g.width, g.top+g.height);
        canvas.drawRoundRect(new RectF(destination),radius,radius,paint);
        BitmapShader shader=new BitmapShader(source,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        Matrix matrix=new Matrix();matrix.setScale((float)g.width/source.getWidth(),(float)g.height/source.getHeight());matrix.postTranslate(g.left,g.top);shader.setLocalMatrix(matrix);paint.setShader(shader);
        canvas.drawRoundRect(new RectF(destination),radius,radius,paint);
    }
}
