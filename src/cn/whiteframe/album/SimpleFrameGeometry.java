package cn.whiteframe.album;
/** Border amounts are per side, as a percentage of the original photo's shorter edge. */
public final class SimpleFrameGeometry {
    public static double[] margins(int sw,int sh,double horizontal,double vertical,int ratio){
        double unit=Math.min(sw,sh)/100.0,x=unit*horizontal,y=unit*vertical;
        if(ratio>=0){double r=CanvasSpec.aspect(ratio),base=Math.min(x,y);x=base;y=base;if((sw+2*x)/(sh+2*y)>r)y=((sw+2*x)/r-sh)/2;else x=((sh+2*y)*r-sw)/2;}
        return new double[]{x/unit,y/unit};
    }
    public static FrameGeometry geometry(int sw,int sh,double horizontal,double vertical,int ratio,int longest){
        if(sw<1||sh<1||longest<1||horizontal<0||vertical<0||!Double.isFinite(horizontal)||!Double.isFinite(vertical))throw new IllegalArgumentException("Invalid frame");
        double[] m=margins(sw,sh,horizontal,vertical,ratio);double u=Math.min(sw,sh)/100.0,w=sw+2*m[0]*u,h=sh+2*m[1]*u,scale=longest/Math.max(w,h);
        int cw=Math.max(1,(int)Math.round(w*scale)),ch=Math.max(1,(int)Math.round(h*scale));if(ratio>=0){int[] target=CanvasSpec.dimensions(ratio,longest);cw=target[0];ch=target[1];}return FrameGeometry.centeredPhoto(Math.max(1,Math.min(cw,(int)Math.round(sw*scale))),Math.max(1,Math.min(ch,(int)Math.round(sh*scale))),cw,ch);
    }
}
