package cn.whiteframe.album;

import android.graphics.*;

/** Small, opaque photo-derived background; export stretches the blurred bitmap. */
public final class FrostedBackground {
    public static Bitmap create(Bitmap source,int canvasWidth,int canvasHeight) {return create(source,canvasWidth,canvasHeight,70);}
    public static Bitmap create(Bitmap source,int canvasWidth,int canvasHeight,int amount) {
        amount=Math.max(0,Math.min(100,amount));int edge=amount==0?1024:512;
        int w,h;
        if(canvasWidth>=canvasHeight) {w=edge; h=Math.max(1,Math.round((float)edge*canvasHeight/canvasWidth));}
        else {h=edge; w=Math.max(1,Math.round((float)edge*canvasWidth/canvasHeight));}
        Bitmap blurred=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(blurred); c.drawColor(Color.WHITE);
        float scale=Math.max((float)w/source.getWidth(),(float)h/source.getHeight()),sw=source.getWidth()*scale,sh=source.getHeight()*scale;
        c.drawBitmap(source,null,new RectF((w-sw)/2,(h-sh)/2,(w+sw)/2,(h+sh)/2),new Paint(Paint.FILTER_BITMAP_FLAG));
        if(amount==0)return blurred;int radius=Math.max(1,Math.round(amount*.35f));
        int[] pixels=new int[w*h],scratch=new int[w*h]; blurred.getPixels(pixels,0,w,0,0,w,h);
        for(int pass=0;pass<3;pass++) {blur(pixels,scratch,w,h,true,radius); blur(scratch,pixels,w,h,false,radius);}
        blurred.setPixels(pixels,0,w,0,0,w,h); return blurred;
    }
    private static void blur(int[] input,int[] output,int w,int h,boolean horizontal,int radius) {
        int divisor=radius*2+1,length=horizontal?w:h,lines=horizontal?h:w;
        for(int line=0;line<lines;line++) {
            int r=0,g=0,b=0;
            for(int i=-radius;i<=radius;i++) {int p=input[offset(line,Math.max(0,Math.min(length-1,i)),w,horizontal)]; r+=(p>>16)&255; g+=(p>>8)&255; b+=p&255;}
            for(int i=0;i<length;i++) {
                output[offset(line,i,w,horizontal)]=0xFF000000|((r/divisor)<<16)|((g/divisor)<<8)|(b/divisor);
                int add=input[offset(line,Math.min(length-1,i+radius+1),w,horizontal)],remove=input[offset(line,Math.max(0,i-radius),w,horizontal)];
                r+=((add>>16)&255)-((remove>>16)&255); g+=((add>>8)&255)-((remove>>8)&255); b+=(add&255)-(remove&255);
            }
        }
    }
    private static int offset(int line,int position,int width,boolean horizontal) {return horizontal?line*width+position:position*width+line;}
}
