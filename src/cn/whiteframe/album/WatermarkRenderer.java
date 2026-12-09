package cn.whiteframe.album;

import android.graphics.*;
import android.text.*;

/** Shared watermark sizing and nine anchor positions for preview and final JPEG. */
public final class WatermarkRenderer {
    public static final String[] POSITIONS={"左上","上中","右上","左中","居中","右中","左下","下中","右下"};
    public static final class Spec {
        public final boolean bold;public final int mode,position,size,opacity,color;public final double margin;public final String text;
        public Spec(int mode,String text,int position,int size,int opacity,int color){this(mode,text,position,size,opacity,color,3);}
        public Spec(int mode,String text,int position,int size,int opacity,int color,double margin){this(mode,text,position,size,opacity,color,margin,false);}
        public Spec(int mode,String text,int position,int size,int opacity,int color,double margin,boolean bold){this.bold=bold;if(!Double.isFinite(margin)||margin<0||margin>100)throw new IllegalArgumentException("Invalid margin");this.margin=margin;if(mode<0||mode>2||position<0||position>8||size<10||size>70||opacity<10||opacity>100)throw new IllegalArgumentException("Invalid watermark");this.mode=mode;this.text=text==null?"":text.replaceAll("\\s+"," ").trim();this.position=position;this.size=size;this.opacity=opacity;this.color=color;}
        public String key(){return mode+"|"+text+"|"+position+"|"+size+"|"+opacity+"|"+color+"|"+margin+"|"+bold;}
    }
    public static RectF place(int width,int height,float contentW,float contentH,int position){return place(width,height,contentW,contentH,position,3);}
    public static RectF place(int width,int height,float contentW,float contentH,int position,double margin){float padding=(float)(Math.min(width,height)*margin/100.0);int column=position%3,row=position/3;float x=column==0?padding:column==1?(width-contentW)/2:width-padding-contentW,y=row==0?padding:row==1?(height-contentH)/2:height-padding-contentH;return new RectF(x,y,x+contentW,y+contentH);}
    public static RectF bounds(int width,int height,Spec spec,Bitmap image,AppTypography fonts){
        if(spec.mode==0||(spec.mode==2&&image==null)||(spec.mode==1&&spec.text.isEmpty()))return new RectF();float shorter=Math.min(width,height),target=shorter*spec.size/100f,w,h;
        if(spec.mode==2){float scale=Math.min(target/image.getWidth(),shorter*.35f/image.getHeight());w=image.getWidth()*scale;h=image.getHeight()*scale;}else{TextPaint paint=paint(fonts,spec,shorter);CharSequence text=fonts.format(spec.text,spec.bold);float[] dimensions=measureRuns(text,paint);w=dimensions[0];h=dimensions[2]-dimensions[1];}
        return place(width,height,w,h,spec.position,spec.margin);
    }
    public static void draw(Canvas canvas,int width,int height,Spec spec,Bitmap image,AppTypography fonts){
        RectF box=bounds(width,height,spec,image,fonts);if(box.isEmpty())return;
        if(spec.mode==2){Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);paint.setAlpha(Math.round(spec.opacity*2.55f));canvas.drawBitmap(image,null,box,paint);}
        else{TextPaint paint=paint(fonts,spec,Math.min(width,height));CharSequence text=fonts.format(spec.text,spec.bold);float[] dimensions=measureRuns(text,paint);int save=canvas.save();canvas.translate(box.left,box.top);drawRuns(canvas,text,paint,-dimensions[1]);canvas.restoreToCount(save);}
    }
    public static double reserveVertical(double margin,int width,int height,Spec spec){return spec.mode==0?margin:Math.max(margin,Math.min(width,height)*10.0/height);}
    public static RectF outsideBounds(FrameGeometry g,Spec spec,Bitmap image,AppTypography fonts){
        RectF natural=bounds(g.canvasWidth,g.canvasHeight,spec,image,fonts);if(natural.isEmpty())return natural;float top=g.top+g.height+g.border+1,band=g.canvasHeight-top;if(band<=1)return new RectF();float scale=Math.min(1,Math.min(g.width/natural.width(),band*.80f/natural.height()));float w=natural.width()*scale,h=natural.height()*scale,free=band-h;float x=spec.position%3==0?g.left:spec.position%3==1?(g.canvasWidth-w)/2:g.left+g.width-w;float y=g.canvasHeight-h-free*(float)(spec.margin/100.0);return new RectF(x,y,x+w,y+h);
    }
    public static void drawOutside(Canvas canvas,FrameGeometry g,Spec spec,Bitmap image,AppTypography fonts){RectF target=outsideBounds(g,spec,image,fonts);if(target.isEmpty())return;RectF original=bounds(g.canvasWidth,g.canvasHeight,spec,image,fonts);int save=canvas.save();canvas.clipRect(0,g.top+g.height+g.border+1,g.canvasWidth,g.canvasHeight);canvas.translate(target.left,target.top);canvas.scale(target.width()/original.width(),target.height()/original.height());canvas.translate(-original.left,-original.top);draw(canvas,g.canvasWidth,g.canvasHeight,spec,image,fonts);canvas.restoreToCount(save);}
    public static RectF freeBounds(int width,int height,Spec spec,Bitmap image,AppTypography fonts,double x,double y){RectF original=bounds(width,height,spec,image,fonts);if(original.isEmpty())return original;float left=(float)((width-original.width())*Math.max(0,Math.min(100,x))/100),top=(float)((height-original.height())*Math.max(0,Math.min(100,y))/100);return new RectF(left,top,left+original.width(),top+original.height());}
    public static void drawFree(Canvas canvas,int width,int height,Spec spec,Bitmap image,AppTypography fonts,double x,double y){RectF target=freeBounds(width,height,spec,image,fonts,x,y);if(target.isEmpty())return;RectF original=bounds(width,height,spec,image,fonts);int save=canvas.save();canvas.clipRect(0,0,width,height);canvas.translate(target.left-original.left,target.top-original.top);draw(canvas,width,height,spec,image,fonts);canvas.restoreToCount(save);}
    private static float[] measureRuns(CharSequence text,TextPaint base){float width=0,ascent=0,descent=0;Spanned styled=(Spanned)text;for(int at=0;at<text.length();){int end=styled.nextSpanTransition(at,text.length(),AppTypography.FontSpan.class);TextPaint paint=new TextPaint(base);for(AppTypography.FontSpan span:styled.getSpans(at,end,AppTypography.FontSpan.class))span.updateMeasureState(paint);width+=paint.measureText(text.toString(),at,end);Paint.FontMetrics metrics=paint.getFontMetrics();ascent=Math.min(ascent,metrics.ascent);descent=Math.max(descent,metrics.descent);at=end;}return new float[]{width,ascent,descent};}
    private static void drawRuns(Canvas canvas,CharSequence text,TextPaint base,float baseline){float x=0;Spanned styled=(Spanned)text;for(int at=0;at<text.length();){int end=styled.nextSpanTransition(at,text.length(),AppTypography.FontSpan.class);TextPaint paint=new TextPaint(base);for(AppTypography.FontSpan span:styled.getSpans(at,end,AppTypography.FontSpan.class))span.updateDrawState(paint);canvas.drawText(text.toString(),at,end,x,baseline,paint);x+=paint.measureText(text.toString(),at,end);at=end;}}
    private static TextPaint paint(AppTypography fonts,Spec spec,float shorter){TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setColor(spec.color);paint.setAlpha(Math.round(spec.opacity*2.55f));paint.setTypeface(fonts.latin(spec.bold));paint.setTextSize(shorter*.045f);float desired=Layout.getDesiredWidth(fonts.format(spec.text,spec.bold),paint),target=shorter*spec.size/100f-2;if(desired>0)paint.setTextSize(Math.min(shorter*.28f,paint.getTextSize()*Math.max(1,target)/desired));return paint;}
    private static StaticLayout layout(CharSequence text,TextPaint paint,int width){return StaticLayout.Builder.obtain(text,0,text.length(),paint,width).setIncludePad(false).setMaxLines(1).build();}
}
