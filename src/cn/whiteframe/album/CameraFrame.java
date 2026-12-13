package cn.whiteframe.album;

import android.content.res.AssetManager;
import android.graphics.*;
import android.os.Bundle;
import java.io.*;

/** Camera and original-photo panels. Model coordinates refer to the original manufacturer JPEGs.
 * Keep the supplied pixels intact on disk. Crop to the body, and mask the
 * white studio background only at the contour (not labels or dial highlights).
 */
public final class CameraFrame {
    // Keep the Sony indices stable for settings restored from the previous build.
    static final String[] MODELS={
        "Sony α7R IV A","Sony RX100 VI","Nikon Z6III","Nikon Z 8","Nikon Z 30","LUMIX S5II"
    };
    static final String[] FINISH={"毛玻璃","纯白","哑光黑","胡桃木"};
    static final String[] KEYS={"body","size","y","desk","light","shade"};
    static final int[] DEFAULT={0,72,50,2,70,50};
    static final int MODEL=0,SIZE=1,Y=2,DESK=3,LIGHT=4,SHADE=5;

    static int[] read(Bundle state) {
        int[] values=state.getIntArray("bodySettings");
        if(values==null||values.length<DEFAULT.length)return DEFAULT.clone();
        int[] settings=java.util.Arrays.copyOf(values,DEFAULT.length);
        if(settings[MODEL]<0||settings[MODEL]>=MODELS.length)settings[MODEL]=DEFAULT[MODEL];
        return settings;
    }

    static boolean portrait(Bitmap photo) {
        return photo.getHeight() > photo.getWidth();
    }

    public static int[] dimensions(Bitmap photo,int edge) {
        double shortToLong = Math.min(photo.getWidth(),photo.getHeight())
                / (double)Math.max(photo.getWidth(),photo.getHeight());
        int shortEdge = Math.max(2,(int)Math.round(edge/(2d/3+shortToLong)));
        if (shortEdge >= edge) {
            int extent = Math.max(2,(int)Math.round(edge*(2d/3+shortToLong)));
            return portrait(photo) ? new int[]{extent,edge} : new int[]{edge,extent};
        }
        return portrait(photo) ? new int[]{edge,shortEdge} : new int[]{shortEdge,edge};
    }

    static Bitmap backdrop(Bitmap photo) {
        return FrostedBackground.create(photo, portrait(photo)?2:3, portrait(photo)?3:2, 95);
    }

