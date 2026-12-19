package cn.whiteframe.album;

import android.content.ContentResolver;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.*;

/** Reads only the supplied original's EXIF; absent values remain empty. */
public final class CameraMetadata {
    public static final CameraMetadata EMPTY=new CameraMetadata("","","","","","","");
    public final String make,model,focal,aperture,exposure,iso,date,lens;
    public CameraMetadata(String make,String model,String focal,String aperture,String exposure,String iso,String date){this(make,model,focal,aperture,exposure,iso,date,"");}
    private CameraMetadata(String make,String model,String focal,String aperture,String exposure,String iso,String date,String lens){this.lens=clean(lens);this.make=clean(make);this.model=clean(model);this.focal=clean(focal);this.aperture=clean(aperture);this.exposure=clean(exposure);this.iso=clean(iso);this.date=clean(date);}
    public static CameraMetadata read(ContentResolver resolver,Uri uri){
        try(InputStream in=resolver.openInputStream(uri)){
            if(in==null)return EMPTY;ExifInterface exif=new ExifInterface(in);
            double focal=exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH,0),aperture=exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER,0),exposure=exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME,0);
            String iso=clean(exif.getAttribute("PhotographicSensitivity"));if(iso.isEmpty())iso=clean(exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS));
            try{if(Integer.parseInt(iso)<=0)iso="";}catch(NumberFormatException ignored){iso="";}
            String time=clean(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL));if(time.isEmpty())time=clean(exif.getAttribute(ExifInterface.TAG_DATETIME));
            return new CameraMetadata(exif.getAttribute(ExifInterface.TAG_MAKE),exif.getAttribute(ExifInterface.TAG_MODEL),positive(focal)?number(focal)+"mm":"",positive(aperture)?"f/"+number(aperture):"",shutter(exposure),iso.isEmpty()?"":"ISO"+iso,date(time),exif.getAttribute("LensModel"));
        }catch(Exception ignored){return EMPTY;}
    }
    static CameraMetadata custom(String[] values,String date){
        return new CameraMetadata(values[0],values[1],unit(values[2],"mm",false),unit(values[3],"f/",true),
                unit(values[4],"s",false),unit(values[5],"ISO",true),date);
    }
    private static String unit(String value,String unit,boolean prefix){
        String x=clean(value);
        if(x.isEmpty()||x.toLowerCase(Locale.ROOT).contains(unit.toLowerCase(Locale.ROOT)))return x;
        return prefix?unit+x:x+unit;
    }
    public String camera(){if(make.isEmpty())return model;if(model.isEmpty()||model.equalsIgnoreCase(make))return make;return model.toLowerCase(Locale.ROOT).startsWith(make.toLowerCase(Locale.ROOT))?model:make+"  "+model;}
    public String parameters(){return join(focal,aperture,exposure,iso);}
    public String summary(){String camera=camera(),params=parameters();return camera.isEmpty()?params:params.isEmpty()?camera:camera+"\n"+params;}
    private static String join(String... values){StringBuilder b=new StringBuilder();for(String value:values)if(!value.isEmpty()){if(b.length()>0)b.append("   ");b.append(value);}return b.toString();}
    private static boolean positive(double value){return Double.isFinite(value)&&value>0;}
    private static String number(double value){return String.format(Locale.ROOT,"%.1f",value).replaceAll("\\.0$","");}
    private static String shutter(double value){if(!positive(value))return "";if(value<1){long denominator=Math.round(1/value);if(denominator>0&&Math.abs(1.0/denominator-value)<value*.03)return "1/"+denominator+"s";}return number(value)+"s";}
    private static String date(String text){if(text.isEmpty())return "";try{SimpleDateFormat parser=new SimpleDateFormat("yyyy:MM:dd HH:mm:ss",Locale.ROOT);parser.setLenient(false);java.text.ParsePosition pos=new java.text.ParsePosition(0);Date value=parser.parse(text,pos);if(value==null||pos.getIndex()!=text.length())return "";return new SimpleDateFormat("yyyy.MM.dd HH:mm",Locale.ROOT).format(value);}catch(Exception ignored){return "";}}
    private static String clean(String value){return value==null?"":value.replaceAll("[\\p{Cntrl}]"," ").replaceAll("\\s+"," ").trim();}
}
