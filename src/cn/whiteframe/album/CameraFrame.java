package cn.whiteframe.album;

import android.content.res.AssetManager;
import android.graphics.*;
import android.os.Bundle;
import java.io.*;
import java.util.Locale;

/** Precropped transparent bodies. LCD coordinates remain in original photo space. */
public final class CameraFrame {
    // Keep the Sony indices stable for settings restored from the previous build.
    static final String[] MODELS={
        "Sony α7R IV","Sony RX100 VI","Nikon Z6III","Nikon Z8","Nikon Z30","LUMIX S5M2","Sony α7C II 黑色","Sony α7C II 银色","Sony α7C 黑色","Sony α7C 银色","Sony α7R III","Sony α7R V","Sony α7R VI","Nikon Z7II","Nikon Z5II","RICOH GR III","RICOH GR IV","Sony α7M4","Sony α7M5","Nikon Z50II","Canon EOS 90D"
    };
    static final String[] FINISH={"毛玻璃","纯白","哑光黑","胡桃木","米白色"};
    static final String[] KEYS={"body","size","y","desk","light","shade","info","font","inset","style"};
    static final int[] DEFAULT={-1,65,50,0,70,50,0,80,500,0};
    static final int MODEL=0,SIZE=1,Y=2,DESK=3,LIGHT=4,SHADE=5,INFO=6,FONT=7,INSET=8,STYLE=9;
    static final String[] BRANDS={"Sony","Nikon","LUMIX","RICOH","Canon"};
    static final int[][] GROUPS={{10,0,11,12,8,6,17,18,1},{14,2,13,3,4,19},{5},{15,16},{20}};
    public static String params(CameraMetadata m,String[] overrides){
        String[] fields={m.aperture,m.exposure,m.iso};
        StringBuilder out=new StringBuilder();
        for(int i=0;i<3;i++){
            String s=overrides!=null&&overrides[i+3]!=null&&!overrides[i+3].isEmpty()?overrides[i+3]:fields[i];
            s=s.trim().replaceFirst(i==0?"(?i)^f/? *":i==1?"(?i) *s$":"(?i)^iso *","").trim();
            if(s.isEmpty())continue;
            if(out.length()>0)out.append(" · ");
            out.append(i==0?"f/"+s:i==1?s+" s":"ISO "+s);
        }
        return out.toString();
    }

    static boolean grouped(int[] v){return v.length>STYLE&&v[INFO]!=0&&v[STYLE]==1;}
    private static String value(String[] edits,int i,String fallback){
        return edits!=null&&edits.length>i&&edits[i]!=null&&!edits[i].trim().isEmpty()?edits[i].trim().replaceAll("[\\r\\n]+"," "):fallback;
    }
    static String caption(CameraMetadata m,String[] edits,int[] v){
        String exposure=params(m,edits);
        if(!grouped(v))return exposure;
        String focal=value(edits,2,m.focal).replaceFirst("(?i) *mm$","").trim();
        if(!focal.isEmpty())exposure=focal+"mm"+(exposure.isEmpty()?"":" · "+exposure);
        return value(edits,0,m.lens)+"\n"+exposure.replace(" · ","   ").replace("ISO ","ISO").replace("f/","F").replace(" s","")+"\n"+value(edits,1,"");
    }
    private static void drawCard(Materials mat,Canvas c,int[] v,String info,float edge,float cx,float cy,float w,boolean portrait){
        String model=MODELS[v[MODEL]].replace(" 黑色","").replace(" 银色","");
        int split=model.indexOf(' ');
        String[] rows=info.split("\n",-1);
        String[] lines={model.substring(0,split).toUpperCase(java.util.Locale.ROOT),model.substring(split+1),
            rows.length>1?rows[0]:"",rows.length>1?rows[1]:info,rows.length>2?rows[2]:""};
        float[] sizes={.72f,1.24f,.75f,.84f,.71f};
        float font=edge*.00031f*Math.min(150,v[FONT]),total=0;
        for(int i=0;i<5;i++)if(!lines[i].isEmpty())total+=sizes[i]+.46f;
        font=Math.min(font,edge*(portrait?.205f:.41f)/total);
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean light=v[DESK]==1||v[DESK]==4;
        pen.setColor(light?0xff353a36:Color.WHITE);pen.setTextAlign(Paint.Align.CENTER);
        pen.setStrokeWidth(Math.max(1,edge*.001f));pen.setAlpha(110);
        if(portrait)c.drawLine(cx-w*.32f,cy-edge*.126f,cx+w*.32f,cy-edge*.126f,pen);
        else c.drawLine(cx-w*.55f,cy-edge*.18f,cx-w*.55f,cy+edge*.18f,pen);
        if(v[DESK]==0)pen.setShadowLayer(edge*.004f,0,1,0xb0000000);
        float y=cy-total*font/2;
        for(int i=0;i<5;i++){
            if(lines[i].isEmpty())continue;
            boolean strong=i==1||i==3;
            pen.setAlpha(strong?255:222);
            pen.setTypeface(strong?mat.bold:mat.regular);
            pen.setTextSize(font*sizes[i]);
            pen.setTextSize(pen.getTextSize()*Math.min(1,w*.94f/Math.max(1,pen.measureText(lines[i]))));
            float h=font*(sizes[i]+.46f);
            c.drawText(lines[i],cx,y+(h-pen.ascent()-pen.descent())/2,pen);y+=h;
        }
    }

