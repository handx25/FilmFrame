import cn.whiteframe.album.*;
import android.graphics.*;
import android.net.Uri;
import android.content.*;
import android.widget.*;
import android.view.*;
import android.media.ExifInterface;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, manifest=Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AndroidRuntimeTest {
    private Object invokeBorder(MainActivity a) throws Exception {java.lang.reflect.Method m=MainActivity.class.getDeclaredMethod("effectiveBorderPercent");m.setAccessible(true);return m.invoke(a);}
    private void openSquare(MainActivity a){ViewGroup root=a.findViewById(android.R.id.content);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:1").performClick();root.findViewWithTag("nav:0").performClick();}
    @Before public void mountBundledFontsForStandaloneRunner() throws Exception {
        // The standalone harness has no Gradle resource APK; mount the same assets.
        android.content.res.AssetManager assets=RuntimeEnvironment.getApplication().getAssets();
        try(InputStream existing=assets.open("fonts/FilmFrameSC-Regular.ttf")) {return;} catch(FileNotFoundException standalone) { }
        java.lang.reflect.Method add=android.content.res.AssetManager.class.getMethod("addAssetPath",String.class);
        assertTrue(((Integer)add.invoke(assets,new File("build/FilmFrame-1.11.2.apk").getAbsolutePath().replace('\\','/')))>0);
        try(InputStream stream=assets.open("fonts/FilmFrameSC-Regular.ttf")) {assertTrue(stream.read()>=0);}
    }
    @Test public void bundledChineseAndLatinFontsApplyToDynamicLabels() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();AppTypography fonts=(AppTypography)field(activity,"typography");
            assertNotEquals(fonts.chinese(false),fonts.latin(false));assertNotEquals(fonts.latin(false),fonts.latin(true));
            android.text.Spanned text=(android.text.Spanned)fonts.format("画布 FilmFrame 1080",false);
            AppTypography.FontSpan[] han=text.getSpans(0,1,AppTypography.FontSpan.class),english=text.getSpans(3,4,AppTypography.FontSpan.class);
            assertEquals(1,han.length);assertEquals(1,english.length);assertSame(fonts.chinese(false),han[0].font);assertSame(fonts.latin(false),english[0].font);
            android.text.TextPaint paint=new android.text.TextPaint();paint.setFakeBoldText(true);english[0].updateDrawState(paint);assertFalse(paint.isFakeBoldText());assertSame(fonts.latin(false),paint.getTypeface());
            ViewGroup root=activity.findViewById(android.R.id.content);((SeekBar)root.findViewWithTag("margin")).setProgress(44);
            TextView changing=findText(root,"横向边框粗细  4.4");assertNotNull(changing);assertTrue(changing.getText() instanceof android.text.Spanned);
            assertTrue(((android.text.Spanned)changing.getText()).getSpans(0,changing.length(),AppTypography.FontSpan.class).length>=2);
        }
    }
    @Test public void landscapePortraitSquareAndTransparentExport() throws Exception {
        for(int[] shape:new int[][]{{400,300},{300,400},{400,400},{2000,50}}) {
            Bitmap source=Bitmap.createBitmap(shape[0],shape[1],Bitmap.Config.ARGB_8888); source.eraseColor(Color.RED);
            Bitmap result=FrameRenderer.render(source,28,6);
            assertEquals(1080,result.getWidth()); assertEquals(1080,result.getHeight());
            FrameGeometry g=new FrameGeometry(shape[0],shape[1],28,6);
            assertEquals(Color.WHITE,result.getPixel(0,0)); assertEquals(Color.WHITE,result.getPixel(1079,1079));
            assertEquals(Color.RED,result.getPixel(540,540));
            for(int b=1;b<=6;b++) { assertEquals(Color.BLACK,result.getPixel(g.left-b,540)); assertEquals(Color.BLACK,result.getPixel(540,g.top-b)); }
            assertEquals(Color.WHITE,result.getPixel(g.left-7,540));
            ByteArrayOutputStream jpg=new ByteArrayOutputStream(); assertTrue(result.compress(Bitmap.CompressFormat.JPEG,95,jpg));
            Bitmap decoded=BitmapFactory.decodeByteArray(jpg.toByteArray(),0,jpg.size()); assertEquals(1080,decoded.getWidth()); assertEquals(1080,decoded.getHeight());
            int center=decoded.getPixel(540,540); assertTrue(Color.red(center)>=250); assertTrue(Color.green(center)<5); assertTrue(Color.blue(center)<5);
            File out=new File("build/runtime-"+shape[0]+"x"+shape[1]+".jpg"); try(FileOutputStream stream=new FileOutputStream(out)) { stream.write(jpg.toByteArray()); }
            source.recycle(); result.recycle(); decoded.recycle();
        }
        Bitmap transparent=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
        Bitmap flat=FrameRenderer.render(transparent,28,6); assertEquals(Color.WHITE,flat.getPixel(540,540)); transparent.recycle(); flat.recycle();
    }
    @Test public void readsExifRotationAndBoundsMemory() throws Exception {
        Bitmap source=Bitmap.createBitmap(2400,1600,Bitmap.Config.ARGB_8888); source.eraseColor(Color.BLUE);
        File file=new File(RuntimeEnvironment.getApplication().getCacheDir(),"rotated.jpg");
        try(OutputStream out=new FileOutputStream(file)) { source.compress(Bitmap.CompressFormat.JPEG,95,out); } source.recycle();
        ExifInterface exif=new ExifInterface(file.getAbsolutePath()); exif.setAttribute(ExifInterface.TAG_ORIENTATION,"6"); exif.saveAttributes();
        Bitmap decoded=FrameRenderer.decode(RuntimeEnvironment.getApplication().getContentResolver(),Uri.fromFile(file),1080);
        assertTrue(decoded.getHeight()>decoded.getWidth()); assertTrue(Math.max(decoded.getWidth(),decoded.getHeight())<=2160); decoded.recycle();
    }
    @Test public void galleryWriterProducesRealJpegFile() throws Exception {
        Bitmap source=Bitmap.createBitmap(400,300,Bitmap.Config.ARGB_8888); source.eraseColor(Color.BLUE);
        Bitmap output=FrameRenderer.render(source,28,6);
        String name="FilmFrame_runtime_test.jpg";
        GalleryWriter.save(RuntimeEnvironment.getApplication(),output,name);
        File saved=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame/"+name);
        assertTrue(saved.isFile());
        try(InputStream bytes=new FileInputStream(saved)) { assertEquals(255,bytes.read()); assertEquals(216,bytes.read()); }
        Bitmap decoded=BitmapFactory.decodeFile(saved.getAbsolutePath()); assertEquals(1080,decoded.getWidth()); assertEquals(1080,decoded.getHeight());
        decoded.recycle(); output.recycle(); source.recycle();
    }
    @Test public void launchesAndImportButtonRequestsBatchImages() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();
            ViewGroup root=activity.findViewById(android.R.id.content);
            View importButton=root.findViewWithTag("action:add"); assertNotNull(importButton); importButton.performClick();
            Intent picker=Shadows.shadowOf(activity).getNextStartedActivity(); assertEquals(Intent.ACTION_OPEN_DOCUMENT,picker.getAction()); assertEquals("image/*",picker.getType()); assertTrue(picker.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));
            assertFalse(findButton(root,"导出").isEnabled());
        }
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void thumbnailNavigationPagesQualityAndBatchExport() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get(); ViewGroup root=activity.findViewById(android.R.id.content); layout(root,360,800);
            assertNull(findText(root,"离线处理，原图会保留")); assertNull(findText(root,"百分比以画布短边为基准，按每侧计算。\n黑边设为 0 即关闭；照片始终完整显示。")); assertNull(findText(root,"纯白背景 · 保持原图比例 · 居中放置")); assertNull(findText(root,"数值为输出长边；质量越高，文件通常越大。"));
            assertNull(findButton(root,"照片")); assertNull(root.findViewWithTag("nav:3")); assertEquals(3,((java.util.ArrayList<?>)field(activity,"navButtons")).size());
            assertNull(findText(root,"给照片一点留白")); assertNull(findButton(root,"‹ 上一张")); assertNull(findButton(root,"下一张 ›")); assertNull(findText(root,"高清导出")); assertFalse(hasOuterVerticalScroll(root));
            File first=fixture(activity,"photo-one.jpg",360,240,Color.rgb(75,120,102)); File second=fixture(activity,"photo-two.jpg",240,360,Color.rgb(109,140,169));
            byte[] firstBytes=java.nio.file.Files.readAllBytes(first.toPath()),secondBytes=java.nio.file.Files.readAllBytes(second.toPath());
            Uri firstUri=Uri.parse("content://photos/one"),secondUri=Uri.parse("content://photos/two");
            Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(firstUri,()->new ByteArrayInputStream(firstBytes));
            Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(secondUri,()->new ByteArrayInputStream(secondBytes));
            ClipData clip=ClipData.newRawUri("photos",firstUri); clip.addItem(new ClipData.Item(secondUri));
            Intent resultData=new Intent(); resultData.setClipData(clip);
            java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class); imported.setAccessible(true); imported.invoke(activity,101,android.app.Activity.RESULT_OK,resultData);
            layout(root,360,800); await(activity,()->((android.util.LruCache<?,?>)field(activity,"thumbnails")).size()>0&&field(activity,"previewBitmap")!=null);
            LinearLayout strip=(LinearLayout)field(activity,"strip"); assertEquals(4,strip.getChildCount()); assertFalse(strip.getChildAt(0) instanceof TextView); assertEquals(strip.getChildAt(0).getWidth(),strip.getChildAt(0).getHeight());
            strip.getChildAt(1).performClick(); await(activity,()->field(activity,"previewBitmap")!=null); assertEquals(1,field(activity,"index")); assertTrue(strip.getChildAt(1).isSelected());
            assertNotNull(root.findViewWithTag("remove:0")); assertNotNull(root.findViewWithTag("remove:1"));
            assertEquals(strip.getChildAt(0).getWidth(),root.findViewWithTag("action:add").getWidth()); assertEquals(strip.getChildAt(0).getHeight(),root.findViewWithTag("action:clear").getHeight());
            assertSame(root.findViewWithTag("action:add"),strip.getChildAt(2)); assertSame(root.findViewWithTag("action:clear"),strip.getChildAt(3));
            layout(root,360,800); saveScreenshot(root,"build/FilmFrame-v1113-photos.png");
            switchPage(root,0); ((SeekBar)root.findViewWithTag("border")).setProgress(0); ((SeekBar)root.findViewWithTag("margin")).setProgress(100);
            assertFalse(root.findViewWithTag("border:minus").isEnabled()); root.findViewWithTag("border:plus").performClick(); assertEquals(1,((SeekBar)root.findViewWithTag("border")).getProgress()); root.findViewWithTag("border:minus").performClick(); assertEquals(0,((SeekBar)root.findViewWithTag("border")).getProgress());
            root.findViewWithTag("margin:plus").performClick(); assertEquals(101,((SeekBar)root.findViewWithTag("margin")).getProgress()); root.findViewWithTag("margin:minus").performClick(); assertEquals(100,((SeekBar)root.findViewWithTag("margin")).getProgress());
            ((SeekBar)root.findViewWithTag("margin")).setProgress(((SeekBar)root.findViewWithTag("margin")).getMax()); assertFalse(root.findViewWithTag("margin:plus").isEnabled()); ((SeekBar)root.findViewWithTag("margin")).setProgress(100);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(100);
            assertNotNull(findText(root,"边框粗细  0.0")); assertNotNull(findText(root,"横向边框粗细  10.0")); layout(root,360,800); assertVisibleControlsFit(root,"page:0"); saveScreenshot(root,"build/FilmFrame-v1113-frame.png");
            switchPage(root,1); findButton(root,"4:5").performClick(); assertTrue(findButton(root,"4:5").isSelected()); root.findViewWithTag("background:1").performClick(); assertEquals(1,field(activity,"backgroundMode")); layout(root,360,800); saveScreenshot(root,"build/FilmFrame-v1113-black.png"); root.findViewWithTag("background:0").performClick(); assertEquals(0,field(activity,"backgroundMode")); findButton(root,"毛玻璃").performClick(); assertEquals(2,field(activity,"backgroundMode")); layout(root,360,800); assertVisibleControlsFit(root,"page:1"); saveScreenshot(root,"build/FilmFrame-v1113-canvas.png");
            root.findViewWithTag("borderColor:1").performClick(); ((SeekBar)root.findViewWithTag("border")).setProgress(10); assertEquals(1,field(activity,"borderColorMode"));  ((SeekBar)field(activity,"qualitySeek")).setProgress(79); findButton((View)field(activity,"exportSettings"),"低").performClick();
            assertNotNull(findText((View)field(activity,"exportSettings"),"JPG 输出质量  80")); assertTrue(((TextView)field(activity,"outputSummary")).getText().toString().startsWith("当前照片  864 × 1080 px  ·  JPG  ·  80")); layout(root,360,800); 
            Button export=findButton(root,"导出"); int[] screen=new int[2]; export.getLocationOnScreen(screen); assertTrue(screen[0]>180); assertTrue(screen[1]<100); saveScreenshot(root,"build/FilmFrame-v1113-export.png");
            root.findViewWithTag("sync:all").performClick();File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame"); java.util.Set<String> before=new java.util.HashSet<>(); if(folder.list()!=null) java.util.Collections.addAll(before,folder.list());
            java.lang.reflect.Method begin=MainActivity.class.getDeclaredMethod("beginExport"); begin.setAccessible(true); begin.invoke(activity); assertFalse(((SeekBar)field(activity,"qualitySeek")).isEnabled()); assertFalse(root.findViewWithTag("action:add").isEnabled()); assertFalse(root.findViewWithTag("action:clear").isEnabled()); assertFalse(root.findViewWithTag("remove:0").isEnabled()); assertFalse(root.findViewWithTag("borderColor:1").isEnabled()); await(activity,()->!((Boolean)field(activity,"busy")));
            int files=0; for(File saved:folder.listFiles()) if(!before.contains(saved.getName())) {BitmapFactory.Options info=new BitmapFactory.Options(); info.inJustDecodeBounds=true; BitmapFactory.decodeFile(saved.getAbsolutePath(),info); assertEquals(864,info.outWidth); assertEquals(1080,info.outHeight); assertEquals("image/jpeg",info.outMimeType); Bitmap actual=BitmapFactory.decodeFile(saved.getAbsolutePath()); int corner=actual.getPixel(0,0); assertTrue(Color.red(corner)>30&&Color.red(corner)<245); assertTrue(Color.green(corner)>30&&Color.green(corner)<245); FrameGeometry edge=new FrameGeometry(saved.getName().endsWith("0001.jpg")?360:240,saved.getName().endsWith("0001.jpg")?240:360,10.0,10.0,1.0,864,1080); int ring=actual.getPixel(edge.left-edge.border/2,540); assertEquals(0,((Double)invokeBorder(activity)).doubleValue(),0); actual.recycle(); files++;} assertEquals(2,files);
            android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog(); assertFalse(dialog instanceof android.app.AlertDialog); ViewGroup decor=(ViewGroup)dialog.getWindow().getDecorView(); assertNotNull(findText(decor,"已保存 2 张照片")); assertNotNull(findText(decor,"长边 1080 px  /  JPG")); assertNotNull(findText(decor,"JPG 输出质量 80"));
            layout(decor,320,380); saveScreenshot(decor,"build/FilmFrame-v1113-success.png"); findButton(decor,"完成").performClick(); assertFalse(dialog.isShowing());
            root.findViewWithTag("remove:0").performClick(); await(activity,()->field(activity,"previewBitmap")!=null); assertEquals(0,field(activity,"index"));
            assertEquals(1,((java.util.ArrayList<?>)field(activity,"photos")).size()); assertEquals(secondUri.toString(),((java.util.ArrayList<?>)field(activity,"photos")).get(0));
            root.findViewWithTag("remove:0").performClick(); assertEquals(0,((java.util.ArrayList<?>)field(activity,"photos")).size()); assertEquals(2,strip.getChildCount()); assertFalse(root.findViewWithTag("action:clear").isEnabled()); assertFalse(findButton(root,"导出").isEnabled()); assertTrue(root.findViewWithTag("action:add").isEnabled());
            imported.invoke(activity,101,android.app.Activity.RESULT_OK,resultData); await(activity,()->field(activity,"previewBitmap")!=null); assertEquals(2,((java.util.ArrayList<?>)field(activity,"photos")).size());
            root.findViewWithTag("action:clear").performClick(); android.app.Dialog confirm=org.robolectric.shadows.ShadowDialog.getLatestDialog(); assertNotNull(findText(confirm.getWindow().getDecorView(),"清空已选照片？")); View clearCard=confirm.getWindow().getDecorView();clearCard.measure(View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));clearCard.layout(0,0,320,clearCard.getMeasuredHeight());saveScreenshot(clearCard,"build/FilmFrame-v1113-clear-dialog.png"); findButton(confirm.getWindow().getDecorView(),"保留").performClick(); assertEquals(2,((java.util.ArrayList<?>)field(activity,"photos")).size());
            root.findViewWithTag("action:clear").performClick(); confirm=org.robolectric.shadows.ShadowDialog.getLatestDialog(); findButton(confirm.getWindow().getDecorView(),"清空").performClick(); assertEquals(0,((java.util.ArrayList<?>)field(activity,"photos")).size()); assertEquals(2,strip.getChildCount()); assertTrue(first.exists()); assertTrue(second.exists());
            layout(root,360,800); saveScreenshot(root,"build/FilmFrame-v1113-empty.png");

        }
    }
    @Test @Config(qualifiers="w320dp-h568dp-mdpi") public void smallPhoneKeepsEveryPageOnOneScreen() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get(); ViewGroup root=activity.findViewById(android.R.id.content); assertFalse(hasOuterVerticalScroll(root));
            for(int page=0;page<3;page++) { switchPage(root,page); layout(root,320,520); assertVisibleControlsFit(root,"page:"+page); int[] at=new int[2]; root.findViewWithTag("nav:"+page).getLocationOnScreen(at); assertTrue(at[1]<520); ViewGroup item=root.findViewWithTag("nav:"+page); View icon=item.getChildAt(0),text=item.getChildAt(2); assertTrue(Math.abs(icon.getLeft()+icon.getWidth()/2-text.getLeft()-text.getWidth()/2)<=1); }
            assertTrue(root.findViewWithTag("preview").getHeight()>40); saveScreenshot(root,"build/FilmFrame-v1113-small.png");
            SeekBar q=((SeekBar)field(activity,"qualitySeek")); q.setProgress(0); assertNotNull(findText((View)field(activity,"exportSettings"),"JPG 输出质量  1")); q.setProgress(99); assertNotNull(findText((View)field(activity,"exportSettings"),"JPG 输出质量  100"));
        }
    }
    @Test public void rectangularCanvasPercentagesAndNoBorderAreRealJpg() throws Exception {
        Bitmap source=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888); source.eraseColor(Color.RED);
        for(int ratio=0;ratio<CanvasSpec.LABELS.length;ratio++) {
            int[] d=CanvasSpec.dimensions(ratio,1080); Bitmap output=FrameRenderer.render(source,5.0,0.0,d[0],d[1]); FrameGeometry g=new FrameGeometry(300,200,5.0,0.0,d[0],d[1]); assertEquals(0,g.border);
            assertEquals(Color.WHITE,output.getPixel(g.left-1,d[1]/2)); assertEquals(Color.RED,output.getPixel(g.left,d[1]/2)); assertEquals(d[0],output.getWidth()); assertEquals(d[1],output.getHeight());
            GalleryWriter.save(RuntimeEnvironment.getApplication(),output,"FilmFrame_ratio_"+ratio+".jpg",80); output.recycle();
            File saved=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame/FilmFrame_ratio_"+ratio+".jpg"); BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true; BitmapFactory.decodeFile(saved.getAbsolutePath(),bounds); assertEquals(d[0],bounds.outWidth); assertEquals(d[1],bounds.outHeight);
        }
        Bitmap all=FrameRenderer.render(source,0.0,0.0,900,600); assertEquals(Color.RED,all.getPixel(0,0)); assertEquals(Color.RED,all.getPixel(899,599)); all.recycle(); source.recycle();
    }
    @Test public void albumPermissionRequestedOnceOnFirstOpenAndDenialStillAllowsPicker() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get(); org.robolectric.shadows.ShadowActivity.PermissionsRequest request=Shadows.shadowOf(activity).getLastRequestedPermission(); assertNotNull(request); assertEquals(103,request.requestCode);
            assertArrayEquals(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE,android.Manifest.permission.WRITE_EXTERNAL_STORAGE},request.requestedPermissions);
            activity.onRequestPermissionsResult(103,request.requestedPermissions,new int[]{-1,-1}); activity.findViewById(android.R.id.content).findViewWithTag("action:add").performClick(); assertEquals(Intent.ACTION_OPEN_DOCUMENT,Shadows.shadowOf(activity).getNextStartedActivity().getAction());
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {assertNull(Shadows.shadowOf(controller.get()).getLastRequestedPermission());}
    }
    @Test @Config(sdk=35) public void modernAlbumPermissionSupportsSelectedPhotos() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {assertNull(Shadows.shadowOf(controller.get()).getLastRequestedPermission());}
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.Manifest.permission.READ_MEDIA_IMAGES);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            org.robolectric.shadows.ShadowActivity.PermissionsRequest request=Shadows.shadowOf(controller.get()).getLastRequestedPermission(); assertNotNull(request); assertEquals(103,request.requestCode); assertArrayEquals(new String[]{android.Manifest.permission.READ_MEDIA_IMAGES,android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED},request.requestedPermissions);
        }
    }
    @Test public void whiteBlackAndFrostedBackgroundsExportWithSharpCenter() throws Exception {
        Bitmap source=Bitmap.createBitmap(240,360,Bitmap.Config.ARGB_8888); source.eraseColor(Color.RED);
        for(int mode=0;mode<3;mode++) {
            Bitmap output=FrameRenderer.render(source,10.0,0.0,480,600,mode); assertEquals(Color.RED,output.getPixel(240,300)); int corner=output.getPixel(0,0);
            if(mode==0) assertEquals(Color.WHITE,corner); if(mode==1) assertEquals(Color.BLACK,corner); if(mode==2) {assertTrue(Color.red(corner)>250); assertTrue(Color.green(corner)==0); assertTrue(Color.blue(corner)==0);}
            GalleryWriter.save(RuntimeEnvironment.getApplication(),output,"FilmFrame_background_"+mode+".jpg",95); output.recycle();
        }
        source.recycle(); Bitmap stripes=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888); for(int x=0;x<192;x++) for(int y=0;y<192;y++) stripes.setPixel(x,y,x/4%2==0?Color.RED:Color.BLUE);
        Bitmap frosted=FrostedBackground.create(stripes,192,192); assertTrue(frosted.getWidth()<=512&&frosted.getHeight()<=512); int a=frosted.getPixel(80,96),b=frosted.getPixel(84,96); assertTrue(Math.abs(Color.red(a)-Color.red(b))<40); assertTrue(Math.abs(Color.blue(a)-Color.blue(b))<40); stripes.recycle(); frosted.recycle();
    }
    private File fixture(MainActivity activity,String name,int width,int height,int color) throws Exception {
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888); Canvas c=new Canvas(bitmap); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(color); c.drawPaint(p); p.setColor(0xFFDCE6D9); c.drawCircle(width*.72f,height*.25f,width*.12f,p); p.setColor(0xFF294D40); Path hills=new Path(); hills.moveTo(0,height*.8f); hills.lineTo(width*.35f,height*.45f); hills.lineTo(width*.7f,height*.78f); hills.lineTo(width,height*.5f); hills.lineTo(width,height); hills.lineTo(0,height); hills.close(); c.drawPath(hills,p);
        File file=new File(activity.getCacheDir(),name); try(OutputStream out=new FileOutputStream(file)) {bitmap.compress(Bitmap.CompressFormat.JPEG,95,out);} bitmap.recycle(); return file;
    }
    private Object field(Object object,String name) throws Exception {java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name); f.setAccessible(true); return f.get(object);}
    private interface Condition {boolean ready() throws Exception;}
    private void await(MainActivity activity,Condition condition) throws Exception { for(int i=0;i<500;i++) {Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); if(condition.ready()) return; Thread.sleep(10);} fail("Background task did not complete; pending="+field(activity,"pendingThumbnails")+", failed="+field(activity,"failedThumbnails")); }
    private void layout(View root,int width,int height) {root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY)); root.layout(0,0,width,height);}
    private boolean hasOuterVerticalScroll(View view) {if(view instanceof ScrollView&&!"frameScroll".equals(view.getTag())&&!"watermarkScroll".equals(view.getTag())&&!"colorScroll".equals(view.getTag())&&!"canvasScroll".equals(view.getTag())&&!String.valueOf(view.getTag()).startsWith("bodyScroll:")) return true; if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) if(hasOuterVerticalScroll(((ViewGroup)view).getChildAt(i))) return true; return false;}
    private void assertVisibleControlsFit(ViewGroup root,String pageTag) {ViewGroup page=root.findViewWithTag(pageTag);assertEquals(View.VISIBLE,page.getVisibility());assertChildrenFitVertically(page,page);}
    private void assertChildrenFitVertically(ViewGroup group,ViewGroup page) {int[] origin=new int[2];page.getLocationOnScreen(origin);for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);if(child.getVisibility()!=View.VISIBLE)continue;int[] at=new int[2];child.getLocationOnScreen(at);assertTrue("Clipped control: "+child.getTag(),at[1]+child.getHeight()<=origin[1]+page.getHeight());if(child instanceof ViewGroup&&!(child instanceof ScrollView))assertChildrenFitVertically((ViewGroup)child,page);}}
    @Test public void exportsSelectedHdSizesWithProportionalFrame() throws Exception {
        Bitmap source=Bitmap.createBitmap(400,300,Bitmap.Config.ARGB_8888); source.eraseColor(Color.RED);
        for(int size:new int[]{2160,4096}) {
            Bitmap output=FrameRenderer.render(source,28,6,size); assertEquals(size,output.getWidth()); assertEquals(size,output.getHeight());
            FrameGeometry g=new FrameGeometry(400,300,28,6,size); assertEquals(Math.round(6*size/1080f),g.border);
            assertEquals(Color.BLACK,output.getPixel(g.left-1,size/2)); assertEquals(Color.WHITE,output.getPixel(g.left-g.border-1,size/2));
            GalleryWriter.save(RuntimeEnvironment.getApplication(),output,"FilmFrame_"+size+".jpg",100);
            File saved=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame/FilmFrame_"+size+".jpg");
            BitmapFactory.Options info=new BitmapFactory.Options(); info.inJustDecodeBounds=true; BitmapFactory.decodeFile(saved.getAbsolutePath(),info); assertEquals(size,info.outWidth); assertEquals(size,info.outHeight); assertEquals("image/jpeg",info.outMimeType);
            output.recycle();
        }
        source.recycle();
    }
    private TextView findText(View view,String text) {
        if(view instanceof TextView && ((TextView)view).getText().toString().equals(text)) return (TextView)view;
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) { TextView t=findText(((ViewGroup)view).getChildAt(i),text); if(t!=null) return t; }
        return null;
    }
    private void settleSwitches(View view) throws Exception {if(view instanceof MinimalSwitch){java.lang.reflect.Field field=MinimalSwitch.class.getDeclaredField("animator");field.setAccessible(true);android.animation.ValueAnimator animation=(android.animation.ValueAnimator)field.get(view);if(animation!=null)animation.end();}if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)settleSwitches(((ViewGroup)view).getChildAt(i));}
    private void saveScreenshot(View view,String path) throws Exception {
        settleSwitches(view);
        Bitmap screenshot=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888); view.draw(new Canvas(screenshot));
        try(OutputStream stream=new FileOutputStream(path)){screenshot.compress(Bitmap.CompressFormat.PNG,100,stream);} screenshot.recycle();
    }
    private Button findButton(View view,String text) {
        if(view instanceof Button && ((Button)view).getText().toString().equals(text)) return (Button)view;
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) { Button b=findButton(((ViewGroup)view).getChildAt(i),text); if(b!=null) return b; }
        return null;
    }
    private org.robolectric.android.controller.ActivityController<MainActivity> launchActivity() {
        org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);
        controller.get().findViewById(android.R.id.content).findViewWithTag("home:0").performClick();controller.get().findViewById(android.R.id.content).findViewWithTag("nav:0").performClick();((CompoundButton)controller.get().findViewById(android.R.id.content).findViewWithTag("equalSwitch")).setChecked(false);
        return controller;
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void quickIntroShowsVersionThenRevealsCompactEditor() throws Exception {
        android.os.Bundle restored=new android.os.Bundle();
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);layout(root,360,800);
            View splash=root.findViewWithTag("intro");assertNotNull(splash);assertTrue(splash.isClickable());assertTrue(splash.getContentDescription().toString().contains("1.11.2"));assertNull(Shadows.shadowOf(activity).getLastRequestedPermission());
            saveScreenshot(root,"build/FilmFrame-v1113-intro-000.png");
            int previous=0;for(int elapsed:new int[]{120,240,500,800,900,1040}) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(elapsed-previous,java.util.concurrent.TimeUnit.MILLISECONDS);previous=elapsed;
                if(elapsed<1000){assertNotNull(root.findViewWithTag("intro"));assertNull(Shadows.shadowOf(activity).getLastRequestedPermission());}
                layout(root,360,800);
                if(elapsed==500)assertIntroPositions(root);
                saveScreenshot(root,String.format("build/FilmFrame-v1113-intro-03d.png",elapsed));
            }
            assertNull(root.findViewWithTag("intro"));assertNotNull(Shadows.shadowOf(activity).getLastRequestedPermission());
            assertNotNull(root.findViewWithTag("home"));root.findViewWithTag("home:0").performClick();root.findViewWithTag("nav:0").performClick();layout(root,360,800);
            int[] xy=new int[2];View photoArea=root.findViewWithTag("photoArea"),header=root.findViewWithTag("header");photoArea.getLocationOnScreen(xy);
            assertEquals(400,photoArea.getHeight());assertEquals(44,header.getHeight());assertEquals(34,findButton(root,"导出").getHeight());
            assertEquals(header.getBottom(),root.findViewWithTag("preview").getTop());
            assertEquals(0,xy[1]);assertFalse(hasOuterVerticalScroll(root));
            for(int height:new int[]{800,900,1000}){layout(root,360,height);assertEquals(Math.round(height*.5f),photoArea.getHeight());for(int page=0;page<3;page++){switchPage(root,page);layout(root,360,height);assertVisibleControlsFit(root,"page:"+page);assertPagesFillRemaining(root);}}
            controller.saveInstanceState(restored);
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create(restored).start().resume().visible()) {
            assertNull(controller.get().findViewById(android.R.id.content).findViewWithTag("intro"));
        }
    }
    @Test public void borderColorPersistsAndWhiteBlackRingsSurviveJpeg() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);assertEquals(0,field(activity,"borderColorMode"));
            root.findViewWithTag("borderColor:1").performClick();assertEquals(1,field(activity,"borderColorMode"));
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();assertEquals(0,field(activity,"borderColorMode"));assertTrue(activity.findViewById(android.R.id.content).findViewWithTag("borderColor:0").isSelected());
        }
        Bitmap source=Bitmap.createBitmap(200,300,Bitmap.Config.ARGB_8888);source.eraseColor(Color.RED);
        FrameGeometry geometry=new FrameGeometry(200,300,10.0,2.0,480,600);
        for(int mode=0;mode<3;mode++)for(int color:new int[]{Color.BLACK,Color.WHITE}) {
            Bitmap output=FrameRenderer.render(source,10.0,2.0,480,600,mode,color);
            assertEquals(color,output.getPixel(geometry.left-geometry.border/2,300));assertEquals(Color.RED,output.getPixel(240,300));
            ByteArrayOutputStream jpg=new ByteArrayOutputStream();output.compress(Bitmap.CompressFormat.JPEG,95,jpg);
            Bitmap decoded=BitmapFactory.decodeByteArray(jpg.toByteArray(),0,jpg.size());int actual=decoded.getPixel(geometry.left-geometry.border/2,300);
            if(color==Color.WHITE)assertTrue(Color.red(actual)>235&&Color.green(actual)>235&&Color.blue(actual)>235);else assertTrue(Color.red(actual)<20&&Color.green(actual)<20&&Color.blue(actual)<20);
            decoded.recycle();output.recycle();
        }
        Bitmap zero=FrameRenderer.render(source,10.0,0.0,480,600,1,Color.WHITE);FrameGeometry edge=new FrameGeometry(200,300,10.0,0.0,480,600);assertEquals(Color.BLACK,zero.getPixel(edge.left-1,300));assertEquals(Color.RED,zero.getPixel(edge.left,300));zero.recycle();source.recycle();
    }

    private void assertIntroPositions(View root) {
        Bitmap pixels=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);root.draw(new Canvas(pixels));
        Rect title=inkBox(pixels,0xFF246950),version=inkBox(pixels,0xFF707871);assertFalse(title.isEmpty());assertFalse(version.isEmpty());
        assertEquals(root.getWidth()/2f,title.exactCenterX(),4);assertEquals(root.getHeight()*.40f,title.exactCenterY(),12);
        assertEquals(root.getWidth()/2f,version.exactCenterX(),10);assertEquals(root.getHeight()*.75f,version.exactCenterY(),8);pixels.recycle();
    }
    private Rect inkBox(Bitmap pixels,int color) {Rect result=new Rect();boolean found=false;for(int y=0;y<pixels.getHeight();y++)for(int x=0;x<pixels.getWidth();x++)if(pixels.getPixel(x,y)==color){if(!found){result.set(x,y,x+1,y+1);found=true;}else result.union(x,y,x+1,y+1);}return result;}
    private void assertPagesFillRemaining(ViewGroup root) {
        View host=root.findViewWithTag("pages");View dock=(View)root.findViewWithTag("nav:0").getParent().getParent();
        assertEquals(dock.getTop(),host.getBottom()+((LinearLayout.LayoutParams)host.getLayoutParams()).bottomMargin);
        for(int i=0;i<3;i++){View page=root.findViewWithTag("page:"+i);if(page.getVisibility()==View.VISIBLE)assertEquals(host.getHeight(),page.getHeight());}
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void singleRowRatiosScrollAndClarityPresetsKeepQuality() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);switchPage(root,1);layout(root,360,800);
            assertNotNull(findText(root,"画布比例"));assertNotNull(findText(root,"画布颜色"));assertNull(findText(root,"画布样式"));
            HorizontalScrollView scroller=root.findViewWithTag("ratioScroll");ViewGroup choices=(ViewGroup)scroller.getChildAt(0);assertEquals(CanvasSpec.LABELS.length,choices.getChildCount());assertTrue(choices.getWidth()>scroller.getWidth());
            for(int i=1;i<8;i++)assertEquals(choices.getChildAt(1).getTop(),choices.getChildAt(i).getTop());
            scroller.scrollTo(choices.getWidth(),0);assertTrue(scroller.getScrollX()>0);root.findViewWithTag("ratio:7").performClick();assertEquals(7,field(activity,"canvasRatio"));assertTrue(root.findViewWithTag("ratio:7").isSelected());
            layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-ratio-scroll.png");
            SeekBar quality=((SeekBar)field(activity,"qualitySeek"));quality.setProgress(76);
            String[] names={"低","中","高"};int[] sizes={1080,2160,4096};
            for(int i=0;i<3;i++){findButton((View)field(activity,"exportSettings"),names[i]).performClick();assertEquals(sizes[i],field(activity,"outputSize"));assertEquals(77,field(activity,"quality"));assertEquals(76,quality.getProgress());assertTrue(findButton((View)field(activity,"exportSettings"),names[i]).isSelected());}
            assertNull(findButton(root,"1080"));assertNull(findButton(root,"2160"));assertNull(findButton(root,"4096"));layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-clarity.png");
            for(int page=0;page<3;page++){switchPage(root,page);layout(root,360,800);assertPagesFillRemaining(root);assertVisibleControlsFit(root,"page:"+page);}
        }
    }
    private File exportSingleForSettings(MainActivity activity) throws Exception {
        File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");java.util.Set<String> before=new java.util.HashSet<>();if(folder.list()!=null)java.util.Collections.addAll(before,folder.list());
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(2,java.util.concurrent.TimeUnit.MILLISECONDS);
        java.lang.reflect.Method export=MainActivity.class.getDeclaredMethod("beginExport");export.setAccessible(true);export.invoke(activity);await(activity,()->!((Boolean)field(activity,"busy")));
        File result=null;for(File file:folder.listFiles())if(!before.contains(file.getName())){assertNull(result);result=file;}assertNotNull(result);
        org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();return result;
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void borderSwitchHidesControlsRestoresValuesAndControlsRealJpeg() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();openSquare(activity);ViewGroup root=activity.findViewById(android.R.id.content);
            Bitmap red=Bitmap.createBitmap(240,360,Bitmap.Config.ARGB_8888);red.eraseColor(Color.RED);ByteArrayOutputStream bytes=new ByteArrayOutputStream();red.compress(Bitmap.CompressFormat.JPEG,100,bytes);red.recycle();byte[] source=bytes.toByteArray();Uri uri=Uri.parse("content://photos/switch");Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(source));
            java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);imported.setAccessible(true);imported.invoke(activity,101,android.app.Activity.RESULT_OK,new Intent().setData(uri));await(activity,()->field(activity,"previewBitmap")!=null);
            
            ((SeekBar)root.findViewWithTag("margin")).setProgress(100);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(100);((SeekBar)root.findViewWithTag("border")).setProgress(40);root.findViewWithTag("borderColor:1").performClick();
            setBorder(root,false);assertEquals(View.GONE,root.findViewWithTag("borderDetails").getVisibility());assertFalse((Boolean)field(activity,"borderEnabled"));assertFalse(root.findViewWithTag("border").isEnabled());assertEquals(40,field(activity,"borderTenths"));assertEquals(1,field(activity,"borderColorMode"));
            layout(root,360,800);assertPagesFillRemaining(root);saveScreenshot(root,"build/FilmFrame-v1113-border-off.png");
            Bitmap without=BitmapFactory.decodeFile(exportSingleForSettings(activity).getAbsolutePath());FrameGeometry none=new FrameGeometry(240,360,10.0,0.0,1080,1080);int outside=without.getPixel(none.left-8,540);assertTrue(Color.red(outside)>235&&Color.green(outside)>235&&Color.blue(outside)>235);assertTrue(Color.red(without.getPixel(540,540))>235);without.recycle();
            setBorder(root,true);assertEquals(View.VISIBLE,root.findViewWithTag("borderDetails").getVisibility());assertEquals(40,((SeekBar)root.findViewWithTag("border")).getProgress());assertTrue(root.findViewWithTag("borderColor:1").isSelected());assertTrue(root.findViewWithTag("border").isEnabled());
            layout(root,360,800);assertVisibleControlsFit(root,"page:0");saveScreenshot(root,"build/FilmFrame-v1113-border-on.png");
            Bitmap with=BitmapFactory.decodeFile(exportSingleForSettings(activity).getAbsolutePath());FrameGeometry edge=new FrameGeometry(240,360,10.0,4.0,1080,1080);int ring=with.getPixel(edge.left-edge.border/2,540);assertTrue(Color.red(ring)>235&&Color.green(ring)>235&&Color.blue(ring)>235);with.recycle();
            setBorder(root,false);
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {MainActivity activity=controller.get();openSquare(activity);assertTrue((Boolean)field(activity,"borderEnabled"));assertEquals(View.VISIBLE,activity.findViewById(android.R.id.content).findViewWithTag("borderDetails").getVisibility());assertEquals(3,field(activity,"borderTenths"));assertEquals(0,field(activity,"borderColorMode"));}
    }

    private void switchPage(ViewGroup root,int page){try{MainActivity a=(MainActivity)root.findViewWithTag("editor").getContext();if(!((Boolean)field(a,"panelExpanded"))||!field(a,"currentPage").equals(page))root.findViewWithTag("nav:"+page).performClick();}catch(Exception e){throw new RuntimeException(e);}Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(300,java.util.concurrent.TimeUnit.MILLISECONDS);}
    private void animatorScale(float scale) throws Exception {java.lang.reflect.Method method=android.animation.ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);method.setAccessible(true);method.invoke(null,scale);}
    private void assertFlatButtons(View view){Object tag=view.getTag();if(view instanceof Button||(tag instanceof String&&((String)tag).startsWith("nav:"))){assertEquals(0,view.getElevation(),0);assertEquals(0,view.getTranslationZ(),0);}if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)assertFlatButtons(((ViewGroup)view).getChildAt(i));}
    private void advancePageAnimation(SlidingPages host,long milliseconds) throws Exception {
        // Sample the real animator deterministically; the standalone frame clock
        // otherwise auto-fast-forwards or batches pending display callbacks.
        java.lang.reflect.Field field=SlidingPages.class.getDeclaredField("animation");field.setAccessible(true);android.animation.ValueAnimator animator=(android.animation.ValueAnimator)field.get(host);
        if(animator==null)return;assertEquals(220,animator.getDuration());if(milliseconds>=animator.getDuration())animator.end();else animator.setCurrentPlayTime(milliseconds);
    }
    @Test @Config(qualifiers="w360dp-h856dp-mdpi") public void slidingNavigationHandlesRapidTapsAndFlatChoices() throws Exception {
        animatorScale(1);
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);layout(root,root.getWidth(),root.getHeight());SlidingPages host=root.findViewWithTag("pages");
            saveScreenshot(root,"build/FilmFrame-v1113-slide-000.png");root.findViewWithTag("nav:1").performClick();layout(root,root.getWidth(),root.getHeight());assertTrue(host.isTransitioning());assertTrue(root.findViewWithTag("page:1").getTranslationX()>0);
            android.view.MotionEvent event=android.view.MotionEvent.obtain(0,0,android.view.MotionEvent.ACTION_DOWN,10,10,0);assertTrue(host.onInterceptTouchEvent(event));event.recycle();
            for(int elapsed:new int[]{70,140,260,400}){advancePageAnimation(host,elapsed);if(elapsed==70){assertTrue("Page should still be sliding at 70ms",host.isTransitioning());assertTrue(root.findViewWithTag("page:0").getTranslationX()<0);assertTrue(root.findViewWithTag("page:1").getTranslationX()>0);}saveScreenshot(root,String.format("build/FilmFrame-v1113-slide-03d.png",elapsed));}
            assertFalse(host.isTransitioning());assertEquals(View.GONE,root.findViewWithTag("page:0").getVisibility());assertEquals(View.VISIBLE,root.findViewWithTag("page:1").getVisibility());
            root.findViewWithTag("nav:0").performClick();advancePageAnimation(host,60);root.findViewWithTag("nav:1").performClick();advancePageAnimation(host,60);root.findViewWithTag("nav:0").performClick();advancePageAnimation(host,220);
            assertFalse(host.isTransitioning());for(int i=0;i<3;i++){View page=root.findViewWithTag("page:"+i);assertEquals(i==0?View.VISIBLE:View.GONE,page.getVisibility());assertEquals(0,page.getTranslationX(),0);}
            switchPage(root,1);advancePageAnimation(host,220);layout(root,root.getWidth(),root.getHeight());HorizontalScrollView ratios=root.findViewWithTag("ratioScroll");ratios.scrollTo(0,0);assertTrue(root.findViewWithTag("ratio:right").isEnabled());assertFalse(root.findViewWithTag("ratio:left").isEnabled());root.findViewWithTag("ratio:right").performClick();assertTrue(ratios.getScrollX()>0);assertTrue(root.findViewWithTag("ratio:left").isEnabled());root.findViewWithTag("ratio:left").performClick();assertEquals(0,ratios.getScrollX());
            assertFlatButtons(root);animatorScale(0);root.findViewWithTag("nav:0").performClick();assertFalse(host.isTransitioning());assertEquals(View.VISIBLE,root.findViewWithTag("page:0").getVisibility());assertEquals(View.GONE,root.findViewWithTag("page:1").getVisibility());assertFlatButtons(root);
        }finally{animatorScale(1);org.robolectric.shadows.ShadowChoreographer.setPaused(false);org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(1));}
    }
    private long awaitSize(MainActivity activity) throws Exception {Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(350,java.util.concurrent.TimeUnit.MILLISECONDS);await(activity,()->((Long)field(activity,"estimatedBytes"))>0);return (Long)field(activity,"estimatedBytes");}
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void exportSizeUsesCurrentEncoderAndIgnoresStaleSettings() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);File fixture=fixture(activity,"sizing.jpg",320,240,Color.rgb(79,127,105));byte[] source=java.nio.file.Files.readAllBytes(fixture.toPath());Uri uri=Uri.parse("content://photos/sizing");Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(source));
            java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);imported.setAccessible(true);imported.invoke(activity,101,android.app.Activity.RESULT_OK,new Intent().setData(uri));await(activity,()->field(activity,"previewBitmap")!=null);
            SeekBar quality=((SeekBar)field(activity,"qualitySeek"));quality.setProgress(79);long first=awaitSize(activity);TextView summary=((TextView)field(activity,"outputSummary"));assertTrue(summary.getText().toString().endsWith("约 "+JpegSizeEstimator.format(first)));assertEquals(first,exportSingleForSettings(activity).length());
            quality.setProgress(3);quality.setProgress(98);quality.setProgress(24);assertEquals(-1L,field(activity,"estimatedBytes"));long second=awaitSize(activity);assertTrue(summary.getText().toString().contains("25"));assertTrue(summary.getText().toString().endsWith("约 "+JpegSizeEstimator.format(second)));assertEquals(second,exportSingleForSettings(activity).length());assertNotEquals(first,second);
            layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-size.png");root.findViewWithTag("remove:0").performClick();assertTrue(summary.getText().toString().endsWith("—"));
        }
    }

    private void setBorder(ViewGroup root,boolean checked){CompoundButton control=root.findViewWithTag("borderSwitch");if(control.isChecked()!=checked)control.performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(200,java.util.concurrent.TimeUnit.MILLISECONDS);}
    private void dragSwitch(View control,float from,float to){long time=android.os.SystemClock.uptimeMillis();int[] actions={android.view.MotionEvent.ACTION_DOWN,android.view.MotionEvent.ACTION_MOVE,android.view.MotionEvent.ACTION_UP};float[] positions={from,to,to};for(int i=0;i<actions.length;i++){android.view.MotionEvent event=android.view.MotionEvent.obtain(time,time+i*30,actions[i],positions[i],control.getHeight()/2f,0);assertTrue(control.onTouchEvent(event));event.recycle();}Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(200,java.util.concurrent.TimeUnit.MILLISECONDS);}
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void minimalSwitchDragsAndCanvasBarsKeepAlignedWithHiddenArrows() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()) {
            MainActivity activity=controller.get();openSquare(activity);ViewGroup root=activity.findViewById(android.R.id.content);layout(root,360,800);CompoundButton control=root.findViewWithTag("borderSwitch");assertNotNull(control);assertNull(findButton(root,"是"));assertNull(findButton(root,"否"));assertTrue(control.isChecked());
            dragSwitch(control,45,5);assertFalse(control.isChecked());assertFalse((Boolean)field(activity,"borderEnabled"));assertEquals(View.GONE,root.findViewWithTag("borderDetails").getVisibility());
            dragSwitch(control,5,45);assertTrue(control.isChecked());assertTrue((Boolean)field(activity,"borderEnabled"));assertEquals(View.VISIBLE,root.findViewWithTag("borderDetails").getVisibility());
            android.view.accessibility.AccessibilityNodeInfo info=android.view.accessibility.AccessibilityNodeInfo.obtain();control.onInitializeAccessibilityNodeInfo(info);assertTrue(info.isCheckable());assertTrue(info.isChecked());assertEquals("android.widget.Switch",info.getClassName());info.recycle();assertEquals(0,control.getElevation(),0);
            root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();switchPage(root,1);
            for(int width:new int[]{320,360,412}){
                layout(root,width,800);HorizontalScrollView ratios=root.findViewWithTag("ratioScroll");View colors=root.findViewWithTag("canvasColors");int[] ratioAt=new int[2],colorAt=new int[2];ratios.getLocationOnScreen(ratioAt);colors.getLocationOnScreen(colorAt);assertEquals(ratios.getWidth(),colors.getWidth());assertEquals(ratioAt[0],colorAt[0]);
                View left=root.findViewWithTag("ratio:left"),right=root.findViewWithTag("ratio:right");while(left.isEnabled())left.performClick();assertEquals(View.INVISIBLE,left.getVisibility());assertEquals(View.VISIBLE,right.getVisibility());
                int viewport=ratios.getWidth();for(int i=0;i<8&&right.isEnabled();i++)right.performClick();assertEquals(View.INVISIBLE,right.getVisibility());assertEquals(View.VISIBLE,left.getVisibility());assertEquals(viewport,ratios.getWidth());assertEquals(viewport,colors.getWidth());
                while(left.isEnabled())left.performClick();assertEquals(View.INVISIBLE,left.getVisibility());assertEquals(View.VISIBLE,right.getVisibility());
            }
            layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-aligned-canvas.png");
        }
    }

    @Test public void softShadowDirectionSizeAndSharpPhotoReachJpeg() throws Exception {
        Bitmap source=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888);source.eraseColor(Color.RED);
        for(int angle:new int[]{0,90,180,270}){
            PhotoShadow.Spec spec=new PhotoShadow.Spec(true,4,angle);FrameGeometry g=PhotoShadow.geometry(300,200,20,0,600,600,spec);Bitmap result=FrameRenderer.render(source,20.0,0.0,600,600,0,Color.BLACK,spec);
            int right=Color.red(result.getPixel(g.left+g.width+6,300)),left=Color.red(result.getPixel(g.left-6,300)),top=Color.red(result.getPixel(300,g.top-6)),bottom=Color.red(result.getPixel(300,g.top+g.height+6));
            if(angle==0){assertTrue(right<210);assertTrue(left>245);}if(angle==180){assertTrue(left<210);assertTrue(right>245);}if(angle==90){assertTrue(bottom<210);assertTrue(top>245);}if(angle==270){assertTrue(top<210);assertTrue(bottom>245);}
            assertEquals(Color.RED,result.getPixel(300,300));assertEquals(Color.WHITE,result.getPixel(0,0));result.recycle();
        }
        PhotoShadow.Spec small=new PhotoShadow.Spec(true,4,0),large=new PhotoShadow.Spec(true,8,0);FrameGeometry g=PhotoShadow.geometry(300,200,20,0,600,600,small);Bitmap a=FrameRenderer.render(source,20.0,0.0,600,600,0,Color.BLACK,small),b=FrameRenderer.render(source,20.0,0.0,600,600,0,Color.BLACK,large);assertTrue(Color.red(b.getPixel(g.left+g.width+40,300))<Color.red(a.getPixel(g.left+g.width+40,300))-15);a.recycle();b.recycle();
        Bitmap original=FrameRenderer.render(source,10.0,.6,600,600,0,Color.BLACK),disabled=FrameRenderer.render(source,10.0,.6,600,600,0,Color.BLACK,new PhotoShadow.Spec(false,10,45)),zero=FrameRenderer.render(source,10.0,.6,600,600,0,Color.BLACK,new PhotoShadow.Spec(true,0,45));assertTrue(original.sameAs(disabled));assertTrue(original.sameAs(zero));original.recycle();disabled.recycle();zero.recycle();source.recycle();
    }
    @Test public void shadowScalesFitsAllCanvasesAndMatchesScaledPreview() throws Exception {
        Bitmap source=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);PhotoShadow.Spec spec=new PhotoShadow.Spec(true,6,45);
        for(int ratio=0;ratio<8;ratio++)for(int angle:new int[]{0,90,180,270}){int[] d=CanvasSpec.dimensions(ratio,1080);PhotoShadow.Spec extreme=new PhotoShadow.Spec(true,10,angle);FrameGeometry g=PhotoShadow.geometry(300,200,0,5,d[0],d[1],extreme);PhotoShadow.Layer layer=PhotoShadow.create(g,extreme);assertTrue(layer.bounds.left>=-1&&layer.bounds.top>=-1&&layer.bounds.right<=d[0]+1&&layer.bounds.bottom<=d[1]+1);assertTrue(layer.bitmap.getWidth()<=385&&layer.bitmap.getHeight()<=385);layer.recycle();}
        FrameGeometry g=PhotoShadow.geometry(300,200,20,0,600,600,spec);PhotoShadow.Layer layer=PhotoShadow.create(g,spec);Bitmap exported=FrameRenderer.render(source,20.0,0.0,600,600,0,Color.BLACK,spec),preview=Bitmap.createBitmap(300,300,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(preview);canvas.scale(.5f,.5f);FrameRenderer.draw(canvas,source,g,0,null,Color.BLACK,layer);Bitmap scaled=Bitmap.createScaledBitmap(exported,300,300,true);
        for(int y=10;y<290;y+=7)for(int x=10;x<290;x+=7){int px=preview.getPixel(x,y),ex=scaled.getPixel(x,y);if(x<g.left/2-3||x>(g.left+g.width)/2+3||y<g.top/2-3||y>(g.top+g.height)/2+3)assertEquals(Color.red(ex),Color.red(px),8);}
        layer.recycle();preview.recycle();scaled.recycle();exported.recycle();for(int bg=0;bg<3;bg++){Bitmap result=FrameRenderer.render(source,10.0,1.0,480,600,bg,Color.WHITE,spec);assertEquals(Color.BLUE,result.getPixel(240,300));result.recycle();}source.recycle();
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void shadowControlsScrollPersistAndExportWithAccurateSize() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();openSquare(activity);ViewGroup root=activity.findViewById(android.R.id.content);assertFalse((Boolean)field(activity,"shadowEnabled"));assertEquals(View.GONE,root.findViewWithTag("shadowDetails").getVisibility());assertTrue(((TextView)field(activity,"outputSummary")).getText().toString().endsWith("—"));assertFalse(((TextView)field(activity,"outputSummary")).getText().toString().contains("大小"));
            File image=fixture(activity,"shadow-source.jpg",600,400,Color.rgb(75,120,102));byte[] bytes=java.nio.file.Files.readAllBytes(image.toPath());Uri uri=Uri.parse("content://photos/shadow");Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(bytes));java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);imported.setAccessible(true);imported.invoke(activity,101,android.app.Activity.RESULT_OK,new Intent().setData(uri));await(activity,()->field(activity,"previewBitmap")!=null);
            setBorder(root,false);CompoundButton toggle=root.findViewWithTag("shadowSwitch");toggle.performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(200,java.util.concurrent.TimeUnit.MILLISECONDS);assertTrue((Boolean)field(activity,"shadowEnabled"));layout(root,360,800);ScrollView scroll=root.findViewWithTag("frameScroll");assertTrue(scroll.getChildAt(0).getHeight()>scroll.getHeight());int[] previewAt=new int[2],navAt=new int[2];root.findViewWithTag("preview").getLocationOnScreen(previewAt);root.findViewWithTag("nav:0").getLocationOnScreen(navAt);
            scroll.scrollTo(0,scroll.getChildAt(0).getHeight());assertTrue(scroll.getScrollY()>0);int[] previewAfter=new int[2],navAfter=new int[2];root.findViewWithTag("preview").getLocationOnScreen(previewAfter);root.findViewWithTag("nav:0").getLocationOnScreen(navAfter);assertArrayEquals(previewAt,previewAfter);assertArrayEquals(navAt,navAfter);saveScreenshot(root,"build/FilmFrame-v1113-shadow-page.png");
            long measured=awaitSize(activity);File actual=exportSingleForSettings(activity);assertEquals(measured,actual.length());java.nio.file.Files.copy(actual.toPath(),new File("build/FilmFrame-v1113-shadow-result.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            ((SeekBar)root.findViewWithTag("shadowSize")).setProgress(70);((SeekBar)root.findViewWithTag("shadowAngle")).setProgress(135);root.findViewWithTag("shadowAngle:plus").performClick();assertEquals(136,field(activity,"shadowAngle"));root.findViewWithTag("shadowAngle:minus").performClick();assertEquals(135,field(activity,"shadowAngle"));layout(root,360,800);scroll.scrollTo(0,scroll.getChildAt(0).getHeight());saveScreenshot(root,"build/FilmFrame-v1113-shadow-adjusted.png");
            measured=awaitSize(activity);actual=exportSingleForSettings(activity);assertEquals(measured,actual.length());Bitmap jpg=BitmapFactory.decodeFile(actual.getAbsolutePath());FrameGeometry g=PhotoShadow.geometry(600,400,2.6,0,1080,1080,new PhotoShadow.Spec(true,7,135));assertTrue(Color.red(jpg.getPixel(g.left-8,540))<225);assertTrue(Color.red(jpg.getPixel(g.left+g.width+8,540))>245);jpg.recycle();toggle.performClick();assertEquals(View.GONE,root.findViewWithTag("shadowDetails").getVisibility());assertEquals(70,field(activity,"shadowSizeTenths"));toggle.performClick();
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity activity=controller.get();openSquare(activity);assertFalse((Boolean)field(activity,"shadowEnabled"));assertEquals(40,field(activity,"shadowSizeTenths"));assertEquals(45,field(activity,"shadowAngle"));}
    }

    private void importFixture(MainActivity activity,String key,int width,int height) throws Exception {
        File image=fixture(activity,key+".jpg",width,height,Color.rgb(75,120,102));byte[] data=java.nio.file.Files.readAllBytes(image.toPath());Uri uri=Uri.parse("content://photos/"+key);
        Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(data));
        java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);imported.setAccessible(true);imported.invoke(activity,101,android.app.Activity.RESULT_OK,new Intent().setData(uri));await(activity,()->field(activity,"previewBitmap")!=null);if(((Integer)field(activity,"editorMode"))==0)((CompoundButton)activity.findViewById(android.R.id.content).findViewWithTag("equalSwitch")).setChecked(false);
    }
    private int galleryCount(){File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");String[] names=folder.list();return names==null?0:names.length;}
    private ViewGroup dialogContent(android.app.Dialog dialog,int width){ViewGroup decor=(ViewGroup)dialog.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));decor.layout(0,0,width,decor.getMeasuredHeight());return decor;}
    private void savePopup(MainActivity activity,android.app.Dialog dialog,String path) throws Exception {
        View root=activity.findViewById(android.R.id.content);View decor=dialogContent(dialog,root.getWidth()-40);Bitmap screenshot=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(screenshot);root.draw(canvas);canvas.drawColor(0x52000000);canvas.translate((root.getWidth()-decor.getWidth())/2f,(root.getHeight()-decor.getHeight())/2f);decor.draw(canvas);try(OutputStream out=new FileOutputStream(path)){screenshot.compress(Bitmap.CompressFormat.PNG,100,out);}screenshot.recycle();
    }
    @Test public void independentAxisMarginsFitWithoutCroppingAtAllRatios() throws Exception {
        FrameGeometry wide=new FrameGeometry(400,200,20.0,0.0,0.0,1000,1000);assertEquals(200,wide.left);assertEquals(600,wide.width);assertEquals(300,wide.height);
        FrameGeometry tall=new FrameGeometry(200,400,0.0,20.0,0.0,1000,1000);assertEquals(200,tall.top);assertEquals(600,tall.height);assertEquals(300,tall.width);
        FrameGeometry axes=new FrameGeometry(400,200,10.0,5.0,0.0,1000,500);assertEquals(100,axes.left);assertEquals(50,axes.top);assertEquals(800,axes.width);assertEquals(400,axes.height);
        for(int ratio=0;ratio<8;ratio++)for(int size:new int[]{1080,2160,4096})for(int[] shape:new int[][]{{400,200},{200,400},{300,300},{10000,20}})for(double x:new double[]{0,12.3,25})for(double y:new double[]{0,8.7,25}){
            int[] d=CanvasSpec.dimensions(ratio,size);FrameGeometry g=new FrameGeometry(shape[0],shape[1],x,y,5.0,d[0],d[1]);int border=g.border;
            assertTrue(g.left-border>=Math.round(d[0]*x/100)-1);assertTrue(g.top-border>=Math.round(d[1]*y/100)-1);assertEquals(d[0]/2.0,g.left+g.width/2.0,.6);assertEquals(d[1]/2.0,g.top+g.height/2.0,.6);
            assertTrue(Math.abs((double)g.width/shape[0]-(double)g.height/shape[1])<=1.0/shape[0]+1.0/shape[1]);
        }
    }
    @Test public void photoCornersBorderAndShadowRemainRoundedInJpeg() throws Exception {
        Bitmap source=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888);source.eraseColor(Color.RED);PhotoShadow.Spec off=PhotoShadow.Spec.NONE;
        for(int bg=0;bg<3;bg++)for(int borderColor:new int[]{Color.WHITE,Color.BLACK}){
            FrameGeometry g=PhotoShadow.geometry(300,200,10.0,12.0,2.0,600,600,off);
            Bitmap square=FrameRenderer.render(source,10.0,12.0,2.0,600,600,bg,borderColor,off,0),round=FrameRenderer.render(source,10.0,12.0,2.0,600,600,bg,borderColor,off,25);
            assertEquals(Color.RED,square.getPixel(g.left+3,g.top+3));int corner=round.getPixel(g.left+3,g.top+3);if(bg==1)assertEquals(Color.BLACK,corner);else if(bg==0)assertEquals(Color.WHITE,corner);else assertEquals(Color.RED,corner);
            assertEquals(Color.RED,round.getPixel(300,300));assertEquals(borderColor,round.getPixel(g.left-g.border/2,300));
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();round.compress(Bitmap.CompressFormat.JPEG,95,bytes);Bitmap jpg=BitmapFactory.decodeByteArray(bytes.toByteArray(),0,bytes.size());int center=jpg.getPixel(300,300);assertTrue(Color.red(center)>245&&Color.green(center)<10);jpg.recycle();square.recycle();round.recycle();
        }
        PhotoShadow.Spec shadow=new PhotoShadow.Spec(true,5,45);FrameGeometry g=PhotoShadow.geometry(300,200,12.0,12.0,1.0,600,600,shadow);
        PhotoShadow.Layer a=PhotoShadow.create(g,shadow),b=PhotoShadow.create(g,shadow,50);assertEquals(a.bounds,b.bounds);
        int ax=a.bitmap.getWidth()/6,ay=a.bitmap.getHeight()/6;assertTrue(Color.alpha(b.bitmap.getPixel(ax,ay))<Color.alpha(a.bitmap.getPixel(ax,ay)));assertTrue(b.bitmap.getWidth()<=385&&b.bitmap.getHeight()<=385);
        Bitmap zero=FrameRenderer.render(source,10.0,0.0,600,600,0,Color.BLACK,off),zeroNew=FrameRenderer.render(source,10.0,10.0,0.0,600,600,0,Color.BLACK,off,0);assertTrue(zero.sameAs(zeroNew));zero.recycle();zeroNew.recycle();a.recycle();b.recycle();source.recycle();
    }
    @Test public void roundedPreviewAndExportUseSameGeometryAndShadowAcrossBackgrounds() throws Exception {
        Bitmap source=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);PhotoShadow.Spec spec=new PhotoShadow.Spec(true,6,135);
        for(int ratio=0;ratio<8;ratio++)for(int bg=0;bg<3;bg++){
            int[] d=CanvasSpec.dimensions(ratio,600);FrameGeometry g=PhotoShadow.geometry(300,200,18.0,6.0,2.0,d[0],d[1],spec);PhotoShadow.Layer shadow=PhotoShadow.create(g,spec,32);assertTrue(shadow.bounds.left>=-1&&shadow.bounds.top>=-1&&shadow.bounds.right<=d[0]+1&&shadow.bounds.bottom<=d[1]+1);
            Bitmap full=FrameRenderer.render(source,18.0,6.0,2.0,d[0],d[1],bg,Color.WHITE,spec,32),preview=Bitmap.createBitmap(d[0],d[1],Bitmap.Config.ARGB_8888);Bitmap frost=bg==2?FrostedBackground.create(source,d[0],d[1]):null;FrameRenderer.draw(new Canvas(preview),source,g,bg,frost,Color.WHITE,shadow,32);assertTrue(full.sameAs(preview));
            if(frost!=null)frost.recycle();preview.recycle();full.recycle();shadow.recycle();
        }source.recycle();
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void exportPopupCancelsReopensThenConfirmsWithMatchingJpeg() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);importFixture(activity,"rounded-ui",600,400);layout(root,360,800);assertNotNull(root.findViewWithTag("nav:2"));assertNull(root.findViewWithTag("quality"));assertNotNull(root.findViewWithTag("page:2"));
            ((SeekBar)root.findViewWithTag("margin")).setProgress(123);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(87);((SeekBar)root.findViewWithTag("corner")).setProgress(180);root.findViewWithTag("verticalMargin:plus").performClick();root.findViewWithTag("corner:plus").performClick();assertEquals(88,field(activity,"verticalMarginTenths"));assertEquals(181,field(activity,"cornerTenths"));root.findViewWithTag("corner:minus").performClick();assertEquals(180,field(activity,"cornerTenths"));
            layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-rounding.png");int before=galleryCount();findButton(root,"导出").performClick();android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertTrue(dialog.isShowing());assertFalse(dialog instanceof android.app.AlertDialog);assertFalse((Boolean)field(activity,"busy"));assertEquals(before,galleryCount());ViewGroup popup=dialogContent(dialog,320);assertNotNull(popup.findViewWithTag("quality"));findButton(popup,"中").performClick();((SeekBar)popup.findViewWithTag("quality")).setProgress(85);assertEquals(2160,field(activity,"outputSize"));assertEquals(86,field(activity,"quality"));findButton(popup,"取消").performClick();assertFalse(dialog.isShowing());assertEquals(before,galleryCount());
            findButton(root,"导出").performClick();dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();popup=dialogContent(dialog,320);assertTrue(findButton(popup,"中").isSelected());assertEquals(85,((SeekBar)popup.findViewWithTag("quality")).getProgress());findButton(popup,"低").performClick();long bytes=awaitSize(activity);savePopup(activity,dialog,"build/FilmFrame-v1113-export-popup.png");
            File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");java.util.Set<String> existing=new java.util.HashSet<>();if(folder.list()!=null)java.util.Collections.addAll(existing,folder.list());popup.findViewWithTag("export:confirm").performClick();
            assertTrue(dialog.isShowing());
            assertSame(dialog,org.robolectric.shadows.ShadowDialog.getLatestDialog());
            ProgressBar progress=dialog.getWindow().getDecorView().findViewWithTag("exportProgress");
            assertNotNull(progress);
            assertEquals(0,progress.getProgress());
            assertNull(findButton(dialog.getWindow().getDecorView(),"完成"));
            savePopup(activity,dialog,"build/FilmFrame-v1113-export-progress.png");
            await(activity,()->!((Boolean)field(activity,"busy")));
            assertSame(dialog,org.robolectric.shadows.ShadowDialog.getLatestDialog());
            assertTrue(dialog.isShowing());
            assertEquals(progress.getMax(),progress.getProgress());
            assertEquals(before+1,galleryCount());File exported=null;for(File f:folder.listFiles())if(!existing.contains(f.getName()))exported=f;assertNotNull(exported);assertEquals(bytes,exported.length());java.nio.file.Files.copy(exported.toPath(),new File("build/FilmFrame-v1113-rounded-result.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Bitmap jpg=BitmapFactory.decodeFile(exported.getAbsolutePath());FrameGeometry g=SimpleFrameGeometry.geometry(600,400,12.3,8.8,-1,1080);assertEquals(g.canvasWidth,jpg.getWidth());assertEquals(g.canvasHeight,jpg.getHeight());int corner=jpg.getPixel(g.left+4,g.top+4);assertTrue(Color.red(corner)>240&&Color.green(corner)>240);jpg.recycle();findButton(dialog.getWindow().getDecorView(),"完成").performClick();assertFalse(dialog.isShowing());
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity a=controller.get();assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertEquals(0,field(a,"cornerTenths"));assertEquals(95,field(a,"quality"));}
    }
    @Test @Config(qualifiers="w320dp-h568dp-mdpi") public void exportConfirmationRequestsLegacyWritePermissionAndFitsSmallScreen() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);importFixture(activity,"small-popup",240,360);layout(root,320,520);int before=galleryCount();findButton(root,"导出").performClick();android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();ViewGroup popup=dialogContent(dialog,280);assertTrue(popup.getHeight()<500);View confirm=popup.findViewWithTag("export:confirm");int[] at=new int[2];confirm.getLocationOnScreen(at);assertTrue(at[1]+confirm.getHeight()<=popup.getHeight());savePopup(activity,dialog,"build/FilmFrame-v1113-small-popup.png");confirm.performClick();assertTrue(dialog.isShowing());assertEquals(102,Shadows.shadowOf(activity).getLastRequestedPermission().requestCode);assertEquals(before,galleryCount());assertFalse((Boolean)field(activity,"busy"));
            activity.onRequestPermissionsResult(102,new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},new int[]{-1});assertEquals(before,galleryCount());assertFalse((Boolean)field(activity,"busy"));assertTrue(dialog.isShowing());assertTrue(confirm.isEnabled());
            confirm.performClick();activity.onRequestPermissionsResult(102,new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},new int[]{0});await(activity,()->!((Boolean)field(activity,"busy")));assertEquals(before+1,galleryCount());org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();
        }
    }
    @Test public void oldPreferencesDoNotOverrideFreshDefaults() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){controller.get().getPreferences(0).edit().putInt("marginTenths",100).putInt("canvasRatio",6).putInt("quality",20).apply();}
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity a=controller.get();assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertEquals(95,field(a,"quality"));assertFalse((Boolean)field(a,"ratioLocked"));}
    }

    @Test public void filmGeometryKeepsWholeImageAtEveryOrientationAndResolution() throws Exception {
        for(int[] shape:new int[][]{{600,400},{400,600},{500,500},{12000,30},{30,12000}})for(int size:new int[]{1080,2160,4096}){
            FilmFrameRenderer.Frame g=FilmFrameRenderer.geometry(shape[0],shape[1],size);assertEquals(size,Math.max(g.width,g.height));assertEquals(shape[1]>shape[0],g.portrait);assertTrue(g.photo.left>=0&&g.photo.top>=0&&g.photo.right<=g.width&&g.photo.bottom<=g.height);assertEquals((double)shape[0]/shape[1],g.photo.width()/g.photo.height(),.002);assertTrue(g.photo.width()>0&&g.photo.height()>0);
            if(g.portrait)assertTrue(g.photo.left>g.width-g.photo.right);else assertTrue(g.photo.top>g.height-g.photo.bottom);
        }
    }
    @Test public void allFilmStocksChangeOnlyBorderWithBlackAndAmberMarkings() throws Exception {
        Bitmap source=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);Typeface font=Typeface.DEFAULT_BOLD;Bitmap previous=null;
        for(int stock=0;stock<FilmFrameRenderer.LABELS.length;stock++){
            Bitmap result=FilmFrameRenderer.render(source,1080,stock,font);FilmFrameRenderer.Frame g=FilmFrameRenderer.geometry(600,400,1080);assertEquals(FilmFrameRenderer.BLACK,result.getPixel(0,0));assertEquals(Color.BLUE,result.getPixel(g.width/2,g.height/2));assertEquals(Color.BLUE,result.getPixel((int)g.photo.left+2,(int)g.photo.top+2));assertEquals(Color.BLUE,result.getPixel((int)g.photo.right-3,(int)g.photo.bottom-3));
            int amber=0;for(int y=0;y<(int)g.photo.top;y++)for(int x=0;x<g.width;x++){int c=result.getPixel(x,y);if(Color.red(c)>140&&Color.green(c)>70&&Color.blue(c)<160)amber++;}assertTrue(amber>150);
            if(previous!=null){assertFalse(previous.sameAs(result));previous.recycle();}previous=result;
        }
        previous.recycle();source.recycle();
    }
    @Test public void filmJpegsScaleAndPortraitLabelsStayOutsideThePhoto() throws Exception {
        for(int[] shape:new int[][]{{400,300},{300,400}}){Bitmap source=Bitmap.createBitmap(shape[0],shape[1],Bitmap.Config.ARGB_8888);source.eraseColor(Color.RED);
            for(int size:new int[]{1080,2160,4096}){
                Bitmap result=FilmFrameRenderer.render(source,size,1,Typeface.DEFAULT_BOLD);FilmFrameRenderer.Frame g=FilmFrameRenderer.geometry(shape[0],shape[1],size);ByteArrayOutputStream data=new ByteArrayOutputStream();result.compress(Bitmap.CompressFormat.JPEG,92,data);Bitmap jpg=BitmapFactory.decodeByteArray(data.toByteArray(),0,data.size());assertEquals(size,Math.max(jpg.getWidth(),jpg.getHeight()));assertEquals(g.width,jpg.getWidth());assertEquals(g.height,jpg.getHeight());int center=jpg.getPixel(g.width/2,g.height/2);assertTrue(Color.red(center)>240&&Color.green(center)<15);
                int marks=0;for(int y=0;y<g.height;y+=2)for(int x=0;x<g.width;x+=2){int c=result.getPixel(x,y);if(Color.red(c)>140&&Color.green(c)>70&&Color.blue(c)>30&&Color.blue(c)<170){assertFalse(g.photo.contains(x,y));marks++;}}assertTrue(marks>30);
                if(size==1080)try(OutputStream out=new FileOutputStream("build/FilmFrame-v1113-film-"+(g.portrait?"portrait":"landscape")+".jpg")){out.write(data.toByteArray());}jpg.recycle();result.recycle();
            }source.recycle();
        }
    }




    private Uri registerImage(MainActivity activity,String key,byte[] bytes){Uri uri=Uri.parse("content://photos/"+key);Shadows.shadowOf(activity.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(bytes));return uri;}
    private void receive(MainActivity activity,int request,Uri uri) throws Exception {java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);method.setAccessible(true);method.invoke(activity,request,android.app.Activity.RESULT_OK,new Intent().setData(uri));}
    private Uri exifFixture(MainActivity activity,String key,int width,int height,String make,String model) throws Exception {
        File photo=fixture(activity,key+".jpg",width,height,Color.rgb(75,120,102));ExifInterface exif=new ExifInterface(photo.getAbsolutePath());exif.setAttribute(ExifInterface.TAG_MAKE,make);exif.setAttribute(ExifInterface.TAG_MODEL,model);exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH,"70/1");exif.setAttribute(ExifInterface.TAG_F_NUMBER,"4.0");exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME,"0.0008");exif.setAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS,"100");exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL,"color-two".equals(key)?"2025:03:14 16:35:09":"2026:10:22 10:27:49");exif.saveAttributes();return registerImage(activity,key,java.nio.file.Files.readAllBytes(photo.toPath()));
    }
    @Test public void readsOriginalCameraMakeModelExposureAndTimeWithoutInventingMissingValues() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();Uri uri=exifFixture(activity,"real-metadata",600,400,"SONY","ILCE-7RM4A");CameraMetadata data=CameraMetadata.read(activity.getContentResolver(),uri);assertEquals("SONY",data.make);assertEquals("ILCE-7RM4A",data.model);assertEquals("70mm",data.focal);assertEquals("f/4",data.aperture);assertEquals("1/1250s",data.exposure);assertEquals("ISO100",data.iso);
            assertEquals("f/4 · 1/1250 s · ISO 100", CameraFrame.params(data,null));
            assertEquals("f/4 · 1/90 s · ISO 100",CameraFrame.params(data,new String[]{"","","","","1/90",""}));
            assertEquals("ISO 200",CameraFrame.params(CameraMetadata.EMPTY,new String[]{"","","","","","200"}));
            assertEquals("",CameraFrame.params(CameraMetadata.EMPTY,null));assertEquals("2026.10.22 10:27",data.date);assertTrue(data.camera().contains("SONY"));
            Uri plain=registerImage(activity,"plain-metadata",java.nio.file.Files.readAllBytes(fixture(activity,"plain-meta.jpg",200,100,Color.BLUE).toPath()));CameraMetadata missing=CameraMetadata.read(activity.getContentResolver(),plain);assertEquals("",missing.camera());assertEquals("",missing.parameters());assertEquals("",missing.date);assertEquals("",CameraMetadata.read(activity.getContentResolver(),registerImage(activity,"bad-meta",new byte[]{1,2,3})).camera());assertEquals("SONY ILCE-7RM4A",new CameraMetadata("SONY","SONY ILCE-7RM4A","","","","","").camera());
        }
    }
    @Test public void paletteTracksOriginalPhotoColorsAndFlattensTransparency() throws Exception {
        Bitmap bitmap=Bitmap.createBitmap(500,100,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);Paint paint=new Paint();int[] colors={Color.RED,Color.GREEN,Color.BLUE,Color.YELLOW,Color.CYAN};for(int i=0;i<5;i++){paint.setColor(colors[i]);canvas.drawRect(i*100,0,(i+1)*100,100,paint);}int[] palette=PhotoPalette.colors(bitmap);assertArrayEquals(palette,PhotoPalette.colors(bitmap));for(int expected:colors){boolean present=false;for(int c:palette)if(c==expected)present=true;assertTrue(present);}bitmap.eraseColor(Color.TRANSPARENT);for(int c:PhotoPalette.colors(bitmap))assertEquals(Color.WHITE,c);bitmap.recycle();
    }
    @Test public void colorFramePreservesPhotoAndPlacesRealMetadataOutsideItAtAllSizes() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            AppTypography fonts=(AppTypography)field(controller.get(),"typography");CameraMetadata metadata=new CameraMetadata("SONY","ILCE-7RM4A","70mm","f/4","1/1250s","ISO100","2026.10.22 10:27");
            for(int[] shape:new int[][]{{400,300},{300,400},{300,300}}){Bitmap source=Bitmap.createBitmap(shape[0],shape[1],Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);for(int size:new int[]{1080,2160,4096}){ColorWatermarkRenderer.Frame g=ColorWatermarkRenderer.geometry(shape[0],shape[1],size);Bitmap result=ColorWatermarkRenderer.render(source,size,new ColorWatermarkRenderer.Spec("Nature's poetry",true,true),metadata,fonts);assertEquals(size,Math.max(result.getWidth(),result.getHeight()));assertEquals((double)shape[0]/shape[1],g.photo.width()/g.photo.height(),.0001);assertEquals(Color.BLUE,result.getPixel((int)g.photo.left+4,(int)g.photo.top+4));assertEquals(Color.BLUE,result.getPixel((int)g.photo.right-4,(int)g.photo.bottom-4));assertEquals(Color.WHITE,result.getPixel(0,0));assertTrue(g.photo.bottom<g.height);if(size==1080&&shape[0]==400)try(OutputStream out=new FileOutputStream("build/FilmFrame-v1113-color-render.jpg")){result.compress(Bitmap.CompressFormat.JPEG,95,out);}result.recycle();}source.recycle();}
        }
    }
    @Test public void legacyTextModeIsDisabled() {
        WatermarkRenderer.Spec old=new WatermarkRenderer.Spec(1,"Legacy",4,28,80,Color.BLACK);
        assertEquals(0,old.mode);
        assertTrue(WatermarkRenderer.bounds(1080,1080,old,null,null).isEmpty());
    }








    @Test public void importedImageWatermarkPreservesAlphaRatioAndNineAnchors() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            AppTypography fonts=(AppTypography)field(controller.get(),"typography");Bitmap image=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);Canvas mask=new Canvas(image);Paint paint=new Paint();paint.setColor(Color.RED);mask.drawRect(100,0,200,100,paint);
            for(int position=0;position<9;position++){WatermarkRenderer.Spec spec=new WatermarkRenderer.Spec(2,"",position,40,50,Color.BLACK);RectF box=WatermarkRenderer.bounds(1080,1080,spec,image,fonts);assertEquals(2.0,box.width()/box.height(),.001);Bitmap result=Bitmap.createBitmap(1080,1080,Bitmap.Config.ARGB_8888);result.eraseColor(Color.WHITE);WatermarkRenderer.draw(new Canvas(result),1080,1080,spec,image,fonts);assertEquals(Color.WHITE,result.getPixel((int)(box.left+box.width()*.25),Math.round(box.centerY())));int tinted=result.getPixel((int)(box.left+box.width()*.75),Math.round(box.centerY()));assertEquals(255,Color.red(tinted));assertEquals(127,Color.green(tinted),2);assertEquals(127,Color.blue(tinted),2);result.recycle();}image.recycle();
        }
    }





    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void imagePickerIsSeparatePersistsPngAndFailedReplacementKeepsPreviousWatermark() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);importFixture(activity,"image-watermark",600,400);switchPage(root,2);root.findViewWithTag("watermark:mode:2").performClick();root.findViewWithTag("watermark:image").performClick();Intent intent=Shadows.shadowOf(activity).getNextStartedActivity();assertEquals(Intent.ACTION_OPEN_DOCUMENT,intent.getAction());assertFalse(intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));
            Bitmap stamp=Bitmap.createBitmap(400,160,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(stamp);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.RED);c.drawCircle(80,80,60,p);p.setColor(Color.BLUE);c.drawRect(180,35,370,125,p);ByteArrayOutputStream png=new ByteArrayOutputStream();stamp.compress(Bitmap.CompressFormat.PNG,100,png);stamp.recycle();receive(activity,104,registerImage(activity,"png-stamp",png.toByteArray()));await(activity,()->!((Boolean)field(activity,"watermarkLoading")));assertEquals(1,((java.util.ArrayList<?>)field(activity,"photos")).size());assertEquals(2,field(activity,"watermarkMode"));Bitmap stored=(Bitmap)field(activity,"watermarkImage");assertEquals(0,Color.alpha(stored.getPixel(0,0)));root.findViewWithTag("watermark:position:8").performClick();long bytes=awaitSize(activity);File actual=exportSingleForSettings(activity);assertEquals(bytes,actual.length());java.nio.file.Files.copy(actual.toPath(),new File("build/FilmFrame-v1113-image-watermark.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-watermark-image.png");receive(activity,104,registerImage(activity,"invalid-watermark",new byte[]{1,2,3}));await(activity,()->!((Boolean)field(activity,"watermarkLoading")));assertSame(stored,field(activity,"watermarkImage"));assertEquals(2,field(activity,"watermarkMode"));assertTrue(new File((String)field(activity,"activeStampPath")).isFile());
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){assertEquals(0,field(controller.get(),"watermarkMode"));assertNull(field(controller.get(),"watermarkImage"));assertEquals(8,field(controller.get(),"watermarkPosition"));}
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void colorHomeReadsEachPhotosMetadataAndExportsMixedBatchWithMatchingParameters() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);layout(root,360,800);View home=root.findViewWithTag("home");assertNull(findText(home,"选择边框"));
            assertFalse(home instanceof ScrollView);
            for(int[] size:new int[][]{{320,520},{640,320},{360,800}}) {
                layout(root,size[0],size[1]);
                for(int i=0;i<4;i++) {
                    LinearLayout entry=root.findViewWithTag("home:"+i);
                    assertEquals(LinearLayout.HORIZONTAL,entry.getOrientation());
                    View preview=entry.getChildAt(0),title=entry.getChildAt(1);
                    assertTrue(preview.getHeight()>8);
                    assertEquals(entry.getWidth()/4f,preview.getWidth(),1f);
                    assertEquals(preview.getWidth(),preview.getHeight());
                    assertEquals(preview.getRight(),title.getLeft());
                    assertEquals(entry.getChildAt(2).getLeft(),title.getRight());
                    assertEquals(android.view.Gravity.CENTER,((TextView)title).getGravity()&android.view.Gravity.CENTER);
                    assertTrue(title.getBottom()<=entry.getHeight());
                    int[] position=new int[2];entry.getLocationOnScreen(position);
                    assertTrue(entry.getHeight()>=48);
                    int[] origin=new int[2];home.getLocationOnScreen(origin);
                    int bottom=position[1]-origin[1]+entry.getHeight();
                    assertTrue(position[1]>=origin[1]&&bottom<=home.getHeight());
                    if(i>0)assertTrue(entry.getTop()>=((View)root.findViewWithTag("home:"+(i-1))).getTop());
                }
            }saveScreenshot(root,"build/FilmFrame-v1110new-home-color.png");root.findViewWithTag("home:2").performClick();
            assertEquals(2,field(activity,"editorMode"));
            assertEquals(View.GONE,root.findViewWithTag("pages").getVisibility());
            assertFalse(root.findViewWithTag("colorOptions").isShown());
            assertNotNull(findText(root.findViewWithTag("nav:0"),"画框"));
            assertEquals(View.GONE,root.findViewWithTag("nav:1").getVisibility());
            assertEquals(View.GONE,root.findViewWithTag("nav:2").getVisibility());
            layout(root,360,800);
            saveScreenshot(root,"build/FilmFrame-v1110new-color-collapsed.png");
            switchPage(root,0);
            assertTrue(root.findViewWithTag("colorOptions").isShown());
            activity.onBackPressed();
            assertEquals(View.GONE,root.findViewWithTag("pages").getVisibility());
            switchPage(root,0);
            Uri one=exifFixture(activity,"color-one",600,400,"SONY","ILCE-7RM4A"),two=exifFixture(activity,"color-two",400,600,"NIKON","Z 6");receive(activity,101,one);await(activity,()->field(activity,"previewBitmap")!=null);String metadataText=((TextView)root.findViewWithTag("color:metadata")).getText().toString();assertTrue(metadataText.contains("SONY"));assertTrue(metadataText.endsWith("2026.10.22 10:27"));receive(activity,101,two);await(activity,()->field(activity,"previewBitmap")!=null);
            root.findViewWithTag("color:date").performClick();
            root.findViewWithTag("color:camera").performClick();
            ((EditText)root.findViewWithTag("color:title")).setText("A");
            syncPhotos(root);selectPhoto(activity,root,1);
            assertFalse((Boolean)field(activity,"colorDate"));assertFalse((Boolean)field(activity,"colorCamera"));
            assertEquals("A",field(activity,"colorTitle"));
            assertFalse(root.findViewWithTag("camera:mode:0").isShown());
            assertFalse(root.findViewWithTag("color:metadata").isShown());
            ((EditText)root.findViewWithTag("color:title")).setText("");
            syncPhotos(root);selectPhoto(activity,root,0);
            assertEquals("",field(activity,"colorTitle"));
            ((EditText)root.findViewWithTag("color:title")).setText("Nature's poetry");
            selectPhoto(activity,root,0);root.findViewWithTag("color:date").performClick();root.findViewWithTag("color:camera").performClick();
            syncPhotos(root);selectPhoto(activity,root,1);
            assertEquals("Nature's poetry",field(activity,"colorTitle"));
            assertTrue(root.findViewWithTag("camera:mode:0").isShown());
            String ownInfo=((TextView)root.findViewWithTag("color:metadata")).getText().toString();
            assertTrue(ownInfo,ownInfo.contains("NIKON")&&ownInfo.endsWith("2025.03.14 16:35"));
            root.findViewWithTag("thumbnail:0").performClick();await(activity,()->field(activity,"previewBitmap")!=null);((EditText)root.findViewWithTag("color:title")).setText("Nature's poetry");layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1110new-color-editor.png");long bytes=awaitSize(activity);
            File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");java.util.Set<String> before=new java.util.HashSet<>();if(folder.list()!=null)java.util.Collections.addAll(before,folder.list());findButton(root,"导出").performClick();android.app.Dialog popup=org.robolectric.shadows.ShadowDialog.getLatestDialog();savePopup(activity,popup,"build/FilmFrame-v1110new-color-export-popup.png");dialogContent(popup,320).findViewWithTag("export:confirm").performClick();assertFalse(root.findViewWithTag("color:camera").isEnabled());await(activity,()->!((Boolean)field(activity,"busy")));int count=0;AppTypography fonts=(AppTypography)field(activity,"typography");
            for(File file:folder.listFiles())if(!before.contains(file.getName())){Uri source=file.getName().endsWith("0001.jpg")?one:two;Bitmap photo=FrameRenderer.decode(activity.getContentResolver(),source,2160);Bitmap expected=ColorWatermarkRenderer.render(photo,2160,new ColorWatermarkRenderer.Spec("Nature's poetry",true,true),CameraMetadata.read(activity.getContentResolver(),source),fonts);assertEquals(JpegSizeEstimator.measure(expected,90),file.length());Bitmap jpg=BitmapFactory.decodeFile(file.getAbsolutePath());assertEquals(expected.getWidth(),jpg.getWidth());assertEquals(expected.getHeight(),jpg.getHeight());jpg.recycle();expected.recycle();photo.recycle();if(source.equals(one)){assertEquals(bytes,file.length());java.nio.file.Files.copy(file.toPath(),new File("build/FilmFrame-v1110new-color-example.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}count++;}assertEquals(2,count);org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();root.findViewWithTag("color:camera").performClick();root.findViewWithTag("color:date").performClick();assertFalse((Boolean)field(activity,"colorCamera"));assertFalse((Boolean)field(activity,"colorDate"));root.findViewWithTag("remove:1").performClick();long plain=awaitSize(activity);assertNotEquals(bytes,plain);assertEquals(plain,exportSingleForSettings(activity).length());
        }
    }
    @Test @Config(qualifiers="w320dp-h568dp-mdpi") public void smallWatermarkAndColorPanelsScrollAndRestoreSettings() throws Exception {
        android.os.Bundle restored=new android.os.Bundle();
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);importFixture(activity,"small-wm",600,400);switchPage(root,2);assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(activity,"mark613",Color.RED);root.findViewWithTag("watermark:position:6").performClick();layout(root,320,520);ScrollView scroll=root.findViewWithTag("watermarkScroll");scroll.scrollTo(0,scroll.getChildAt(0).getHeight());assertTrue(scroll.getScrollY()>0);int[] at=new int[2];root.findViewWithTag("watermark:position:8").getLocationOnScreen(at);assertTrue(at[1]+root.findViewWithTag("watermark:position:8").getHeight()<=root.findViewWithTag("nav:0").getTop()+((View)root.findViewWithTag("nav:0").getParent().getParent()).getTop()+8);saveScreenshot(root,"build/FilmFrame-v1113-watermark-small.png");root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);((EditText)root.findViewWithTag("color:title")).setText("周末摄影");layout(root,320,520);assertTrue(root.findViewWithTag("preview").getHeight()>60);assertTrue(root.findViewWithTag("colorScroll").isShown());saveScreenshot(root,"build/FilmFrame-v1113-color-small.png");controller.saveInstanceState(restored);
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create(restored).start().resume().visible()){MainActivity activity=controller.get();assertEquals(2,field(activity,"editorMode"));assertEquals("周末摄影",field(activity,"colorTitle"));assertEquals(8,field(activity,"watermarkPosition"));assertEquals(0,field(activity,"watermarkMode"));}
    }

    private void saveNamedPreset(MainActivity activity,ViewGroup root,int kind,String name) throws Exception {
        root.findViewWithTag("preset:save:"+kind).performClick();android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();ViewGroup card=dialogContent(dialog,320);((EditText)card.findViewWithTag("preset:name")).setText(name);savePopup(activity,dialog,"build/FilmFrame-v1113-preset-dialog.png");card.findViewWithTag("preset:confirm").performClick();await(activity,()->!((Boolean)field(activity,"presetSaving")));
    }









    private void importSolidStamp(MainActivity activity,String key,int color) throws Exception {Bitmap bitmap=Bitmap.createBitmap(120,60,Bitmap.Config.ARGB_8888);bitmap.eraseColor(color);ByteArrayOutputStream out=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle();receive(activity,104,registerImage(activity,key,out.toByteArray()));await(activity,()->!((Boolean)field(activity,"watermarkLoading")));}
    @Test public void imagePresetOwnsIndependentPngAndRestoresAfterReplacementAndRestart() throws Exception {
        String redId;
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);switchPage(root,2);importSolidStamp(activity,"preset-red",Color.RED);saveNamedPreset(activity,root,0,"红色签名");PresetStore store=(PresetStore)field(activity,"presets");redId=store.list(0).get(0).getString("id");importSolidStamp(activity,"preset-blue",Color.BLUE);saveNamedPreset(activity,root,0,"蓝色签名");assertEquals(2,store.list(0).size());assertEquals(Color.BLUE,((Bitmap)field(activity,"watermarkImage")).getPixel(30,30));
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity activity=controller.get();ViewGroup root=activity.findViewById(android.R.id.content);switchPage(root,2);assertNull(field(activity,"watermarkImage"));importFixture(activity,"preset-image-export",400,300);root.findViewWithTag("preset:item:"+redId).performClick();await(activity,()->!((Boolean)field(activity,"watermarkLoading")));assertEquals(2,field(activity,"watermarkMode"));assertEquals(Color.RED,((Bitmap)field(activity,"watermarkImage")).getPixel(30,30));PresetStore store=(PresetStore)field(activity,"presets");assertEquals(2,store.list(0).size());importFixture(activity,"preset-image-export",400,300);assertEquals(awaitSize(activity),exportSingleForSettings(activity).length());
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){assertNull(field(controller.get(),"watermarkImage"));}
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void customCameraMetadataPersistsAndExifRemainsSelectable() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);assertNull(root.findViewWithTag("preset:save:2"));Uri uri=exifFixture(a,"custom-camera",600,400,"FUJIFILM","X-T5");receive(a,101,uri);await(a,()->field(a,"previewBitmap")!=null);assertTrue(((TextView)root.findViewWithTag("color:metadata")).getText().toString().contains("FUJIFILM"));root.findViewWithTag("camera:mode:1").performClick();String[] values={"Nikon","Z8","50mm","f/1.8","1/250s","ISO400"};for(int i=0;i<6;i++)((EditText)root.findViewWithTag("camera:custom:"+i)).setText(values[i]);assertTrue(((TextView)root.findViewWithTag("color:metadata")).getText().toString().contains("Nikon"));assertEquals(awaitSize(a),exportSingleForSettings(a).length());layout(root,390,860);((ScrollView)root.findViewWithTag("colorScroll")).scrollTo(0,160);saveScreenshot(root,"build/FilmFrame-v1113-camera-custom.png");((ScrollView)root.findViewWithTag("colorScroll")).scrollTo(0,900);saveScreenshot(root,"build/FilmFrame-v1113-camera-parameters.png");root.findViewWithTag("camera:mode:0").performClick();assertTrue(((TextView)root.findViewWithTag("color:metadata")).getText().toString().contains("FUJIFILM"));assertEquals(awaitSize(a),exportSingleForSettings(a).length());root.findViewWithTag("camera:mode:1").performClick();
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity a=controller.get();assertFalse((Boolean)field(a,"cameraCustom"));assertEquals("",((String[])field(a,"customCamera"))[0]);}
    }

    private void swipePhoto(View view,float dx,float dy){long t=android.os.SystemClock.uptimeMillis();for(int i=0;i<3;i++){MotionEvent e=MotionEvent.obtain(t,t+i*60,i==0?MotionEvent.ACTION_DOWN:i==1?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_UP,view.getWidth()/2f+(i==0?0:dx),view.getHeight()/2f+(i==0?0:dy),0);view.dispatchTouchEvent(e);e.recycle();}}
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void collapsedEntryBothEditorsSwipePhotosAndHomeShowsVersion() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);layout(root,360,800);assertNotNull(root.findViewWithTag("home:1"));assertNotNull(findText(root,"色卡边框"));assertEquals("v1.11.2",((TextView)root.findViewWithTag("home:version")).getText().toString());saveScreenshot(root,"build/FilmFrame-v1113-home.png");root.findViewWithTag("home:0").performClick();importFixture(a,"swipe-one",600,400);importFixture(a,"swipe-two",400,600);layout(root,360,800);assertEquals(View.GONE,root.findViewWithTag("pages").getVisibility());assertFalse((Boolean)field(a,"panelExpanded"));assertTrue(root.findViewWithTag("photoArea").getHeight()>600);saveScreenshot(root,"build/FilmFrame-v1113-collapsed.png");
            for(int mode:new int[]{0,1,2}){if(mode!=0){root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:"+mode).performClick();layout(root,360,800);}View photo=root.findViewWithTag("preview");swipePhoto(photo,-120,0);await(a,()->field(a,"previewBitmap")!=null);assertEquals(1,field(a,"index"));swipePhoto(photo,-120,0);assertEquals(1,field(a,"index"));swipePhoto(photo,120,0);await(a,()->field(a,"previewBitmap")!=null);assertEquals(0,field(a,"index"));swipePhoto(photo,0,120);assertEquals(0,field(a,"index"));}
            root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();root.findViewWithTag("nav:2").performClick();layout(root,360,800);assertTrue((Boolean)field(a,"panelExpanded"));assertEquals(View.VISIBLE,root.findViewWithTag("pages").getVisibility());assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();assertNotNull(root.findViewWithTag("watermark:position:0"));assertNotNull(root.findViewWithTag("watermark:position:6"));((SeekBar)root.findViewWithTag("watermark:margin")).setProgress(85);assertEquals(85,field(a,"watermarkMarginTenths"));layout(root,360,800);ScrollView scroll=root.findViewWithTag("watermarkScroll");scroll.scrollTo(0,scroll.getChildAt(0).getHeight());saveScreenshot(root,"build/FilmFrame-v1113-margin.png");long size=awaitSize(a);root.findViewWithTag("remove:1").performClick();size=awaitSize(a);assertEquals(size,exportSingleForSettings(a).length());root.findViewWithTag("nav:2").performClick();assertFalse((Boolean)field(a,"panelExpanded"));
        }
    }
    @Test public void watermarkMarginMovesBottomAnchorsAndPersistsWithPreset() throws Exception {
        WatermarkRenderer.Spec zero=new WatermarkRenderer.Spec(2,"",8,28,100,Color.BLACK,0),inset=new WatermarkRenderer.Spec(2,"",8,28,100,Color.BLACK,8.5);Bitmap image=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);image.eraseColor(Color.RED);
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity a=controller.get();AppTypography fonts=(AppTypography)field(a,"typography");RectF b=WatermarkRenderer.bounds(1080,864,inset,image,fonts);assertEquals(864*.085,864-b.bottom,.1);assertEquals(864*.085,1080-b.right,.1);assertEquals(864,WatermarkRenderer.bounds(1080,864,zero,image,fonts).bottom,.1);ViewGroup root=a.findViewById(android.R.id.content);switchPage(root,2);assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(a,"mark658",Color.RED);((SeekBar)root.findViewWithTag("watermark:margin")).setProgress(85);saveNamedPreset(a,root,0,"边距预设");((SeekBar)root.findViewWithTag("watermark:margin")).setProgress(0);PresetStore store=(PresetStore)field(a,"presets");root.findViewWithTag("preset:item:"+store.list(0).get(0).getString("id")).performClick();assertEquals(85,field(a,"watermarkMarginTenths"));assertEquals(85,((SeekBar)root.findViewWithTag("watermark:margin")).getProgress());}image.recycle();
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){assertEquals(500,field(controller.get(),"watermarkMarginTenths"));}
    }

    @Test public void watermarkAlwaysFitsOutsidePhotoAcrossRatiosSizesAndEdgeRatios() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){AppTypography fonts=(AppTypography)field(controller.get(),"typography");Bitmap image=Bitmap.createBitmap(100,300,Bitmap.Config.ARGB_8888);image.eraseColor(Color.RED);
            for(int ratio=0;ratio<8;ratio++)for(int[] shape:new int[][]{{400,300},{300,400},{100,100}})for(int mode:new int[]{2})for(double edge:new double[]{0,50,100}){int[] d=CanvasSpec.dimensions(ratio,1080);WatermarkRenderer.Spec spec=new WatermarkRenderer.Spec(mode,"摄影 FilmFrame",8,70,100,Color.BLACK,edge);FrameGeometry g=PhotoShadow.geometry(shape[0],shape[1],0,WatermarkRenderer.reserveVertical(0,d[0],d[1],spec),5,d[0],d[1],PhotoShadow.Spec.NONE);RectF box=WatermarkRenderer.outsideBounds(g,spec,image,fonts);assertFalse(box.isEmpty());assertTrue(box.top>=g.top+g.height+g.border);assertTrue(box.bottom<=d[1]+.1);assertTrue(box.left>=0&&box.right<=d[0]);assertFalse(RectF.intersects(box,new RectF(g.left,g.top,g.left+g.width,g.top+g.height)));}
            image.recycle();
        }
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void openingHasNoHorizontalSlideAllSlidersHaveSteppersAndPhotoAnimatorRuns() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);root.findViewWithTag("nav:0").performClick();root.findViewWithTag("nav:2").performClick();SlidingPages host=root.findViewWithTag("pages");assertFalse(host.isTransitioning());for(int i=0;i<3;i++)assertEquals(0,root.findViewWithTag("page:"+i).getTranslationX(),0);assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();
            for(String tag:new String[]{"margin","verticalMargin","corner","border","shadowSize","shadowAngle","watermark:size","watermark:opacity","watermark:margin"}){SeekBar seek=root.findViewWithTag(tag);assertNotNull(root.findViewWithTag(tag+":minus"));assertNotNull(root.findViewWithTag(tag+":plus"));if(seek.isEnabled()){int original=seek.getProgress();root.findViewWithTag(tag+":plus").performClick();assertEquals(Math.min(seek.getMax(),original+1),seek.getProgress());root.findViewWithTag(tag+":minus").performClick();}}
            View settings=(View)field(a,"exportSettings");SeekBar quality=settings.findViewWithTag("quality");int before=quality.getProgress();settings.findViewWithTag("quality:plus").performClick();assertEquals(before+1,quality.getProgress());assertNotNull(settings.findViewWithTag("quality:minus"));importFixture(a,"motion-test",600,400);layout(root,360,800);
            View preview=root.findViewWithTag("preview");java.lang.reflect.Method capture=preview.getClass().getDeclaredMethod("captureSlide",int.class),start=preview.getClass().getDeclaredMethod("startPhotoSlide");capture.setAccessible(true);start.setAccessible(true);capture.invoke(preview,1);start.invoke(preview);java.lang.reflect.Field animation=preview.getClass().getDeclaredField("photoAnimation");animation.setAccessible(true);android.animation.ValueAnimator animator=(android.animation.ValueAnimator)animation.get(preview);assertNotNull(animator);assertEquals(220,animator.getDuration());animator.setCurrentPlayTime(100);Bitmap both=Bitmap.createBitmap(360,800,Bitmap.Config.ARGB_8888);root.draw(new Canvas(both));int ink=0;for(int px=0;px<360;px+=10)for(int py=0;py<800;py+=10)if(both.getPixel(px,py)!=0xFFF5F5F0)ink++;assertTrue(ink>100);both.recycle();saveScreenshot(root,"build/FilmFrame-v1113-photo-motion.png");animator.end();assertNull(animation.get(preview));layout(root,360,800);ScrollView scroll=root.findViewWithTag("watermarkScroll");scroll.scrollTo(0,scroll.getChildAt(0).getHeight());saveScreenshot(root,"build/FilmFrame-v1113-safe-watermark.png");
        }
    }

    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void threeDestinationsSquareFrameAndSimpleOverlayHaveSeparateSettings() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);assertEquals(View.GONE,root.findViewWithTag("borderRow").getVisibility());assertEquals(View.VISIBLE,root.findViewWithTag("shadowRow").getVisibility());assertEquals(View.VISIBLE,root.findViewWithTag("ratioPicker").getVisibility());importFixture(a,"new-modes",400,600);
            CompoundButton shadow=root.findViewWithTag("shadowSwitch");
            assertFalse(shadow.isChecked());
            assertEquals(View.GONE,root.findViewWithTag("shadowDetails").getVisibility());
            shadow.performClick();
            assertEquals(View.VISIBLE,root.findViewWithTag("shadowDetails").getVisibility());
            layout(root,360,800);
            ScrollView frameScroll=root.findViewWithTag("frameScroll");
            frameScroll.scrollTo(0,frameScroll.getChildAt(0).getHeight());
            saveScreenshot(root,"build/FilmFrame-v1113-simple-shadow.png");
            long shadowBytes=awaitSize(a);
            File shadedFile=exportSingleForSettings(a);
            assertEquals(shadowBytes,shadedFile.length());
            Bitmap shaded=BitmapFactory.decodeFile(shadedFile.getAbsolutePath());
            FrameGeometry original=SimpleFrameGeometry.geometry(400,600,2,2,-1,2160);
            FrameGeometry framed=PhotoShadow.reserveForSimpleFrame(original,400,600,new PhotoShadow.Spec(true,4,45));
            assertEquals(original.canvasWidth,shaded.getWidth());
            assertEquals(original.canvasHeight,shaded.getHeight());
            assertTrue(Color.red(shaded.getPixel(framed.left+framed.width+3,shaded.getHeight()/2))<245);
            shaded.recycle();
            shadow.performClick();
            assertEquals(View.GONE,root.findViewWithTag("shadowDetails").getVisibility());
            ((SeekBar)root.findViewWithTag("margin")).setProgress(100);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(150);((SeekBar)root.findViewWithTag("corner")).setProgress(100);switchPage(root,2);assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(a,"mark701",Color.RED);root.findViewWithTag("watermark:position:4").performClick();assertEquals(500,field(a,"watermarkX"));assertEquals(500,field(a,"watermarkY"));assertEquals(awaitSize(a),exportSingleForSettings(a).length());layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-simple-overlay.png");
            root.findViewWithTag("editor:back").performClick();layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-home.png");root.findViewWithTag("home:1").performClick();root.findViewWithTag("nav:0").performClick();layout(root,360,800);assertEquals(View.GONE,root.findViewWithTag("nav:1").getVisibility());assertEquals(View.GONE,((View)root.findViewWithTag("verticalMargin").getParent()).getVisibility());assertEquals(3,field(a,"borderTenths"));assertNotNull(findText(root,"最小留白  3.0"));assertEquals(View.VISIBLE,root.findViewWithTag("borderRow").getVisibility());((SeekBar)root.findViewWithTag("margin")).setProgress(80);((SeekBar)root.findViewWithTag("corner")).setProgress(55);((CompoundButton)root.findViewWithTag("shadowSwitch")).setChecked(true);layout(root,360,800);saveScreenshot(root,"build/FilmFrame-v1113-square-frame.png");File square=exportSingleForSettings(a);Bitmap jpg=BitmapFactory.decodeFile(square.getAbsolutePath());assertEquals(2160,jpg.getWidth());assertEquals(2160,jpg.getHeight());jpg.recycle();assertEquals(awaitSize(a),square.length());
            for(int choice:new int[]{1,2,0}){
                root.findViewWithTag("filmRatio:"+choice).performClick();
                layout(root,360,800);
                if(choice==1){assertEquals(0,root.findViewWithTag("frameScroll").getScrollY());saveScreenshot(root,"build/film-ratios.png");}
                long estimate=awaitSize(a);File film=exportSingleForSettings(a);
                Bitmap check=BitmapFactory.decodeFile(film.getAbsolutePath());
                assertEquals(choice==1?1620:choice==2?1215:2160,check.getWidth());assertEquals(2160,check.getHeight());
                assertEquals(estimate,film.length());check.recycle();
            }
            switchPage(root,2);assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(a,"mark712",Color.RED);assertEquals(View.GONE,root.findViewWithTag("watermark:position:0").getVisibility());assertEquals(View.GONE,((View)root.findViewWithTag("watermark:x").getParent()).getVisibility());assertEquals(View.VISIBLE,((View)root.findViewWithTag("watermark:margin").getParent()).getVisibility());layout(root,360,800);ScrollView scroll=root.findViewWithTag("watermarkScroll");scroll.scrollTo(0,scroll.getChildAt(0).getHeight());saveScreenshot(root,"build/FilmFrame-v1113-square-watermark.png");
            root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertEquals(0,field(a,"cornerTenths"));assertEquals(1000,field(a,"watermarkX"));assertEquals(1000,field(a,"watermarkY"));assertEquals(0,(Double)invokeBorder(a),0);assertEquals(awaitSize(a),exportSingleForSettings(a).length());switchPage(root,2);((SeekBar)root.findViewWithTag("watermark:x")).setProgress(270);((SeekBar)root.findViewWithTag("watermark:y")).setProgress(380);importSolidStamp(a,"preset-image",Color.RED);saveNamedPreset(a,root,0,"自由位置");((SeekBar)root.findViewWithTag("watermark:x")).setProgress(0);PresetStore store=(PresetStore)field(a,"presets");root.findViewWithTag("preset:item:"+store.list(0).get(0).getString("id")).performClick();await(a,()->!((Boolean)field(a,"watermarkLoading")));assertEquals(270,field(a,"watermarkX"));assertEquals(380,field(a,"watermarkY"));layout(root,360,800);scroll=root.findViewWithTag("watermarkScroll");scroll.scrollTo(0,scroll.getChildAt(0).getHeight());saveScreenshot(root,"build/FilmFrame-v1113-free-position.png");
        }
    }
    @Test public void freeWatermarkCanCoverPhotoAndBothAxesReachWholeCanvas() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){AppTypography fonts=(AppTypography)field(controller.get(),"typography");Bitmap stamp=Bitmap.createBitmap(100,50,Bitmap.Config.ARGB_8888);stamp.eraseColor(Color.BLUE);WatermarkRenderer.Spec spec=new WatermarkRenderer.Spec(2,"",4,30,100,Color.BLACK,50);for(int ratio=1;ratio<8;ratio++){int[] d=CanvasSpec.dimensions(ratio,1080);for(double x:new double[]{0,27,50,100})for(double y:new double[]{0,38,50,100}){RectF box=WatermarkRenderer.freeBounds(d[0],d[1],spec,stamp,fonts,x,y);assertTrue(box.left>=0&&box.top>=0&&box.right<=d[0]+.1&&box.bottom<=d[1]+.1);}Bitmap photo=Bitmap.createBitmap(d[0],d[1],Bitmap.Config.ARGB_8888);photo.eraseColor(Color.RED);WatermarkRenderer.drawFree(new Canvas(photo),d[0],d[1],spec,stamp,fonts,50,50);assertEquals(Color.BLUE,photo.getPixel(d[0]/2,d[1]/2));photo.recycle();}stamp.recycle();}
    }
    @Test public void reopeningEditorsAndColdStartResetActiveWatermark() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);importSolidStamp(a,"simple-profile-red",Color.RED);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:1").performClick();assertNull(field(a,"watermarkImage"));importSolidStamp(a,"square-profile-blue",Color.BLUE);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();assertNull(field(a,"watermarkImage"));}
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){assertNull(field(controller.get(),"watermarkImage"));assertEquals(0,field(controller.get(),"watermarkMode"));}
    }

    @Test public void simpleThicknessAndPresetRatiosPreservePhotoAndEqualPixels() throws Exception {
        for(int[] shape:new int[][]{{600,400},{400,600},{800,800},{2400,300},{300,2400}})for(int longest:new int[]{1080,2160,4096}){
            FrameGeometry equal=SimpleFrameGeometry.geometry(shape[0],shape[1],10,10,-1,longest);assertEquals(longest,Math.max(equal.canvasWidth,equal.canvasHeight));assertTrue(Math.abs(equal.left-equal.top)<=1);assertEquals((double)shape[0]/shape[1],(double)equal.width/equal.height,((double)shape[0]/shape[1]+1)/equal.height);
            for(int ratio:CanvasSpec.DISPLAY_ORDER){FrameGeometry g=SimpleFrameGeometry.geometry(shape[0],shape[1],10,10,ratio,longest);int[] target=CanvasSpec.dimensions(ratio,longest);assertEquals(target[0],g.canvasWidth);assertEquals(target[1],g.canvasHeight);assertTrue(g.left>=0&&g.top>=0&&g.left+g.width<=g.canvasWidth&&g.top+g.height<=g.canvasHeight);assertEquals((double)shape[0]/shape[1],(double)g.width/g.height,((double)shape[0]/shape[1]+1)/g.height);}
        }
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void equalBordersRatiosAndFrostedTransparencyAffectRealJpegs() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);importFixture(a,"new-border-axes",600,400);CompoundButton equal=root.findViewWithTag("equalSwitch");equal.setChecked(true);((SeekBar)root.findViewWithTag("margin")).setProgress(150);assertEquals(150,field(a,"verticalMarginTenths"));((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(180);assertEquals(180,field(a,"marginTenths"));assertFalse((Boolean)field(a,"ratioLocked"));layout(root,390,860);saveScreenshot(root,"build/FilmFrame-v1113-equal-borders.png");switchPage(root,1);root.findViewWithTag("ratioPicker").performClick();((PopupWindow)field(a,"ratioMenu")).getContentView().findViewWithTag("ratio:15").performClick();assertFalse(equal.isChecked());assertTrue((Boolean)field(a,"ratioLocked"));assertTrue((Integer)field(a,"verticalMarginTenths")!=(Integer)field(a,"marginTenths"));File ratioFile=exportSingleForSettings(a);Bitmap jpg=BitmapFactory.decodeFile(ratioFile.getAbsolutePath());assertEquals(2160,jpg.getWidth());assertEquals(919,jpg.getHeight());jpg.recycle();assertEquals(awaitSize(a),ratioFile.length());
            root.findViewWithTag("background:2").performClick();SeekBar blur=root.findViewWithTag("frost:blur");blur.setProgress(0);File sharp=exportSingleForSettings(a);long sharpBytes=sharp.length();assertEquals(awaitSize(a),sharpBytes);blur.setProgress(100);root.findViewWithTag("frost:blur:minus").performClick();assertEquals(99,field(a,"frostBlur"));root.findViewWithTag("frost:blur:plus").performClick();assertEquals(100,field(a,"frostBlur"));File blurred=exportSingleForSettings(a);assertEquals(awaitSize(a),blurred.length());assertNotEquals(sharpBytes,blurred.length());layout(root,390,860);saveScreenshot(root,"build/FilmFrame-v1113-frost-opacity.png");java.nio.file.Files.copy(blurred.toPath(),new File("build/FilmFrame-v1113-frost-example.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            switchPage(root,0);((SeekBar)root.findViewWithTag("margin")).setProgress(140);assertFalse((Boolean)field(a,"ratioLocked"));assertTrue(((TextView)field(a,"canvasSummary")).getText().toString().contains("自由"));assertEquals(awaitSize(a),exportSingleForSettings(a).length());
        }
    }







    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void neighboringPhotosPreloadAndSwipesReuseBitmapsInAllModes() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);java.util.ArrayList<Uri> uris=new java.util.ArrayList<>();for(int i=0;i<6;i++){File file=fixture(a,"cache-photo-"+i+".jpg",i%2==0?600:400,i%2==0?400:600,Color.rgb(30+i*20,100,80));Uri uri=Uri.parse("content://preload/"+i);byte[] bytes=java.nio.file.Files.readAllBytes(file.toPath());Shadows.shadowOf(a.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(bytes));uris.add(uri);}ClipData clip=ClipData.newRawUri("batch",uris.get(0));for(int i=1;i<uris.size();i++)clip.addItem(new ClipData.Item(uris.get(i)));Intent data=new Intent();data.setClipData(clip);java.lang.reflect.Method imported=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);imported.setAccessible(true);imported.invoke(a,101,android.app.Activity.RESULT_OK,data);await(a,()->field(a,"previewBitmap")!=null);android.util.LruCache cache=(android.util.LruCache)field(a,"previewCache");await(a,()->cache.get(uris.get(1).toString())!=null&&cache.get(uris.get(2).toString())!=null);Object entry=cache.get(uris.get(1).toString());java.lang.reflect.Field bitmapField=entry.getClass().getDeclaredField("bitmap");bitmapField.setAccessible(true);Bitmap second=(Bitmap)bitmapField.get(entry);assertEquals(0,field(a,"index"));layout(root,360,800);View preview=root.findViewWithTag("preview");int hits=(Integer)field(a,"previewCacheHits");swipePhoto(preview,-100,0);assertEquals(1,field(a,"index"));assertSame(second,field(a,"previewBitmap"));assertTrue((Integer)field(a,"previewCacheHits")>hits);java.lang.reflect.Field animation=preview.getClass().getDeclaredField("photoAnimation");animation.setAccessible(true);android.animation.ValueAnimator animator=(android.animation.ValueAnimator)animation.get(preview);assertNotNull(animator);animator.setCurrentPlayTime(80);Bitmap visible=Bitmap.createBitmap(preview.getWidth(),preview.getHeight(),Bitmap.Config.ARGB_8888);preview.draw(new Canvas(visible));swipePhoto(preview,100,0);java.lang.reflect.Field outgoing=preview.getClass().getDeclaredField("slideSnapshot");outgoing.setAccessible(true);assertTrue(visible.sameAs((Bitmap)outgoing.get(preview)));visible.recycle();assertEquals(0,field(a,"index"));assertFalse(second.isRecycled());
            root.findViewWithTag("thumbnail:5").performClick();root.findViewWithTag("thumbnail:0").performClick();root.findViewWithTag("thumbnail:5").performClick();await(a,()->field(a,"previewBitmap")!=null);assertEquals(5,field(a,"index"));assertEquals(600,((Bitmap)field(a,"previewBitmap")).getHeight());root.findViewWithTag("thumbnail:0").performClick();await(a,()->field(a,"previewBitmap")!=null);
            for(int mode:new int[]{1,2,0}){root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:"+mode).performClick();layout(root,360,800);swipePhoto(preview,-100,0);assertEquals(1,field(a,"index"));assertSame(second,field(a,"previewBitmap"));swipePhoto(preview,100,0);assertEquals(0,field(a,"index"));}assertTrue(cache.size()<=24*1024*1024);root.findViewWithTag("action:clear").performClick();android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();findButton(dialog.getWindow().getDecorView(),"清空").performClick();assertNull(field(a,"previewBitmap"));assertEquals(0,cache.size());await(a,()->((java.util.HashSet)field(a,"pendingPreviews")).isEmpty());assertEquals(0,cache.size());assertTrue(second.isRecycled());
        }
    }

    private void addFreshPhoto(MainActivity a,String key,int w,int h) throws Exception {File file=fixture(a,key+".jpg",w,h,Color.rgb(75,120,102));receive(a,101,registerImage(a,key,java.nio.file.Files.readAllBytes(file.toPath())));await(a,()->field(a,"previewBitmap")!=null);}
    private void selectPhoto(MainActivity a,ViewGroup root,int at) throws Exception {root.findViewWithTag("thumbnail:"+at).performClick();await(a,()->field(a,"previewBitmap")!=null);assertEquals(at,field(a,"index"));}
    private void syncPhotos(ViewGroup root){root.findViewWithTag("sync:all").performClick();android.app.Dialog popup=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertFalse(popup instanceof android.app.AlertDialog);popup.dismiss();}
    private java.util.List<File> exportBatch(MainActivity a) throws Exception {File directory=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");java.util.HashSet<String> old=new java.util.HashSet<>();if(directory.list()!=null)java.util.Collections.addAll(old,directory.list());java.lang.reflect.Method export=MainActivity.class.getDeclaredMethod("beginExport");export.setAccessible(true);export.invoke(a);await(a,()->!((Boolean)field(a,"busy")));java.util.List<File> added=new java.util.ArrayList<>();for(File file:directory.listFiles())if(!old.contains(file.getName()))added.add(file);java.util.Collections.sort(added,(x,y)->x.getName().compareTo(y.getName()));org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();return added;}
    @Test @Config(qualifiers="w390dp-h860dp-mdpi") public void freshDefaultsExactEightRatiosAndPinnedSyncControl() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);root.findViewWithTag("home:0").performClick();assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertTrue((Boolean)field(a,"equalBorders"));assertFalse((Boolean)field(a,"ratioLocked"));assertEquals(0,field(a,"backgroundMode"));assertEquals(0,field(a,"cornerTenths"));addFreshPhoto(a,"initial-original-frame",600,400);layout(root,390,860);saveScreenshot(root,"build/FilmFrame-v1113-initial-frame.png");File file=exportSingleForSettings(a);Bitmap jpg=BitmapFactory.decodeFile(file.getAbsolutePath());FrameGeometry expected=SimpleFrameGeometry.geometry(600,400,2,2,-1,2160);assertEquals(expected.canvasWidth,jpg.getWidth());assertEquals(expected.canvasHeight,jpg.getHeight());assertTrue(Math.abs(expected.left-expected.top)<=1);assertTrue(Color.red(jpg.getPixel(0,0))>250);jpg.recycle();assertFalse(root.findViewWithTag("sync:all").isEnabled());
            root.findViewWithTag("nav:1").performClick();layout(root,390,860);root.findViewWithTag("ratioPicker").performClick();ScrollView ratios=(ScrollView)((PopupWindow)field(a,"ratioMenu")).getContentView();ViewGroup choices=(ViewGroup)ratios.getChildAt(0);java.util.List<String> visible=new java.util.ArrayList<>();for(int i=0;i<choices.getChildCount();i++)if(choices.getChildAt(i).getVisibility()==View.VISIBLE)visible.add(((Button)choices.getChildAt(i)).getText().toString());assertArrayEquals(new String[]{"1:1","3:4","4:3","16:9","9:16","2:3","3:2","2.35:1"},visible.toArray(new String[0]));choices.findViewWithTag("ratio:0").performClick();assertTrue((Boolean)field(a,"ratioLocked"));assertFalse((Boolean)field(a,"equalBorders"));assertEquals(0,field(a,"canvasRatio"));Bitmap square=BitmapFactory.decodeFile(exportSingleForSettings(a).getAbsolutePath());assertEquals(2160,square.getWidth());assertEquals(2160,square.getHeight());square.recycle();ratios.scrollTo(0,0);saveScreenshot(root,"build/FilmFrame-v1113-ratio-options.png");
            for(int i=0;i<8;i++)addFreshPhoto(a,"pin-"+i,400,600);layout(root,390,860);View sync=root.findViewWithTag("sync:all");assertTrue(sync.isEnabled());int[] before=new int[2],after=new int[2];sync.getLocationOnScreen(before);HorizontalScrollView strip=root.findViewWithTag("thumbnails");strip.scrollTo(10000,0);sync.getLocationOnScreen(after);assertArrayEquals(before,after);assertEquals(root.findViewWithTag("thumbnailBar"),sync.getParent());assertTrue(before[0]+sync.getWidth()<=390);await(a,()->((java.util.HashSet)field(a,"pendingThumbnails")).isEmpty());saveScreenshot(root,"build/FilmFrame-v1113-pinned-sync.png");
        }
    }
    @Test @Config(qualifiers="w390dp-h860dp-mdpi") public void perPhotoEditsRemainIndependentAndExportUsesBatchSpecifications() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);addFreshPhoto(a,"individual-one",600,400);addFreshPhoto(a,"individual-two",400,600);((CompoundButton)root.findViewWithTag("equalSwitch")).setChecked(false);((SeekBar)root.findViewWithTag("margin")).setProgress(80);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(40);((SeekBar)root.findViewWithTag("corner")).setProgress(100);root.findViewWithTag("background:1").performClick();assertNull(root.findViewWithTag("watermark:mode:1"));assertNull(root.findViewWithTag("watermark:text"));assertNull(root.findViewWithTag("watermark:bold"));root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(a,"mark765",Color.RED);
            selectPhoto(a,root,1);assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertEquals(0,field(a,"backgroundMode"));assertEquals(0,field(a,"watermarkMode"));assertEquals(2160,field(a,"outputSize"));assertEquals(90,field(a,"quality"));assertEquals(0,field(a,"cornerTenths"));((SeekBar)root.findViewWithTag("margin")).setProgress(120);selectPhoto(a,root,0);assertEquals(80,field(a,"marginTenths"));assertEquals(40,field(a,"verticalMarginTenths"));assertEquals(2160,field(a,"outputSize"));assertEquals(90,field(a,"quality"));assertEquals(2,field(a,"watermarkMode"));assertNotNull(field(a,"watermarkImage"));syncPhotos(root);selectPhoto(a,root,1);assertEquals(80,field(a,"marginTenths"));assertEquals(40,field(a,"verticalMarginTenths"));assertEquals(100,field(a,"cornerTenths"));assertEquals(2160,field(a,"outputSize"));assertEquals(90,field(a,"quality"));assertEquals(2,field(a,"watermarkMode"));assertNotNull(field(a,"watermarkImage"));
            ((SeekBar)root.findViewWithTag("margin")).setProgress(150);((SeekBar)root.findViewWithTag("verticalMargin")).setProgress(60);root.findViewWithTag("background:2").performClick();((SeekBar)root.findViewWithTag("frost:blur")).setProgress(90);layout(root,390,860);
            findButton(root,"导出").performClick();
            android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();
            ViewGroup popup=dialogContent(dialog,350);
            assertNotNull(findText(popup,"应用于全部 2 张照片"));
            findButton(popup,"中").performClick();
            ((SeekBar)popup.findViewWithTag("quality")).setProgress(54);
            long secondBytes=awaitSize(a);
            savePopup(a,dialog,"build/FilmFrame-v1113-batch-settings.png");
            findButton(popup,"取消").performClick();
            selectPhoto(a,root,0);
            assertEquals(80,field(a,"marginTenths"));
            assertEquals(1,field(a,"backgroundMode"));
            assertEquals(55,field(a,"quality"));
            assertEquals(2160,field(a,"outputSize"));
            long firstBytes=awaitSize(a);java.util.List<File> files=exportBatch(a);assertEquals(2,files.size());assertEquals(firstBytes,files.get(0).length());assertEquals(secondBytes,files.get(1).length());Bitmap one=BitmapFactory.decodeFile(files.get(0).getAbsolutePath()),two=BitmapFactory.decodeFile(files.get(1).getAbsolutePath());assertEquals(2160,Math.max(one.getWidth(),one.getHeight()));assertEquals(2160,Math.max(two.getWidth(),two.getHeight()));assertTrue(Color.red(one.getPixel(0,0))<10);one.recycle();two.recycle();root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();assertEquals(20,field(a,"marginTenths"));assertEquals(20,field(a,"verticalMarginTenths"));assertEquals(0,field(a,"watermarkMode"));assertEquals(0,field(a,"backgroundMode"));assertEquals(55,field(a,"quality"));selectPhoto(a,root,1);assertEquals(20,field(a,"marginTenths"));assertEquals(2160,field(a,"outputSize"));
        }
    }
    @Test @Config(qualifiers="w390dp-h860dp-mdpi") public void imageWatermarksSyncWithoutMutableFileSharingAndExportIndependently() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);addFreshPhoto(a,"stamp-one",600,400);addFreshPhoto(a,"stamp-two",400,600);root.findViewWithTag("watermark:mode:2").performClick();importSolidStamp(a,"red-stamp",Color.RED);root.findViewWithTag("watermark:position:4").performClick();((SeekBar)root.findViewWithTag("watermark:opacity")).setProgress(90);String redPath=(String)field(a,"activeStampPath");saveNamedPreset(a,root,0,"保留红色");selectPhoto(a,root,1);assertNull(field(a,"watermarkImage"));assertEquals(0,field(a,"watermarkMode"));importSolidStamp(a,"blue-stamp",Color.BLUE);selectPhoto(a,root,0);assertEquals(Color.RED,((Bitmap)field(a,"watermarkImage")).getPixel(10,10));syncPhotos(root);selectPhoto(a,root,1);assertEquals(redPath,field(a,"activeStampPath"));importSolidStamp(a,"green-stamp",Color.GREEN);assertNotEquals(redPath,field(a,"activeStampPath"));selectPhoto(a,root,0);assertEquals(redPath,field(a,"activeStampPath"));assertEquals(Color.RED,((Bitmap)field(a,"watermarkImage")).getPixel(10,10));java.util.List<File> files=exportBatch(a);assertEquals(2,files.size());for(int i=0;i<2;i++){Bitmap jpg=BitmapFactory.decodeFile(files.get(i).getAbsolutePath());int center=jpg.getPixel(jpg.getWidth()/2,jpg.getHeight()/2);if(i==0)assertTrue(Color.red(center)>235&&Color.green(center)<20);else assertTrue(Color.green(center)>235&&Color.red(center)<20);jpg.recycle();}PresetStore store=(PresetStore)field(a,"presets");Bitmap preset=store.image(store.list(0).get(0));assertEquals(Color.RED,preset.getPixel(10,10));preset.recycle();
        }
    }
    @Test @Config(qualifiers="w390dp-h860dp-mdpi") public void cameraEditsSyncPerPhotoInputsCenterAndRotationKeepsSession() throws Exception {
        android.os.Bundle rotation=new android.os.Bundle();
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);receive(a,101,exifFixture(a,"camera-a",600,400,"SONY","A7"));receive(a,101,exifFixture(a,"camera-b",400,600,"NIKON","Z6"));await(a,()->field(a,"previewBitmap")!=null);root.findViewWithTag("camera:mode:1").performClick();String[] values={"Canon","R5","50","1.8","1/250","400"};for(int i=0;i<6;i++)((EditText)root.findViewWithTag("camera:custom:"+i)).setText(values[i]);String manual=((TextView)root.findViewWithTag("color:metadata")).getText().toString();
            assertTrue(manual,manual.contains("50mm   f/1.8   1/250s   ISO400"));
            ((EditText)root.findViewWithTag("color:title")).setText("Photo A");selectPhoto(a,root,1);assertFalse((Boolean)field(a,"cameraCustom"));assertEquals("Nature's poetry",field(a,"colorTitle"));assertTrue(((TextView)root.findViewWithTag("color:metadata")).getText().toString().contains("NIKON"));selectPhoto(a,root,0);assertTrue((Boolean)field(a,"cameraCustom"));assertEquals("R5",((String[])field(a,"customCamera"))[1]);syncPhotos(root);selectPhoto(a,root,1);assertFalse((Boolean)field(a,"cameraCustom"));assertEquals("",((String[])field(a,"customCamera"))[1]);root.findViewWithTag("camera:mode:1").performClick();for(int i=0;i<6;i++)((EditText)root.findViewWithTag("camera:custom:"+i)).setText(values[i]);((EditText)root.findViewWithTag("camera:custom:1")).setText("Z9");layout(root,390,860);((ScrollView)root.findViewWithTag("colorScroll")).scrollTo(0,10000);saveScreenshot(root,"build/FilmFrame-v1113-centered-inputs.png");
            for(int i=0;i<6;i++){EditText edit=root.findViewWithTag("camera:custom:"+i);assertEquals(Gravity.CENTER_VERTICAL,edit.getGravity()&Gravity.VERTICAL_GRAVITY_MASK);assertEquals(0,edit.getCompoundPaddingTop());assertEquals(0,edit.getCompoundPaddingBottom());assertEquals(0,edit.getScrollY());Bitmap text=Bitmap.createBitmap(edit.getWidth(),edit.getHeight(),Bitmap.Config.ARGB_8888);edit.draw(new Canvas(text));int first=999,last=-1;for(int y=0;y<text.getHeight();y++)for(int x=4;x<text.getWidth()-4;x++){int color=text.getPixel(x,y);if(Color.alpha(color)>0&&Color.red(color)<180&&Color.green(color)<180){first=Math.min(first,y);last=Math.max(last,y);}}assertTrue(last>=first);assertEquals(edit.getHeight()/2f,(first+last)/2f,5);text.recycle();}selectPhoto(a,root,0);assertEquals("R5",((String[])field(a,"customCamera"))[1]);controller.saveInstanceState(rotation);
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create(rotation).start().resume().visible()){MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);await(a,()->field(a,"previewBitmap")!=null);assertEquals("R5",((String[])field(a,"customCamera"))[1]);selectPhoto(a,root,1);assertEquals("Z9",((String[])field(a,"customCamera"))[1]);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);assertFalse((Boolean)field(a,"cameraCustom"));assertEquals("",((String[])field(a,"customCamera"))[1]);assertEquals("Nature's poetry",field(a,"colorTitle"));}
    }
    @Test public void frostStrengthChangesDetailKeepsOpaqueColorsAndPhotoSharp() throws Exception {
        Bitmap source=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);for(int y=0;y<256;y++)for(int x=0;x<256;x++)source.setPixel(x,y,(x/4)%2==0?Color.RED:Color.BLUE);Bitmap sharp=FrostedBackground.create(source,1080,1080,0),blur=FrostedBackground.create(source,1080,1080,100);double high=0,low=0;for(int n=1;n<100;n++){int x=n*9;high+=Math.abs(Color.red(sharp.getPixel(x,500))-Color.red(sharp.getPixel(x+4,500)));int bx=n*4;low+=Math.abs(Color.red(blur.getPixel(bx,250))-Color.red(blur.getPixel(bx+2,250)));}assertTrue(low<high*.3);assertEquals(255,Color.alpha(blur.getPixel(200,200)));assertEquals(0,Color.green(blur.getPixel(200,200)));FrameGeometry geometry=SimpleFrameGeometry.geometry(256,256,20,20,-1,1080);Bitmap a=FrameRenderer.render(source,geometry,2,Color.BLACK,PhotoShadow.Spec.NONE,0,0),b=FrameRenderer.render(source,geometry,2,Color.BLACK,PhotoShadow.Spec.NONE,0,100);for(int y=geometry.top+10;y<geometry.top+geometry.height-10;y+=9)for(int x=geometry.left+10;x<geometry.left+geometry.width-10;x+=9)assertEquals(a.getPixel(x,y),b.getPixel(x,y));assertEquals(0,Color.green(b.getPixel(5,5)));a.recycle();b.recycle();sharp.recycle();blur.recycle();source.recycle();
    }

    @Test @Config(qualifiers="w390dp-h860dp-mdpi") public void blankCustomFieldsFilmPickerPerPhotoSyncAndExport() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            MainActivity a=controller.get();ViewGroup root=a.findViewById(android.R.id.content);root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);addFreshPhoto(a,"film-one",600,400);addFreshPhoto(a,"film-two",400,600);root.findViewWithTag("camera:mode:1").performClick();for(int i=0;i<6;i++){EditText field=root.findViewWithTag("camera:custom:"+i);assertEquals("",field.getText().toString());assertTrue(field.getHint()==null||field.getHint().length()==0);}layout(root,390,860);((ScrollView)root.findViewWithTag("colorScroll")).scrollTo(0,10000);saveScreenshot(root,"build/FilmFrame-v1113-empty-inputs.png");String[] camera={"FUJIFILM","X-T5","35mm","f/2.8","1/250s","ISO200"};for(int i=0;i<6;i++)((EditText)root.findViewWithTag("camera:custom:"+i)).setText(camera[i]);root.findViewWithTag("color:film").performClick();android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();ViewGroup popup=dialogContent(dialog,350);assertFalse(dialog instanceof android.app.AlertDialog);java.lang.reflect.Field radii=MainActivity.class.getDeclaredField("CARD_RADIUS");radii.setAccessible(true);assertEquals(34,radii.getInt(null));java.lang.reflect.Field pill=MainActivity.class.getDeclaredField("PILL_RADIUS");pill.setAccessible(true);assertEquals(999,pill.getInt(null));EditText name=popup.findViewWithTag("film:input");assertEquals("",name.getText().toString());assertTrue(name.getHint()==null||name.getHint().length()==0);String[] expectedFilms={"Kodak Gold 200","Kodak ColorPlus 200","Kodak UltraMax 400","Kodak Ektar 100","Fujifilm 200","Fujifilm 400"};for(int i=0;i<6;i++){Button choice=popup.findViewWithTag("film:choice:"+i);assertEquals(expectedFilms[i],choice.getText().toString());if(i%2==1)assertEquals(((View)popup.findViewWithTag("film:choice:"+(i-1)).getParent()).getTop(),((View)choice.getParent()).getTop());}assertNull(popup.findViewWithTag("film:choice:6"));savePopup(a,dialog,"build/FilmFrame-v1113-film-picker.png");assertEquals("确定",((Button)popup.findViewWithTag("film:save")).getText().toString());popup.findViewWithTag("film:choice:0").performClick();assertEquals("Kodak Gold 200",name.getText().toString());popup.findViewWithTag("film:save").performClick();assertEquals("Kodak Gold 200",field(a,"filmName"));long filmSize=awaitSize(a);selectPhoto(a,root,1);assertEquals("",field(a,"filmName"));selectPhoto(a,root,0);assertEquals("Kodak Gold 200",field(a,"filmName"));syncPhotos(root);selectPhoto(a,root,1);assertEquals("",field(a,"filmName"));root.findViewWithTag("camera:mode:1").performClick();root.findViewWithTag("color:film").performClick();dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();popup=dialogContent(dialog,350);((EditText)popup.findViewWithTag("film:input")).setText("My Film 500");popup.findViewWithTag("film:save").performClick();assertEquals("My Film 500",field(a,"filmName"));selectPhoto(a,root,0);assertEquals("Kodak Gold 200",field(a,"filmName"));assertEquals(filmSize,awaitSize(a));java.util.List<File> files=exportBatch(a);assertEquals(2,files.size());assertEquals(filmSize,files.get(0).length());java.nio.file.Files.copy(files.get(0).toPath(),new File("build/FilmFrame-v1113-film-result.jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);layout(root,390,860);((ScrollView)root.findViewWithTag("colorScroll")).scrollTo(0,10000);saveScreenshot(root,"build/FilmFrame-v1113-film-editor.png");root.findViewWithTag("color:film").performClick();dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();popup=dialogContent(dialog,350);assertNull(popup.findViewWithTag("film:clear"));((EditText)popup.findViewWithTag("film:input")).setText("");popup.findViewWithTag("film:cancel").performClick();assertEquals("Kodak Gold 200",field(a,"filmName"));root.findViewWithTag("color:film").performClick();dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();popup=dialogContent(dialog,350);assertNull(popup.findViewWithTag("film:clear"));((EditText)popup.findViewWithTag("film:input")).setText("");popup.findViewWithTag("film:save").performClick();assertEquals("",field(a,"filmName"));assertNotEquals(filmSize,awaitSize(a));root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:2").performClick();switchPage(root,0);assertEquals("",field(a,"filmName"));
        }
    }
    @Test public void filmRendersOnNextLineInsideFooterWithoutChangingOtherPixels() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            AppTypography fonts=(AppTypography)field(controller.get(),"typography");Bitmap source=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);CameraMetadata metadata=new CameraMetadata("Canon","R5","50mm","f/1.8","1/250s","ISO400","");for(int longest:new int[]{1080,2160,4096}){ColorWatermarkRenderer.Frame g=ColorWatermarkRenderer.geometry(600,400,longest);Bitmap plain=ColorWatermarkRenderer.render(source,longest,new ColorWatermarkRenderer.Spec("Title",true,true),metadata,fonts),film=ColorWatermarkRenderer.render(source,longest,new ColorWatermarkRenderer.Spec("Title",true,true,"UltraMax 400"),metadata,fonts);int changed=0;for(int y=0;y<film.getHeight();y++)for(int x=0;x<film.getWidth();x++)if(plain.getPixel(x,y)!=film.getPixel(x,y)){assertTrue(y>=g.photo.bottom+g.unit*.10f);assertTrue(y<g.height);changed++;}assertTrue(changed>30);plain.recycle();film.recycle();}source.recycle();
        }
    }

    @Test public void missingRowsCompactAndFilmMatchesCameraTypographyAndPhotoEdges() throws Exception {
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=launchActivity()){
            AppTypography fonts=(AppTypography)field(controller.get(),"typography");Bitmap source=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);source.eraseColor(Color.BLUE);for(String value:new String[]{"FUJIFILM X-T5","富士400"}){Bitmap camera=ColorWatermarkRenderer.render(source,1080,new ColorWatermarkRenderer.Spec("",true,false),new CameraMetadata("",value,"","","","",""),fonts),film=ColorWatermarkRenderer.render(source,1080,new ColorWatermarkRenderer.Spec("",true,false,value),CameraMetadata.EMPTY,fonts);assertTrue("Film alone must occupy the camera row with identical type",camera.sameAs(film));ColorWatermarkRenderer.Frame g=ColorWatermarkRenderer.geometry(600,400,1080);int min=99999,max=-1,top=99999;for(int y=(int)g.photo.bottom+1;y<camera.getHeight();y++)for(int x=(int)(g.photo.left+g.photo.width()*.45);x<camera.getWidth();x++){int color=camera.getPixel(x,y);if(Color.red(color)<200&&Color.green(color)<200){min=Math.min(min,x);max=Math.max(max,x);top=Math.min(top,y);}}assertEquals(g.photo.right,max,2);assertEquals(g.photo.bottom+g.unit*.058f,top,2);camera.recycle();film.recycle();}
            ColorWatermarkRenderer.Frame g=ColorWatermarkRenderer.geometry(600,400,1080);Bitmap date=ColorWatermarkRenderer.render(source,1080,new ColorWatermarkRenderer.Spec("",false,true),new CameraMetadata("","","","","","","2026.10.29"),fonts);int minX=99999,minY=99999;for(int y=0;y<(int)g.photo.top;y++)for(int x=0;x<date.getWidth();x++){int color=date.getPixel(x,y);if(Color.red(color)<200&&Color.green(color)<200){minX=Math.min(minX,x);minY=Math.min(minY,y);}}assertEquals(g.photo.left,minX,2);assertEquals(g.unit*.075f,minY,2);date.recycle();source.recycle();
        }
    }

    private void chooseCamera(MainActivity activity,ViewGroup root,int selected) throws Exception {
        root.findViewWithTag("body:model").performClick();
        PopupWindow menu=(PopupWindow)field(activity,"modelMenu");
        assertNotNull(menu);
        assertTrue(menu.isShowing());
        int current=((int[])field(activity,"bodyValues"))[0];
        int active=current<0?0:current==7||current==9?current-1:current;
        assertNotNull(menu.getContentView().findViewWithTag("body:model:"+active));
        assertNull(menu.getContentView().findViewWithTag("body:color:9"));
        if(current<=0&&selected==2){
            layout(menu.getContentView(),296,404);
            saveScreenshot(menu.getContentView(),"build/v1112-menu.png");
            menu.getContentView().findViewWithTag("body:model:8").performClick();
            assertNotNull(menu.getContentView().findViewWithTag("body:color:9"));
        }
        int brand=selected==20?4:selected<2?0:selected<5?1:selected==5?2:selected<13?0:selected<15?1:3;
        menu.getContentView().findViewWithTag("body:brand:"+brand).performClick();
        assertNotNull(menu.getContentView().findViewWithTag("body:model:"+selected));
        menu.getContentView().findViewWithTag("body:model:"+selected).performClick();
        assertFalse(menu.isShowing());
    }

    @Test @Config(qualifiers="w360dp-h800dp-mdpi") public void cameraFrameWorkflow() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        try(org.robolectric.android.controller.ActivityController<MainActivity> ctrl=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=ctrl.get();ViewGroup root=a.findViewById(android.R.id.content);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);
            layout(root,360,800);saveScreenshot(root,"build/v1112-body-home.png");
            root.findViewWithTag("home:3").performClick();
            assertEquals(3,field(a,"editorMode"));assertFalse((Boolean)field(a,"panelExpanded"));
            File sample=new File("../camera1110/mountain.png");
            Uri one=sample.exists()?registerImage(a,"peak",java.nio.file.Files.readAllBytes(sample.toPath())):exifFixture(a,"peak",600,400,"Sony","ILCE-7RM4A");
            Uri two=exifFixture(a,"portrait",400,600,"SONY","DSC-RX100M6");
            receive(a,101,one);receive(a,101,two);
            await(a,()->field(a,"bodyPreview")!=null&&field(a,"previewBitmap")!=null);
            layout(root,360,800);
            root.findViewWithTag("preview").performClick();layout(root,360,800);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(300,java.util.concurrent.TimeUnit.MILLISECONDS);
            android.widget.PopupWindow initial=(android.widget.PopupWindow)field(a,"modelMenu");
            assertTrue(initial.isShowing());assertTrue(initial.getWidth()>0);initial.dismiss();
            layout(root,360,800);
            assertEquals("选择相机",((Button)root.findViewWithTag("body:model")).getText().toString());
            assertFalse(root.findViewWithTag("body:size").isEnabled());
            saveScreenshot(root,"build/camera-empty.png");
            root.findViewWithTag("preview").performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            ((android.widget.PopupWindow)field(a,"modelMenu")).dismiss();
            chooseCamera(a,root,2);assertTrue(root.findViewWithTag("body:size").isEnabled());chooseCamera(a,root,20);await(a,()->field(a,"bodyPreview")!=null);layout(root,360,800);saveScreenshot(root,"build/canon.png");chooseCamera(a,root,2);
            root.findViewWithTag("body:y:plus").performClick();
            assertEquals(51,((int[])field(a,"bodyValues"))[2]);
            root.findViewWithTag("body:y:minus").performClick();
            awaitSize(a);layout(root,360,800);saveScreenshot(root,"build/v1112-body-model.png");
            switchPage(root,1);layout(root,360,800);
            for(int i=0;i<5;i++){
                View tile=root.findViewWithTag("body:desk:"+i);tile.performClick();assertTrue(tile.isSelected());
                layout(root,360,800);saveScreenshot(root,"build/v1112-body-desk"+i+".png");
            }
            assertEquals(View.VISIBLE,root.findViewWithTag("nav:2").getVisibility());
            assertNotNull(root.findViewWithTag("bodyPage:2"));
            chooseCamera(a,root,15);
            root.findViewWithTag("body:desk:1").performClick();
            switchPage(root,2);            root.findViewWithTag("body:info").performClick();
            assertEquals(80,((int[])field(a,"bodyValues"))[7]);
            for(int k=0;k<3;k++)((android.widget.EditText)root.findViewWithTag("body:param:"+k)).setText(new String[]{"4","1/90","100"}[k]);
            root.findViewWithTag("body:inset:minus").performClick();
            assertTrue(((SeekBar)root.findViewWithTag("body:inset")).getProgress()<((SeekBar)root.findViewWithTag("body:inset")).getMax());
            root.findViewWithTag("body:font:plus").performClick();
            assertEquals(81,((int[])field(a,"bodyValues"))[7]);
            layout(root,360,800);((android.widget.ScrollView)root.findViewWithTag("bodyScroll:2")).fullScroll(View.FOCUS_DOWN);
            layout(root,360,800);Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(500,java.util.concurrent.TimeUnit.MILLISECONDS);
            android.widget.ScrollView sc=root.findViewWithTag("bodyScroll:2");
            sc.computeScroll();sc.scrollTo(0,0);assertTrue(sc.isShown());
            View classic=root.findViewWithTag("body:style:0"),card=root.findViewWithTag("body:style:1");
            assertTrue(classic.isSelected());assertFalse(card.isSelected());
            assertEquals(32,classic.getHeight());assertEquals(classic.getWidth(),card.getWidth(),1);
            assertNotNull(((View)classic.getParent()).getBackground());
            assertEquals(3,((View)classic.getParent()).getPaddingTop());
            saveScreenshot(root,"build/v1112-params.png");
            switchPage(root,1);            saveScreenshot(sc.getChildAt(0),"build/v1112-fields.png");
            chooseCamera(a,root,2);assertTrue(root.findViewWithTag("body:size").isEnabled());chooseCamera(a,root,20);await(a,()->field(a,"bodyPreview")!=null);layout(root,360,800);saveScreenshot(root,"build/canon.png");chooseCamera(a,root,2);root.findViewWithTag("body:desk:3").performClick();
            switchPage(root,2);root.findViewWithTag("body:style:1").performClick();assertTrue(card.isSelected());assertFalse(classic.isSelected());
            for(int k=3;k<6;k++)((EditText)root.findViewWithTag("body:param:"+k)).setText(new String[]{"20","20-70 F4 G","福建 · 厦门"}[k-3]);
            assertEquals(1,((int[])field(a,"bodyValues"))[9]);
            layout(root,360,800);sc.scrollTo(0,0);saveScreenshot(root,"build/card-style.png");
            switchPage(root,1);
            long bytes=awaitSize(a);
            android.util.LruCache cache=(android.util.LruCache)field(a,"previewCache");
            await(a,()->cache.get(two.toString())!=null);
            Object next=cache.get(two.toString());
            java.lang.reflect.Field backdrop=next.getClass().getDeclaredField("backdrop");
            backdrop.setAccessible(true);
            assertNotNull(backdrop.get(next));
            swipePhoto(root.findViewWithTag("preview"),-120,0);await(a,()->field(a,"previewBitmap")!=null);
            assertEquals(0,((int[])field(a,"bodyValues"))[9]);assertSame(backdrop.get(next),field(a,"cameraBackdrop"));
            assertEquals(1,field(a,"index"));assertEquals("Sony RX100 VI",((Button)root.findViewWithTag("body:model")).getText().toString());
            assertTrue(root.findViewWithTag("body:desk:0").isSelected());
            ((EditText)root.findViewWithTag("body:param:2")).setText("800");
            String[] originalParams=((String[])field(a,"customCamera")).clone();
            root.findViewWithTag("thumbnail:0").performClick();await(a,()->field(a,"previewBitmap")!=null);
            assertEquals("Nikon Z6III",((Button)root.findViewWithTag("body:model")).getText().toString());assertTrue(root.findViewWithTag("body:desk:3").isSelected());
            root.findViewWithTag("sync:all").performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1500,java.util.concurrent.TimeUnit.MILLISECONDS);
            root.findViewWithTag("thumbnail:1").performClick();await(a,()->field(a,"previewBitmap")!=null);
            assertEquals("Sony RX100 VI",((Button)root.findViewWithTag("body:model")).getText().toString());
            assertArrayEquals(originalParams,(String[])field(a,"customCamera"));
            assertTrue(root.findViewWithTag("body:desk:3").isSelected());
            assertEquals(1,((int[])field(a,"bodyValues"))[9]);switchPage(root,0);chooseCamera(a,root,5);
            layout(root,360,800);saveScreenshot(root,"build/v1112-body-portrait.png");
            root.findViewWithTag("thumbnail:0").performClick();await(a,()->field(a,"previewBitmap")!=null);
            assertEquals("Nikon Z6III",((Button)root.findViewWithTag("body:model")).getText().toString());
            File folder=new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),"FilmFrame");
            java.util.Set<String> before=new java.util.HashSet<>();if(folder.list()!=null)java.util.Collections.addAll(before,folder.list());
            assertEquals(bytes,awaitSize(a));layout(root,360,800);
            findButton(root,"导出").performClick();
            android.app.Dialog popup=org.robolectric.shadows.ShadowDialog.getLatestDialog();
            savePopup(a,popup,"build/v1112-body-export.png");
            dialogContent(popup,320).findViewWithTag("export:confirm").performClick();
            await(a,()->!((Boolean)field(a,"busy")));
            int count=0;
            for(File jpg:folder.listFiles())if(!before.contains(jpg.getName())){
                boolean first=jpg.getName().endsWith("0001.jpg");count++;
                Bitmap result=BitmapFactory.decodeFile(jpg.getAbsolutePath());
                assertEquals(first?2160:1620,result.getHeight());assertEquals(first?1620:2160,result.getWidth());
                if(first)assertEquals(bytes,jpg.length());
                java.nio.file.Files.copy(jpg.toPath(),new File("build/v1112-body-batch"+count+".jpg").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                result.recycle();
            }
            assertEquals(2,count);
            savePopup(a,org.robolectric.shadows.ShadowDialog.getLatestDialog(),"build/v1112-body-done.png");
        }
    }
    @Test @Config(qualifiers="w320dp-h540dp-mdpi") public void cameraFrameStateAndSmallScreen() throws Exception {
        android.os.Bundle state=new android.os.Bundle();
        try(org.robolectric.android.controller.ActivityController<MainActivity> ctrl=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=ctrl.get();ViewGroup root=a.findViewById(android.R.id.content);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1100,java.util.concurrent.TimeUnit.MILLISECONDS);
            layout(root,320,540);root.findViewWithTag("home:3").performClick();switchPage(root,0);layout(root,320,540);
            chooseCamera(a,root,5);
            receive(a,101,exifFixture(a,"small",600,400,"SONY","DSC-RX100M6"));
            await(a,()->field(a,"previewBitmap")!=null&&field(a,"bodyPreview")!=null);
            assertEquals("LUMIX S5M2",((Button)root.findViewWithTag("body:model")).getText().toString());
            for(int i=0;i<3;i++){
                switchPage(root,i);layout(root,320,540);assertTrue(root.findViewWithTag("bodyPage:"+i).isShown());
                assertTrue(root.findViewWithTag("preview").getHeight()>60);
                if(i==1)root.findViewWithTag("body:desk:1").performClick();
            }
            ctrl.saveInstanceState(state);
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> ctrl=Robolectric.buildActivity(MainActivity.class).create(state).start().resume().visible()){
            MainActivity a=ctrl.get();ViewGroup root=a.findViewById(android.R.id.content);
            await(a,()->field(a,"bodyPreview")!=null);
            assertEquals(3,field(a,"editorMode"));assertArrayEquals(new int[]{5,65,50,1,70,50,0,80,500,0},(int[])field(a,"bodyValues"));
            root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:3").performClick();
            await(a,()->((int[])field(a,"bodyValues"))[0]==1);
            assertArrayEquals(new int[]{1,65,50,0,70,50,0,80,500,0},(int[])field(a,"bodyValues"));
            root.findViewWithTag("editor:back").performClick();root.findViewWithTag("home:0").performClick();
            assertNotNull(findText(root.findViewWithTag("nav:0"),"画框"));
        }
    }
    @Test public void cameraTwentyBodiesFourMaterialsAndResolutions() throws Exception {
        Context app=RuntimeEnvironment.getApplication();
        CameraFrame.Materials mat=new CameraFrame.Materials(app.getAssets(),false);
        Bitmap source=BitmapFactory.decodeFile("../camera1110/mountain.png");
        if(source==null){source=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);source.eraseColor(Color.RED);}
        for(int m=0;m<21;m++){
            for(int d=0;d<5;d++){
                int[] values={m,72,50,d,70,50,1,80};
                Bitmap result=CameraFrame.render(mat,source,1080,values,"f/4 · 1/90 s · ISO 100");
                assertEquals(810,result.getWidth());assertEquals(1080,result.getHeight());
                assertTrue(Color.alpha(result.getPixel(400,260))==255);
                try(FileOutputStream out=new FileOutputStream("build/v1112-body-"+m+"-"+d+".jpg")){
                    assertTrue(result.compress(Bitmap.CompressFormat.JPEG,95,out));
                }
                result.recycle();
            }
            Bitmap red=Bitmap.createBitmap(300,200,Bitmap.Config.ARGB_8888);red.eraseColor(Color.RED);
            for(int edge:new int[]{1080,2160,4096}){
                int[] values={m,72,50,1,0,0};
                Bitmap result=CameraFrame.render(mat,red,edge,values);
                assertEquals(3*edge/4,result.getWidth());assertEquals(edge,result.getHeight());
                assertEquals(Color.WHITE,result.getPixel(4,4));
                assertEquals(Color.RED,result.getPixel(4,edge-4));
                int cameraPixels=0,lcdPixels=0;
                for(int x=0;x<result.getWidth();x+=edge/150){
                    for(int y=0;y<edge/2;y+=edge/150){
                        int pixel=result.getPixel(x,y);
                        if(Color.red(pixel)<155&&Color.green(pixel)<155)cameraPixels++;
                        if(Color.red(pixel)>244&&Color.blue(pixel)<55)lcdPixels++;
                    }
                }
                assertTrue("Missing camera body for model "+m,cameraPixels>500);
                assertTrue("Missing screen image for model "+m,lcdPixels>250);
                result.recycle();
            }
            red.recycle();
        }
        source.recycle();
    }
    @Test public void cameraPortraitGeometryAndFullBleedDisplay() throws Exception {
        Context app=RuntimeEnvironment.getApplication();
        CameraFrame.Materials materials=new CameraFrame.Materials(app.getAssets(),false);
        Bitmap portrait=Bitmap.createBitmap(400,600,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(portrait);
        canvas.drawColor(Color.GREEN);
        Paint paint=new Paint();
        paint.setColor(Color.BLUE);canvas.drawRect(0,0,400,80,paint);
        paint.setColor(Color.RED);canvas.drawRect(0,520,400,600,paint);
        for(int model=0;model<21;model++){
            Bitmap result=CameraFrame.render(materials,portrait,1080,new int[]{model,72,50,1,0,0});
            assertEquals(1080,result.getWidth());
            assertEquals(810,result.getHeight());
            assertEquals(Color.BLUE,result.getPixel(900,25));
            assertEquals(Color.RED,result.getPixel(900,785));
            // The rotated LCD lies below the grip. Check its lower section and the
            // upper grip so a clockwise rotation or a letterboxed image fails.
            int lcd=result.getPixel(model==0?315:300,540);
            assertTrue("LCD not filled",Color.green(lcd)>220||Color.red(lcd)>220);
            int grip=result.getPixel(275,200);
            assertTrue("Grip should be at the top", Color.red(grip)<155&&Color.green(grip)<155);
            result.recycle();
        }
        portrait.recycle();
    }
}