    private static final class BodySource {
        final String asset;
        final Rect crop,screen;
        final int[] strapHoles;
        BodySource(String file,Rect crop,Rect screen,int... strapHoles){
            this.asset="camera/"+file;
            this.crop=crop;
            this.screen=screen;
            this.strapHoles=strapHoles;
        }
    }
    private static final BodySource[] SOURCES={
        new BodySource("a7.jpg", new Rect(292,658,2708,2342),new Rect(697,1383,1748,2172),345,1125,26,2654,1107,26),
        new BodySource("rx.jpg", new Rect(326,384,2660,1728),new Rect(632,571,2012,1611)),
        new BodySource("nikon-z6iii.jpg",new Rect(348,156,1718,1116),new Rect(546,592,1182,1020),377,423,12,1687,416,12),
        new BodySource("nikon-z8.jpg",new Rect(340,62,1726,1136),new Rect(541,590,1140,989),370,369,13,1695,365,13),
        new BodySource("nikon-z30.jpg",new Rect(384,354,1742,1128),new Rect(563,620,1205,1049)),
        new BodySource("lumix-s5ii.jpg",new Rect(0,316,2450,2162),new Rect(401,1294,1543,2059))
    };
    private static Paint filtered(){return new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);}

    private static int gray(int c){return (Color.red(c)+Color.green(c)+Color.blue(c))/3;}
    private static void clearEdge(int[] p,int index,int step,int distance){
        for(int i=0;i<distance;i++,index+=step){
            int gray=gray(p[index]);
            if(p[index]==0)continue;
            if(gray<212)break;
            p[index]=0;
        }
    }
    private static Bitmap body(AssetManager assets,int model,int sample)throws IOException {
        BodySource source=SOURCES[model];
        Rect bounds=source.crop;
        Bitmap image;
        try(InputStream in=assets.open(source.asset)){
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inSampleSize=sample;
            options.inPreferredConfig=Bitmap.Config.ARGB_8888;
            Bitmap full=BitmapFactory.decodeStream(in,null,options);
            if(full==null)throw new IOException("无法读取机身");
            int width=bounds.width()/sample,height=bounds.height()/sample;
            image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            new Canvas(image).drawBitmap(full,new Rect(bounds.left/sample,bounds.top/sample,bounds.right/sample,bounds.bottom/sample),new Rect(0,0,width,height),null);
            full.recycle();
        }
        image.setHasAlpha(true);
        int w=image.getWidth(),h=image.getHeight();
        int[] strip=new int[w];
        // Clear from top/bottom first, so gaps between viewfinder and dials remain open.
        // Process row blocks instead of allocating another full resolution bitmap.
        int[] block=new int[w*64];
        int[] first=new int[w],last=new int[w];
        java.util.Arrays.fill(first,h);
        for(int y=0;y<h;y+=64){
            int rows=Math.min(64,h-y);
            image.getPixels(block,0,w,0,y,w,rows);
            for(int i=0;i<rows*w;i++)if(gray(block[i])<213){
                int x=i%w;
                first[x]=Math.min(first[x],y+i/w);last[x]=y+i/w;
            }
        }
        for(int y=0;y<h;y++){
            image.getPixels(strip,0,w,0,y,w,1);
            for(int x=0;x<w;x++){
                if(y<first[x]||y>last[x])strip[x]=0;
                else if(source.strapHoles.length>0){
                    float px=bounds.left+(x+.5f)*sample,py=bounds.top+(y+.5f)*sample;
                    for(int hole=0;hole<source.strapHoles.length;hole+=3){
                        float dx=px-source.strapHoles[hole],dy=py-source.strapHoles[hole+1];
                        int radius=source.strapHoles[hole+2];
                        if(dx*dx+dy*dy<radius*radius)strip[x]=0;
                    }
                }
            }
            clearEdge(strip,0,1,w);clearEdge(strip,w-1,-1,w);
            image.setPixels(strip,0,w,0,y,w,1);
        }
        return image;
    }

    private static class Body {
        final Bitmap image,shadow;
        Body(AssetManager assets,int model,int sample)throws IOException {
            image=body(assets,model,sample);
            int w=480,h=Math.round(w*image.getHeight()/(float)image.getWidth());
            Bitmap mask=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            new Canvas(mask).drawBitmap(image,null,new Rect(0,0,w,h),filtered());
            Paint p=new Paint();p.setMaskFilter(new BlurMaskFilter(15,BlurMaskFilter.Blur.NORMAL));
            shadow=mask.extractAlpha(p,null);mask.recycle();
            image.prepareToDraw();
        }
    }

    /** Each instance belongs to one render thread. Preview uses half-resolution
     * bodies. Export retains only the current body for consecutive photos. */
    public static final class Materials {
        private final AssetManager assets;
        private final Body[] bodies=new Body[SOURCES.length];
        private final boolean preview;
        private Bitmap wood;
        private int sample;
        public Materials(AssetManager assets,boolean preview){this.assets=assets;this.preview=preview;}
        public void load(int model,int edge,boolean walnut)throws IOException {
            int rate=preview||edge<=1080?2:1;
            if(bodies[model]==null||sample!=rate){
                if(!preview)release();
                bodies[model]=new Body(assets,model,rate);sample=rate;
            }
            if(walnut&&wood==null)try(InputStream in=assets.open("camera/walnut.png")){
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=preview?2:1;
                wood=BitmapFactory.decodeStream(in,null,options);
                if(wood==null)throw new IOException("无法读取胡桃木纹理");
                wood.prepareToDraw();
            }
        }
        Bitmap wood(){return wood;}
        void release(){
            for(int i=0;i<bodies.length;i++)if(bodies[i]!=null){
                bodies[i].image.recycle();bodies[i].shadow.recycle();bodies[i]=null;
            }
            if(wood!=null){wood.recycle();wood=null;}
        }
    }

    private static void background(Canvas c,RectF box,Bitmap wood,Bitmap frost,int[] v){
        Paint p=filtered();
        float w=box.width(),h=box.height();
        switch(v[DESK]){
            case 0:if(frost!=null)c.drawBitmap(frost,null,box,p);else c.drawColor(0xff343b38);break;
            case 1:c.drawColor(Color.WHITE);break;
            case 2:c.drawColor(0xff101012);break;
            case 3:c.drawBitmap(wood,null,box,p);break;
        }
        if(v[LIGHT]==0||v[DESK]==1)return;
        int tint=v[DESK]==3?0xffffd3a6:0xfff6f5f1;
        p.setShader(new RadialGradient(w*.02f,h*.02f,w*.84f,tint,tint&0xffffff,Shader.TileMode.CLAMP));
        p.setAlpha(v[LIGHT]*11/10);c.drawRect(box,p);
        p.setShader(new LinearGradient(0,0,w,h,0x00000000,0xff000000,Shader.TileMode.CLAMP));
        p.setAlpha(v[LIGHT]);c.drawRect(box,p);
    }
    public static Bitmap render(Materials mat,Bitmap photo,int edge,int[] v)throws IOException {
        mat.load(v[MODEL],edge,v[DESK]==3);
        int[] d=dimensions(photo,edge);
        Bitmap frost=v[DESK]==0?backdrop(photo):null;
        try {
            Bitmap result=Bitmap.createBitmap(d[0],d[1],Bitmap.Config.ARGB_8888);
            try {
                draw(new Canvas(result),mat,photo,v,d[0],d[1],frost);
                return result;
            } catch(RuntimeException|OutOfMemoryError failure) {
                result.recycle();
                throw failure;
            }
        } finally {
            if(frost!=null)frost.recycle();
        }
    }

    public static void draw(Canvas canvas,Materials mat,Bitmap photo,int[] v,int width,int height,Bitmap frost) {
        boolean vertical=portrait(photo);
        int imageEdge=vertical?height:width;
        int extent=vertical?width:height;
        int division=Math.min(extent-1,Math.max(1,Math.round(imageEdge*2/3f)));
        RectF cameraArea=vertical?new RectF(0,0,division,height):new RectF(0,0,width,division);
        RectF photoArea=vertical?new RectF(division,0,width,height):new RectF(0,division,width,height);
        Paint paint=filtered();
        int saved=canvas.save();
        canvas.clipRect(cameraArea);
        background(canvas,cameraArea,mat.wood,frost,v);

        int model=v[MODEL];
        Body body=mat.bodies[model];
        Rect crop=SOURCES[model].crop;
        float scale=Math.min(imageEdge*v[SIZE]/100f/crop.width(),division*.92f/crop.height());
        float bodyWidth=crop.width()*scale,bodyHeight=crop.height()*scale;
        float x=(cameraArea.width()-(vertical?bodyHeight:bodyWidth))/2;
        float y=(cameraArea.height()-(vertical?bodyWidth:bodyHeight))*v[Y]/100;
        Matrix placement=new Matrix();
        placement.setScale(scale,scale);
        if(vertical){
            // The handgrip sits on the right in the rear view. Rotate it to the top.
            placement.postRotate(-90);
            placement.postTranslate(x,y+bodyWidth);
        }else{
            placement.postTranslate(x,y);
        }
        RectF bodyRect=new RectF(0,0,crop.width(),crop.height());
        if(v[SHADE]>0){
            paint.setColor(Color.BLACK);
            paint.setAlpha(255*v[SHADE]/100);
            float expandX=crop.width()*(body.shadow.getWidth()/480f-1)/2;
            float expandY=(body.shadow.getHeight()*crop.width()/480f-crop.height())/2;
            RectF shadow=new RectF(-expandX,-expandY,crop.width()+expandX,crop.height()+expandY);
            int shadowSave=canvas.save();
            canvas.translate(bodyWidth*.018f,bodyWidth*.035f);
            canvas.concat(placement);
            canvas.drawBitmap(body.shadow,null,shadow,paint);
            canvas.restoreToCount(shadowSave);
            paint.setAlpha(255);
        }
        int bodySave=canvas.save();
        canvas.concat(placement);
        canvas.drawBitmap(body.image,null,bodyRect,paint);
        canvas.restoreToCount(bodySave);

        RectF screen=new RectF(SOURCES[model].screen);
        screen.offset(-crop.left,-crop.top);
        placement.mapRect(screen);
        drawScreen(canvas,photo,screen,paint);
        canvas.restoreToCount(saved);

        paint.setColor(Color.WHITE);
        canvas.drawRect(photoArea,paint);
        canvas.drawBitmap(photo,null,photoArea,paint);
    }

    private static void drawScreen(Canvas canvas,Bitmap photo,RectF screen,Paint paint) {
        float scale=Math.max(screen.width()/photo.getWidth(),screen.height()/photo.getHeight());
        float width=photo.getWidth()*scale,height=photo.getHeight()*scale;
        RectF full=new RectF(screen.centerX()-width/2,screen.centerY()-height/2,
                screen.centerX()+width/2,screen.centerY()+height/2);
        int saved=canvas.save();
        canvas.clipRect(screen);
        paint.setColor(0xff08090a);
        canvas.drawRect(screen,paint);
        canvas.drawBitmap(photo,null,full,paint);
        paint.setShader(new LinearGradient(screen.left,screen.top,screen.right,screen.bottom,
                0x2bffffff,0x00ffffff,Shader.TileMode.CLAMP));
        canvas.drawRect(screen,paint);
        paint.setShader(null);
        canvas.restoreToCount(saved);
    }
}
