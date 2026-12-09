package cn.whiteframe.album;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Scale-independent soft rectangular shadow, shared by preview and JPEG export. */
public final class PhotoShadow {
    public static final class Spec {
        public static final Spec NONE=new Spec(false,0,0);
        public final boolean enabled;
        public final double sizePercent;
        public final int angle;
        public Spec(boolean enabled,double sizePercent,int angle){
            if(!Double.isFinite(sizePercent)||sizePercent<0||sizePercent>10)throw new IllegalArgumentException("Invalid shadow size");
            this.enabled=enabled;this.sizePercent=sizePercent;this.angle=Math.floorMod(angle,360);
        }
        public boolean visible(){return enabled&&sizePercent>0;}
    }
    public static FrameGeometry geometry(int sw,int sh,double margin,double border,int width,int height,Spec spec){
        // Keep the full image centered and leave enough space for the soft falloff.
        double safeMargin=spec.visible()?Math.max(margin,spec.sizePercent*1.75+.2):margin;
        return new FrameGeometry(sw,sh,safeMargin,border,width,height);
    }
    public static FrameGeometry geometry(int sw,int sh,double horizontal,double vertical,double border,int width,int height,Spec spec){
        double reserve=spec.visible()?(spec.sizePercent*1.75+.2)*Math.min(width,height):0;
        return new FrameGeometry(sw,sh,Math.max(horizontal,reserve/width),Math.max(vertical,reserve/height),border,width,height);
    }
    public static FrameGeometry reserveForSimpleFrame(FrameGeometry frame,int sourceWidth,int sourceHeight,Spec spec) {
        if(!spec.visible()) return frame;
        int width=frame.canvasWidth,height=frame.canvasHeight;
        int reserve=(int)Math.ceil((spec.sizePercent*1.75+.2)*Math.min(width,height)/100);
        int horizontal=Math.max(frame.left,Math.min(reserve,(width-1)/2));
        int vertical=Math.max(frame.top,Math.min(reserve,(height-1)/2));
        if(horizontal==frame.left&&vertical==frame.top) return frame;
        return FrameGeometry.pixels(sourceWidth,sourceHeight,horizontal,vertical,width,height);
    }
    public static final class Layer {
        public final Bitmap bitmap;
        public final RectF bounds;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private Layer(Bitmap bitmap,RectF bounds){this.bitmap=bitmap;this.bounds=bounds;}
        public void draw(Canvas canvas){canvas.drawBitmap(bitmap,null,bounds,paint);}
        public void recycle(){if(!bitmap.isRecycled())bitmap.recycle();}
    }
    public static Layer create(FrameGeometry frame,Spec spec){
        return create(frame,spec,0);
    }
    public static Layer create(FrameGeometry frame,Spec spec,double cornerPercent){
        if(!spec.visible())return null;
        double size=Math.min(frame.canvasWidth,frame.canvasHeight)*spec.sizePercent/100.0;
        double sigma=Math.max(.35,size*.35),distance=size*.7,radians=Math.toRadians(spec.angle);
        double dx=Math.cos(radians)*distance,dy=Math.sin(radians)*distance;
        double left=frame.left-frame.border+dx,top=frame.top-frame.border+dy,right=frame.left+frame.width+frame.border+dx,bottom=frame.top+frame.height+frame.border+dy;
        RectF bounds=new RectF((float)(left-3*sigma),(float)(top-3*sigma),(float)(right+3*sigma),(float)(bottom+3*sigma));
        double scale=Math.min(1,384.0/Math.max(bounds.width(),bounds.height()));int width=Math.max(1,(int)Math.ceil(bounds.width()*scale)),height=Math.max(1,(int)Math.ceil(bounds.height()*scale));
        float radius=FrameRenderer.cornerRadius(frame,cornerPercent);
        if(radius>0)return roundedLayer(bounds,width,height,left,top,right,bottom,radius+frame.border,sigma);
        double[] horizontal=new double[width],vertical=new double[height];
        for(int x=0;x<width;x++){double p=bounds.left+(x+.5)*bounds.width()/width;horizontal[x]=cdf((p-left)/sigma)-cdf((p-right)/sigma);}
        for(int y=0;y<height;y++){double p=bounds.top+(y+.5)*bounds.height()/height;vertical[y]=cdf((p-top)/sigma)-cdf((p-bottom)/sigma);}
        int[] pixels=new int[width*height];for(int y=0;y<height;y++)for(int x=0;x<width;x++){int alpha=Math.max(0,Math.min(140,(int)Math.round(140*horizontal[x]*vertical[y])));pixels[y*width+x]=alpha<<24;}
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);bitmap.setPixels(pixels,0,width,0,0,width,height);return new Layer(bitmap,bounds);
    }
    private static Layer roundedLayer(RectF bounds,int width,int height,double left,double top,double right,double bottom,float radius,double sigma){
        Bitmap mask=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(mask);
        float sx=width/bounds.width(),sy=height/bounds.height();canvas.scale(sx,sy);canvas.translate(-bounds.left,-bounds.top);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(0x8C000000);canvas.drawRoundRect(new RectF((float)left,(float)top,(float)right,(float)bottom),radius,radius,paint);
        int[] pixels=new int[width*height];mask.getPixels(pixels,0,width,0,0,width,height);float[] original=new float[pixels.length],temp=new float[pixels.length];for(int i=0;i<pixels.length;i++)original[i]=pixels[i]>>>24;
        blur(original,temp,width,height,sigma*sx,true);blur(temp,original,width,height,sigma*sy,false);
        for(int i=0;i<pixels.length;i++)pixels[i]=Math.min(140,Math.max(0,Math.round(original[i])))<<24;
        mask.setPixels(pixels,0,width,0,0,width,height);return new Layer(mask,bounds);
    }
    private static void blur(float[] source,float[] target,int width,int height,double sigma,boolean horizontal){
        sigma=Math.max(.2,sigma);int radius=Math.max(1,(int)Math.ceil(3*sigma));double[] weights=new double[2*radius+1];double sum=0;
        for(int k=-radius;k<=radius;k++){weights[k+radius]=Math.exp(-k*k/(2*sigma*sigma));sum+=weights[k+radius];}
        for(int k=0;k<weights.length;k++)weights[k]/=sum;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){double value=0;for(int k=-radius;k<=radius;k++){int xx=horizontal?x+k:x,yy=horizontal?y:y+k;if(xx>=0&&xx<width&&yy>=0&&yy<height)value+=source[yy*width+xx]*weights[k+radius];}target[y*width+x]=(float)value;}
    }
    private static double cdf(double value){double x=Math.abs(value)/Math.sqrt(2),t=1/(1+.3275911*x);double erf=1-(((((1.061405429*t-1.453152027)*t)+1.421413741)*t-.284496736)*t+.254829592)*t*Math.exp(-x*x);return .5*(1+(value<0?-erf:erf));}
}