    static int detect(CameraMetadata data){
        if(data==null)return -1;
        String make=data.make.toUpperCase(Locale.ROOT);
        String model=data.model.toUpperCase(Locale.ROOT).replace('Α','A').replace("Ⅲ","III").replace("Ⅱ","II").replace("Ⅳ","IV").replace("Ⅴ","V").replace("Ⅵ","VI").replaceAll("[^A-Z0-9]","");
        if(make.isEmpty()||make.contains("SONY")){
            switch(model.replaceFirst("^(SONY)","")){
                case "ILCE7RM4A": case "ILCE7RM4": case "A7RIV": case "A7RIVA": case "A7R4": case "A7R4A": return 0;
                case "DSCRX100M6": case "RX100VI": case "RX100M6": return 1;
                case "ILCE7CM2": case "A7CII": case "A7C2": case "A7CM2": return 6;
                case "ILCE7C": case "A7C": return 8;
                case "ILCE7RM3A": case "ILCE7RM3": case "A7RIII": case "A7RIIIA": case "A7R3": return 10;
                case "ILCE7RM5": case "A7RV": case "A7R5": return 11;
                case "ILCE7RM6": case "A7RVI": case "A7R6": return 12;
                case "ILCE7M4": case "A7M4": case "A7IV": return 17;
                case "ILCE7M5": case "A7M5": case "A7V": return 18;
            }
        }
        if(make.isEmpty()||make.contains("NIKON")){
            switch(model.replaceFirst("^(NIKON)","")){
                case "Z6III": case "Z63": return 2;
                case "Z8": return 3;
                case "Z30": return 4;
                case "Z7II": case "Z72": return 13;
                case "Z5II": case "Z52": return 14;
                case "Z50II": case "Z502": return 19;
            }
        }
        if(make.isEmpty()||make.contains("PANASONIC")||make.contains("LUMIX")){
            switch(model.replaceFirst("^(PANASONIC|LUMIX)","")){
                case "DCS5M2": case "S5M2": case "S5II": return 5;
            }
        }
        if(make.isEmpty()||make.contains("RICOH")){
            switch(model.replaceFirst("^(RICOH)","")){
                case "GRIII": case "GR3": return 15;
                case "GRIV": case "GR4": return 16;
            }
        }
        if(make.isEmpty()||make.contains("CANON")){
            switch(model.replaceFirst("^(CANON)","")){
                case "EOS90D": case "90D": return 20;
            }
        }
        return -1;
    }
    private static final int[] DISPLAY_KEYS={SIZE,Y,DESK,LIGHT,SHADE,INFO,FONT,INSET,STYLE};
    static void copyAppearance(int[] source,Bundle target){
        int[] local=read(target);
        for(int key:DISPLAY_KEYS)local[key]=source[key];
        target.putIntArray("bodySettings",local);
    }

