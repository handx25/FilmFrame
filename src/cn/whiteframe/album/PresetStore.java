package cn.whiteframe.album;

import android.content.Context;
import android.graphics.*;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Atomic named presets, with an independent private PNG for every image preset. */
public final class PresetStore {
    private final File directory;
    public PresetStore(Context context){directory=new File(context.getFilesDir(),"presets");}
    private JSONArray read(){try{AtomicFile file=new AtomicFile(new File(directory,"presets.json"));return new JSONArray(new String(file.readFully(),StandardCharsets.UTF_8));}catch(Exception e){return new JSONArray();}}
    public synchronized List<JSONObject> list(int kind){List<JSONObject> result=new ArrayList<>();JSONArray array=read();for(int i=0;i<array.length();i++){JSONObject item=array.optJSONObject(i);if(item!=null&&item.optInt("kind",-1)==kind&&(kind!=0||item.optInt("mode")==2))result.add(item);}return result;}
    private void write(JSONArray array) throws IOException {if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create preset directory");AtomicFile file=new AtomicFile(new File(directory,"presets.json"));FileOutputStream out=null;try{out=file.startWrite();out.write(array.toString().getBytes(StandardCharsets.UTF_8));file.finishWrite(out);}catch(IOException e){if(out!=null)file.failWrite(out);throw e;}}
    private File imageFile(JSONObject preset){String id=preset.optString("id","");try{UUID.fromString(id);}catch(Exception e){return null;}return new File(directory,id+".png");}
    public synchronized void save(int kind,String name,JSONObject settings,Bitmap image) throws Exception {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create preset directory");JSONObject item=new JSONObject(settings.toString());item.put("kind",kind).put("name",name).put("id",UUID.randomUUID().toString()).put("image",image!=null);File imagePath=imageFile(item);boolean committed=false;
        try{if(image!=null)writeBitmap(imagePath,image);JSONArray before=read(),after=new JSONArray();List<JSONObject> replaced=new ArrayList<>();for(int i=0;i<before.length();i++){JSONObject old=before.optJSONObject(i);if(old==null)continue;if(old.optInt("kind",-1)==kind&&old.optString("name").equals(name)&&(kind!=0||old.optInt("mode")==2))replaced.add(old);else after.put(old);}after.put(item);write(after);committed=true;for(JSONObject old:replaced){File oldImage=imageFile(old);if(oldImage!=null)new AtomicFile(oldImage).delete();}}finally{if(!committed&&imagePath!=null)new AtomicFile(imagePath).delete();}
    }
    public synchronized Bitmap image(JSONObject preset) throws IOException {File file=imageFile(preset);if(file==null||!preset.optBoolean("image"))throw new IOException("Missing preset image");try(FileInputStream input=new AtomicFile(file).openRead()){Bitmap bitmap=BitmapFactory.decodeStream(input);if(bitmap==null)throw new IOException("Cannot decode preset image");return bitmap;}}
    public synchronized void remove(JSONObject preset) throws IOException {JSONArray before=read(),after=new JSONArray();for(int i=0;i<before.length();i++){JSONObject item=before.optJSONObject(i);if(item!=null&&!item.optString("id").equals(preset.optString("id")))after.put(item);}write(after);File image=imageFile(preset);if(image!=null)new AtomicFile(image).delete();}
    public static void writeBitmap(File target,Bitmap bitmap) throws IOException {AtomicFile file=new AtomicFile(target);FileOutputStream out=null;try{out=file.startWrite();if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Cannot save image");file.finishWrite(out);}catch(IOException e){if(out!=null)file.failWrite(out);throw e;}}
}
