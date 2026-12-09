import cn.whiteframe.album.FrameGeometry;
import cn.whiteframe.album.CanvasSpec;
import java.util.Random;

public class GeometryTest {
    public static void main(String[] args) {
        int[][] shapes={{4000,3000},{3000,4000},{1080,1080},{1,100000},{100000,1},{1,1},{37,91}};
        int tested=0;
        for(int[] shape:shapes) for(int margin:new int[]{16,28,180}) for(int border:new int[]{1,6,12}) { check(shape[0],shape[1],margin,border); tested++; }
        Random random=new Random(42);
        for(int i=0;i<10000;i++) { check(random.nextInt(100000)+1,random.nextInt(100000)+1,16+random.nextInt(165),1+random.nextInt(12)); tested++; }
        FrameGeometry g=new FrameGeometry(4000,3000,28,6);
        if(g.left!=34 || g.top!=160 || g.width!=1012 || g.height!=759) throw new AssertionError("Default reference layout");
        for(int size:new int[]{1080,2160,4096}) for(int[] shape:shapes) for(int margin:new int[]{16,28,180}) for(int border:new int[]{1,6,12}) {
            FrameGeometry scaled=new FrameGeometry(shape[0],shape[1],margin,border,size); int m=Math.round(margin*size/1080f), b=Math.max(1,Math.round(border*size/1080f));
            if(scaled.border!=b || scaled.left-b<m || scaled.top-b<m || scaled.left+scaled.width+b>size-m || scaled.top+scaled.height+b>size-m) throw new AssertionError("Scaled border bounds");
            if(Math.abs(size-2*scaled.left-scaled.width)>1 || Math.abs(size-2*scaled.top-scaled.height)>1) throw new AssertionError("Scaled centering"); tested++;
        }
        for(int ratio=0;ratio<8;ratio++) for(int size:new int[]{1080,2160,4096}) for(int[] shape:shapes) for(double margin:new double[]{0,2.6,25}) for(double border:new double[]{0,0.6,5}) {
            int[] d=CanvasSpec.dimensions(ratio,size); FrameGeometry box=new FrameGeometry(shape[0],shape[1],margin,border,d[0],d[1]); int m=(int)Math.round(Math.min(d[0],d[1])*margin/100),b=(int)Math.round(Math.min(d[0],d[1])*border/100);
            if(box.border!=b||box.left-b<m||box.top-b<m||box.left+box.width+b>d[0]-m||box.top+box.height+b>d[1]-m) throw new AssertionError("Percent bounds");
            if(Math.abs(d[0]-2*box.left-box.width)>1||Math.abs(d[1]-2*box.top-box.height)>1) throw new AssertionError("Rectangle center");
            if(border==0&&box.border!=0) throw new AssertionError("Zero border"); tested++;
        }
        System.out.println("PASS: "+tested+" aspect, centering, margin and border cases");
    }
    static void check(int w,int h,int margin,int border) {
        FrameGeometry g=new FrameGeometry(w,h,margin,border);
        if(g.left-border<margin || g.top-border<margin || g.left+g.width+border>1080-margin || g.top+g.height+border>1080-margin) throw new AssertionError("Bounds");
        if(Math.abs(1080-2*g.left-g.width)>1 || Math.abs(1080-2*g.top-g.height)>1) throw new AssertionError("Center");
        if(Math.abs((double)g.width*h-(double)g.height*w)>Math.max(w,h)) throw new AssertionError("Aspect");
        if(Math.max(g.width,g.height)!=1080-2*(margin+border)) throw new AssertionError("Fit");
    }
}