    static int[] read(Bundle state) {
        int[] values=state.getIntArray("bodySettings");
        int[] settings=DEFAULT.clone();
        if(values!=null)System.arraycopy(values,0,settings,0,Math.min(values.length,settings.length));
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
        BodySource(String file,Rect crop,Rect screen){
            this.asset="camera/"+file;
            this.crop=crop;
            this.screen=screen;
        }
    }
    private static final BodySource[] SOURCES={
        new BodySource("a7.png", new Rect(292,658,2708,2342),new Rect(697,1383,1748,2172)),
        new BodySource("rx.png", new Rect(326,384,2660,1728),new Rect(632,571,2012,1611)),
        new BodySource("nikon-z6iii.png",new Rect(348,156,1718,1116),new Rect(546,592,1182,1020)),
        new BodySource("nikon-z8.png",new Rect(340,62,1726,1136),new Rect(541,590,1140,989)),
        new BodySource("nikon-z30.png",new Rect(384,354,1742,1128),new Rect(563,620,1205,1049)),
        new BodySource("lumix-s5ii.png",new Rect(0,316,2450,2162),new Rect(401,1294,1543,2059)),
        new BodySource("a7cii-b.png",new Rect(60,216,740,584),new Rect(176,342,494,556)),
        new BodySource("a7cii-s.png",new Rect(60,216,740,584),new Rect(176,342,494,556)),
        new BodySource("a7c-b.png",new Rect(64,102,562,366),new Rect(151,179,375,347)),
        new BodySource("a7c.png",new Rect(64,102,562,366),new Rect(151,179,375,347)),
        new BodySource("a7riii.png",new Rect(56,56,568,414),new Rect(140,213,366,383)),
        new BodySource("a7rv.png",new Rect(50,54,576,416),new Rect(120,207,372,376)),
        new BodySource("a7rvi.png",new Rect(48,54,578,416),new Rect(119,207,371,376)),
        new BodySource("nikon-z7ii.png",new Rect(348,126,1724,1116),new Rect(534,588,1185,1022)),
        new BodySource("nikon-z5ii.png",new Rect(340,126,1724,1120),new Rect(543,588,1210,1035)),
        new BodySource("gr-iii.png",new Rect(13,9,581,341),new Rect(47,84,386,310)),
        new BodySource("gr-iv.png",new Rect(72,64,406,252),new Rect(88,101,285,233)),
        new BodySource("a7m4.png",new Rect(42,54,576,420),new Rect(131,220,368,379)),
        new BodySource("a7m5.png",new Rect(45,50,583,420),new Rect(121,205,377,376)),
        new BodySource("nikon-z50ii.png",new Rect(314,116,1740,1122),new Rect(539,570,1233,1039)),
        new BodySource("canon-90d.png",new Rect(287,300,2773,2154),new Rect(670,1185,1790,1943))
    };
    private static Paint filtered(){return new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);}

    private static Bitmap body(AssetManager assets,int model,int sample)throws IOException {
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inSampleSize=sample;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=assets.open(SOURCES[model].asset)){
            Bitmap image=BitmapFactory.decodeStream(in,null,options);
            if(image==null)throw new IOException(SOURCES[model].asset);
            return image;
        }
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
        private final Typeface regular,bold;
        public Materials(AssetManager assets,boolean preview){this(assets,preview,null);}
        public Materials(AssetManager assets,boolean preview,AppTypography fonts){
            this.assets=assets;this.preview=preview;
            regular=fonts==null?Typeface.DEFAULT:fonts.latin(false);
            bold=fonts==null?Typeface.DEFAULT_BOLD:fonts.latin(true);
        }
        public void load(int model,int edge,boolean walnut)throws IOException {
            if(model>=0){
            int rate=SOURCES[model].crop.width()<900?1:(preview||edge<=1080?2:1);
            if(bodies[model]==null||(!preview&&sample!=rate)){
                if(!preview)release();
                bodies[model]=new Body(assets,model,rate);sample=rate;
            }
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
            case 4:c.drawColor(0xfff5f0e5);return;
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
        return render(mat,photo,edge,v,"");
    }
    public static Bitmap render(Materials mat,Bitmap photo,int edge,int[] v,String info)throws IOException {
        mat.load(v[MODEL],edge,v[DESK]==3);
        int[] d=dimensions(photo,edge);
        Bitmap frost=v[DESK]==0?backdrop(photo):null;
        try {
            Bitmap result=Bitmap.createBitmap(d[0],d[1],Bitmap.Config.ARGB_8888);
            try {
                draw(new Canvas(result),mat,photo,v,d[0],d[1],frost,info);
                return result;
            } catch(RuntimeException|OutOfMemoryError failure) {
                result.recycle();
                throw failure;
            }
        } finally {
            if(frost!=null)frost.recycle();
        }
    }

    // Distances are measured in thousandths of the photo panel's long side.
    static int[] limits(int[] v,boolean vertical){
        if(v[MODEL]<0||grouped(v))return new int[]{150,100};
        Rect crop=SOURCES[v[MODEL]].crop;
        double ratio=crop.height()/(double)crop.width();
        double width=Math.min(v[SIZE]/100.,(2./3)*.92/ratio);
        double free=(vertical?1:2./3)-(vertical?width:width*ratio);
        int maxFont=Math.min(150,(int)Math.floor((free/2-.008)/.000558));
        double gap=Math.max(.007+maxFont*.000558,free*Math.min(v[Y],100-v[Y])/100.);
        return new int[]{maxFont,Math.max(0,(int)Math.floor(1000*(gap-.006-.000558*Math.min(v[FONT],maxFont))))};
    }
    public static void draw(Canvas canvas,Materials mat,Bitmap photo,int[] v,int width,int height,Bitmap frost,String info) {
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
        if(model>=0){
        Body body=mat.bodies[model];
        Rect crop=SOURCES[model].crop;
        boolean show=v.length>FONT&&v[INFO]!=0;
        int[] limits=show?limits(v,vertical):null;
        float font=show?imageEdge*.036f*Math.min(v[FONT],limits[0])/100:0;
        float pad=show?imageEdge*Math.min(v.length>INSET?v[INSET]:500,limits[1])/1000f:0;
        boolean card=grouped(v);
        float scale=Math.min(imageEdge*(card?Math.min(65,v[SIZE]):v[SIZE])/100f/crop.width(),division*.92f/crop.height());
        float bodyWidth=crop.width()*scale,bodyHeight=crop.height()*scale;
        float x=(cameraArea.width()-(vertical?bodyHeight:bodyWidth))/2;
        float free=cameraArea.height()-(vertical?bodyWidth:bodyHeight);
        float safe=show?imageEdge*(.006f+.036f*limits[0]*.0155f)+imageEdge*.001f:0;
        float y=Math.max(safe,Math.min(free-safe,free*v[Y]/100));
        if(card){
            float gap=.025f+.00045f*Math.min(100,v[INSET]);
            if(vertical){
                y=Math.max(0,free-imageEdge*(.26f+gap))*v[Y]/100f;
                drawCard(mat,canvas,v,info,imageEdge,cameraArea.centerX(),y+bodyWidth+imageEdge*(gap+.126f),imageEdge*.49f,true);
            }else{
                float w=imageEdge*(.94f-gap)-bodyWidth;
                x=imageEdge*.025f;
                y=free*v[Y]/100;
                drawCard(mat,canvas,v,info,imageEdge,x+bodyWidth+gap*imageEdge+w*.55f,cameraArea.centerY(),w,false);
            }
        }else if(show){
            Paint ink=filtered();ink.setTypeface(mat.bold);ink.setTextAlign(Paint.Align.CENTER);
            ink.setColor((v[DESK]==1||v[DESK]==4)?0xff424542:Color.WHITE);
            if(v[DESK]==0)ink.setShadowLayer(imageEdge*.005f,0,1,0xff222222);
            String[] lines={MODELS[model].replace(" 黑色","").replace(" 银色",""),info};
            for(int i=0;i<2;i++){
                if(lines[i].isEmpty())continue;
                ink.setTextSize(font*(i==0?1:.77f));
                ink.setTextSize(ink.getTextSize()*Math.min(1,cameraArea.width()*.92f/ink.measureText(lines[i])));
                float center=i==0?pad+font*.78f:cameraArea.height()-pad-font*.60f;
                canvas.drawText(lines[i],cameraArea.centerX(),center-(ink.ascent()+ink.descent())/2,ink);
            }
        }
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
        }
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
