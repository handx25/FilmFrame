package cn.whiteframe.album;

import android.graphics.*;
import java.util.Locale;

/** A complete, uncropped photo inside a scalable film strip. No bitmap overlay assets. */
public final class FilmFrameRenderer {
    public static final String[] LABELS={"UltraMax 400","Gold 200","Portra 400","Portra 800","ColorPlus 200","Ektar 100"};
    public static final int BLACK=0xFF080808,AMBER=0xFFE7AE6C;
    public static final class Frame {
        public final int width,height;
        public final boolean portrait;
        public final RectF photo;
        public final float unit;
        private Frame(int sw,int sh,int longest){
            if(sw<=0||sh<=0||longest<16)throw new IllegalArgumentException("Invalid film dimensions");
            portrait=sh>sw;double shorter=Math.min(sw,sh);
            double fullW=sw+shorter*(portrait?.18:.15),fullH=sh+shorter*(portrait?.15:.18);
            double scale=longest/Math.max(fullW,fullH);width=Math.max(1,(int)Math.round(fullW*scale));height=Math.max(1,(int)Math.round(fullH*scale));unit=(float)(shorter*scale);
            // Allocate only integer canvas rounding outside the image, preserving its ratio.
            float x=(width-(float)(sw*scale))*(portrait?2f/3f:.5f),y=(height-(float)(sh*scale))*(portrait?.5f:2f/3f);
            photo=new RectF(x,y,x+(float)(sw*scale),y+(float)(sh*scale));
        }
    }
    public static Frame geometry(int width,int height,int longest){return new Frame(width,height,longest);}
    public static int[] dimensions(int width,int height,int longest){Frame frame=geometry(width,height,longest);return new int[]{frame.width,frame.height};}
    private static String stock(int index){if(index<0||index>=LABELS.length)throw new IllegalArgumentException("Invalid film stock");return LABELS[index].toUpperCase(Locale.ROOT);}
    public static Bitmap render(Bitmap source,int longest,int stock,Typeface font){
        Frame frame=geometry(source.getWidth(),source.getHeight(),longest);Bitmap output=Bitmap.createBitmap(frame.width,frame.height,Bitmap.Config.ARGB_8888);draw(new Canvas(output),source,frame,stock,font);return output;
    }
    public static void draw(Canvas canvas,Bitmap source,Frame frame,int stock,Typeface font){
        String title="FILM  "+stock(stock);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);canvas.drawColor(BLACK);
        paint.setColor(Color.WHITE);canvas.drawRect(frame.photo,paint);canvas.drawBitmap(source,null,frame.photo,paint);
        int save=canvas.save();float width=frame.width,height=frame.height;RectF photo=new RectF(frame.photo);
        if(frame.portrait){canvas.translate(0,frame.height);canvas.rotate(-90);width=frame.height;height=frame.width;photo.set(frame.height-frame.photo.bottom,frame.photo.left,frame.height-frame.photo.top,frame.photo.right);}
        float unit=frame.unit,top=photo.top,bottom=height-photo.bottom;paint.setColor(AMBER);paint.setTypeface(font==null?Typeface.DEFAULT_BOLD:font);
        float textSize=unit*.033f,center=top*.55f;
        text(canvas,paint,"42",width*.022f,center,textSize,width*.08f);text(canvas,paint,title,width*.15f,center,textSize,width*.34f);
        text(canvas,paint,"43",width*.58f,center,textSize,width*.08f);text(canvas,paint,title,width*.70f,center,textSize,width*.278f);
        paint.setColor(0xFF573323);paint.setStrokeWidth(Math.max(.65f,unit*.0015f));canvas.drawLine(photo.left,photo.top-unit*.014f,photo.right,photo.top-unit*.014f,paint);
        paint.setColor(AMBER);float baseline=photo.bottom+bottom*.52f;
        triangle(canvas,paint,width*.28f,baseline,unit);text(canvas,paint,"2",width*.28f+unit*.040f,baseline,unit*.030f,width*.06f);
        triangle(canvas,paint,width*.64f,baseline,unit);triangle(canvas,paint,width*.955f,baseline,unit);
        canvas.restoreToCount(save);
    }
    private static void text(Canvas canvas,Paint paint,String value,float x,float center,float size,float maxWidth){
        paint.setTextSize(size);float measured=paint.measureText(value);if(measured>maxWidth)paint.setTextSize(size*maxWidth/measured);
        Paint.FontMetrics metrics=paint.getFontMetrics();canvas.drawText(value,x,center-(metrics.ascent+metrics.descent)/2,paint);
    }
    private static void triangle(Canvas canvas,Paint paint,float x,float y,float unit){Path path=new Path();path.moveTo(x,y-unit*.008f);path.lineTo(x+unit*.033f,y);path.lineTo(x,y+unit*.008f);path.close();canvas.drawPath(path,paint);}
}
