package cn.whiteframe.album;

import android.graphics.*;
import android.text.*;

/** White editorial frame with original metadata and a five-color palette. */
public final class ColorWatermarkRenderer {
    public static final class Spec {
        public final String title,film;public final boolean camera,date;
        public Spec(String title,boolean camera,boolean date){this(title,camera,date,"");}
        public Spec(String title,boolean camera,boolean date,String film){this.film=film==null?"":film.replaceAll("\\s+"," ").trim();this.title=title==null?"":title.replaceAll("\\s+"," ").trim();this.camera=camera;this.date=date;}
    }
    public static final class Frame {
        public final int width,height;public final float unit;public final RectF photo;
        Frame(int sw,int sh,int longest){
            if(sw<=0||sh<=0||longest<16)throw new IllegalArgumentException("Invalid color frame");double shorter=Math.min(sw,sh),w=sw+.08*shorter,h=sh+.51*shorter,scale=longest/Math.max(w,h);width=Math.max(1,(int)Math.round(w*scale));height=Math.max(1,(int)Math.round(h*scale));unit=(float)(shorter*scale);float x=(width-(float)(sw*scale))/2,y=unit*.25f;photo=new RectF(x,y,x+(float)(sw*scale),y+(float)(sh*scale));
        }
    }
    public static Frame geometry(int sw,int sh,int longest){return new Frame(sw,sh,longest);}
    public static int[] dimensions(int sw,int sh,int longest){Frame g=geometry(sw,sh,longest);return new int[]{g.width,g.height};}
    public static Bitmap render(Bitmap source,int longest,Spec spec,CameraMetadata metadata,AppTypography fonts){Frame g=geometry(source.getWidth(),source.getHeight(),longest);Bitmap output=Bitmap.createBitmap(g.width,g.height,Bitmap.Config.ARGB_8888);draw(new Canvas(output),source,g,spec,metadata,PhotoPalette.colors(source),fonts);return output;}
    public static void draw(Canvas canvas,Bitmap source,Frame g,Spec spec,CameraMetadata metadata,int[] palette,AppTypography fonts){
        canvas.drawColor(Color.WHITE);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);canvas.drawBitmap(source,null,g.photo,paint);float u=g.unit,x=g.photo.left;
        float header=u*.075f;if(!spec.title.isEmpty()){text(canvas,fonts,spec.title,x,header,u*.064f,g.photo.width(),0xFF1D2821,false,false);header=u*.160f;}
        if(spec.date&&!metadata.date.isEmpty())text(canvas,fonts,"PHOTOGRAPHED IN : "+metadata.date,x,header,u*.025f,g.photo.width(),0xFF8C918C,false,false);
        float y=g.photo.bottom+u*.060f,barWidth=Math.min(g.photo.width()*.40f,u*.56f);for(int i=0;i<5;i++){paint.setColor(palette[i%palette.length]);canvas.drawRect(x+barWidth*i/5,y,x+barWidth*(i+1)/5,y+u*.040f,paint);}
        if(spec.camera){String camera=metadata.camera(),parameters=metadata.parameters();float cursor=y-u*.002f;float size=u*.045f,limit=g.photo.width()*.53f;float widest=Math.max(measure(fonts,camera,size)[0],measure(fonts,spec.film,size)[0]);if(widest>limit)size*=limit/widest;
            if(!camera.isEmpty())cursor+=text(canvas,fonts,camera,g.photo.right,cursor,size,limit,0xFF1D2821,false,true)+u*.020f;
            if(!parameters.isEmpty())cursor+=text(canvas,fonts,parameters,g.photo.right,cursor,u*.025f,cursor<y+u*.01f?limit:g.photo.width(),0xFF818981,false,true)+u*.020f;
            if(!spec.film.isEmpty())text(canvas,fonts,spec.film,g.photo.right,cursor,size,limit,0xFF1D2821,false,true);
        }
    }
    /** Width plus the actual glyph bounds, so visible ink aligns with the photo edge. */
    private static float[] measure(AppTypography fonts,String value,float size){TextPaint base=new TextPaint(Paint.ANTI_ALIAS_FLAG);base.setTextSize(size);android.text.Spanned styled=(android.text.Spanned)fonts.format(value.isEmpty()?" ":value,false);float x=0,left=Float.MAX_VALUE,top=Float.MAX_VALUE,right=-Float.MAX_VALUE,bottom=-Float.MAX_VALUE;for(int at=0;at<styled.length();){int end=styled.nextSpanTransition(at,styled.length(),AppTypography.FontSpan.class);TextPaint paint=new TextPaint(base);for(AppTypography.FontSpan span:styled.getSpans(at,end,AppTypography.FontSpan.class))span.updateMeasureState(paint);Rect box=new Rect();paint.getTextBounds(styled.toString(),at,end,box);if(!box.isEmpty()){left=Math.min(left,x+box.left);right=Math.max(right,x+box.right);top=Math.min(top,box.top);bottom=Math.max(bottom,box.bottom);}x+=paint.measureText(styled.toString(),at,end);at=end;}if(left==Float.MAX_VALUE)return new float[]{0,0,0,0,0};return new float[]{Math.max(x,right-left),left,top,right,bottom};}
    private static float text(Canvas canvas,AppTypography fonts,String value,float x,float top,float size,float width,int color,boolean bold,boolean right){
        if(value.isEmpty())return 0;float[] metrics=measure(fonts,value,size);if(metrics[0]>width){size*=width/metrics[0];metrics=measure(fonts,value,size);}float cursor=right?x-metrics[3]:x-metrics[1],baseline=top-metrics[2];android.text.Spanned styled=(android.text.Spanned)fonts.format(value,false);for(int at=0;at<styled.length();){int end=styled.nextSpanTransition(at,styled.length(),AppTypography.FontSpan.class);TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setTextSize(size);paint.setColor(color);for(AppTypography.FontSpan span:styled.getSpans(at,end,AppTypography.FontSpan.class))span.updateDrawState(paint);canvas.drawText(value,at,end,cursor,baseline,paint);cursor+=paint.measureText(value,at,end);at=end;}return metrics[4]-metrics[2];
    }
}
