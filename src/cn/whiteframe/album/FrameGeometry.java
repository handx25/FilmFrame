package cn.whiteframe.album;

/** Centered, aspect-preserving fit. New axis margins use canvas width/height per side. */
public final class FrameGeometry {
    public static final int SIZE=1080;
    public final int left,top,width,height,border,canvasWidth,canvasHeight;
    public FrameGeometry(int sw,int sh,int margin,int border) { this(sw,sh,margin,border,SIZE); }
    public FrameGeometry(int sw,int sh,int margin,int border,int size) {
        this(sw,sh,legacyPixels(margin,size,false),legacyPixels(border,size,true),size,size,true);
    }
    public FrameGeometry(int sw,int sh,double marginPercent,double borderPercent,int cw,int ch) {
        this(sw,sh,percentPixels(marginPercent,cw,ch),percentPixels(borderPercent,cw,ch),cw,ch,true);
    }
    public FrameGeometry(int sw,int sh,double horizontalPercent,double verticalPercent,double borderPercent,int cw,int ch) {
        this(sw,sh,percentPixels(horizontalPercent,cw,cw),percentPixels(verticalPercent,ch,ch),percentPixels(borderPercent,cw,ch),cw,ch);
    }
    private FrameGeometry(int sw,int sh,int margin,int border,int cw,int ch,boolean pixels) {
        this(sw,sh,margin,margin,border,cw,ch);
    }
    private FrameGeometry(int sw,int sh,int horizontal,int vertical,int border,int cw,int ch) {
        if(sw<=0||sh<=0||cw<=0||ch<=0||horizontal<0||vertical<0||border<0||2L*(horizontal+border)>=cw||2L*(vertical+border)>=ch) throw new IllegalArgumentException("Invalid frame dimensions");
        canvasWidth=cw; canvasHeight=ch; this.border=border;
        int availableW=cw-2*(horizontal+border),availableH=ch-2*(vertical+border);
        double scale=Math.min((double)availableW/sw,(double)availableH/sh);
        width=Math.max(1,Math.min(availableW,(int)Math.round(sw*scale)));
        height=Math.max(1,Math.min(availableH,(int)Math.round(sh*scale)));
        left=(cw-width)/2; top=(ch-height)/2;
    }
    private FrameGeometry(int photoWidth,int photoHeight,int cw,int ch,boolean direct){if(photoWidth<1||photoHeight<1||photoWidth>cw||photoHeight>ch)throw new IllegalArgumentException("Invalid photo size");canvasWidth=cw;canvasHeight=ch;width=photoWidth;height=photoHeight;left=(cw-width)/2;top=(ch-height)/2;border=0;}
    public static FrameGeometry centeredPhoto(int photoWidth,int photoHeight,int cw,int ch){return new FrameGeometry(photoWidth,photoHeight,cw,ch,true);}
    public static FrameGeometry pixels(int sw,int sh,int horizontal,int vertical,int cw,int ch){return new FrameGeometry(sw,sh,horizontal,vertical,0,cw,ch);}
    private static int legacyPixels(int value,int size,boolean border) {
        if(value<0) throw new IllegalArgumentException("Negative frame size");
        return value==0?0:Math.max(border?1:0,Math.round(value*size/(float)SIZE));
    }
    private static int percentPixels(double percent,int w,int h) {
        if(!Double.isFinite(percent)||percent<0||percent>=50) throw new IllegalArgumentException("Invalid percentage");
        return (int)Math.round(Math.min(w,h)*percent/100.0);
    }
}
