package cn.whiteframe.album;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int INK=0xFF1D2821,GREEN=0xFF246950,MUTED=0xFF707871,BG=0xFFF5F5F0;
    private static final int GROUP=0xFFF0F1EB,HAIRLINE=0xFFE7E9E1;
    private static final int CARD_RADIUS=34,PILL_RADIUS=999,INSET_RADIUS=18,TILE_RADIUS=12;
    private final Map<SeekBar,Button[]> allSteppers=new HashMap<>();
    private int watermarkX=1000,watermarkY=1000;
    private SeekBar watermarkXSeek,watermarkYSeek;
    private TextView watermarkXLabel,watermarkYLabel;
    private boolean equalBorders,ratioLocked=true,cameraCustom;
    private int frostBlur=70;
    private MinimalSwitch equalSwitch;
    private SeekBar frostSeek;private TextView frostLabel;private LinearLayout frostControls;
    private LinearLayout colorDetails,cameraCustomFields;private final EditText[] cameraInputs=new EditText[6];
    private final String[] customCamera={"","","","","",""};private final ArrayList<Button> cameraModes=new ArrayList<>();
    private final Map<String,Bundle> photoEdits=new HashMap<>();private String editingKey="",activeStampPath="";private View syncButton;private Dialog syncNotice;
    private Bundle defaultsFor(int mode){Bundle b=new Bundle();b.putInt("marginTenths",mode==1?30:mode==0?20:26);b.putInt("verticalMarginTenths",mode==1?30:mode==0?20:26);b.putInt("cornerTenths",0);b.putInt("borderTenths",mode==1?3:6);b.putInt("shadowSizeTenths",40);b.putInt("shadowAngle",45);b.putInt("canvasRatio",0);b.putInt("backgroundMode",0);b.putInt("borderColorMode",0);b.putInt("filmStock",0);b.putInt("watermarkMode",0);b.putInt("watermarkPosition",8);b.putInt("watermarkSize",28);b.putInt("watermarkOpacity",80);b.putInt("watermarkMarginTenths",500);b.putInt("watermarkX",1000);b.putInt("watermarkY",1000);b.putInt("frostBlur",50);b.putBoolean("equalBorders",mode==0);b.putBoolean("ratioLocked",false);b.putBoolean("cameraCustom",false);b.putBoolean("borderEnabled",mode==1);b.putBoolean("shadowEnabled",false);b.putBoolean("colorCamera",true);b.putBoolean("colorDate",true);b.putString("colorTitle","Nature's poetry");b.putString("activeStampPath","");b.putStringArray("camera",new String[]{"","","","","",""});return b;}
    private Bundle captureEditState(){Bundle b=new Bundle();if(editorMode==CAMERA_MODE)b.putIntArray("bodySettings",bodyValues.clone());b.putInt("marginTenths",marginTenths);b.putInt("verticalMarginTenths",verticalMarginTenths);b.putInt("cornerTenths",cornerTenths);b.putInt("borderTenths",borderTenths);b.putInt("shadowSizeTenths",shadowSizeTenths);b.putInt("shadowAngle",shadowAngle);b.putInt("canvasRatio",canvasRatio);b.putInt("backgroundMode",backgroundMode);b.putInt("borderColorMode",borderColorMode);b.putInt("filmStock",filmStock);b.putInt("watermarkMode",watermarkMode);b.putInt("watermarkPosition",watermarkPosition);b.putInt("watermarkSize",watermarkSize);b.putInt("watermarkOpacity",watermarkOpacity);b.putInt("watermarkMarginTenths",watermarkMarginTenths);b.putInt("watermarkX",watermarkX);b.putInt("watermarkY",watermarkY);b.putInt("frostBlur",frostBlur);b.putBoolean("equalBorders",equalBorders);b.putBoolean("ratioLocked",ratioLocked);b.putBoolean("cameraCustom",cameraCustom);b.putBoolean("borderEnabled",borderEnabled);b.putBoolean("shadowEnabled",shadowEnabled);b.putBoolean("colorCamera",colorCamera);b.putBoolean("colorDate",colorDate);b.putString("colorTitle",colorTitle);b.putString("activeStampPath",activeStampPath);b.putString("filmName",filmName);b.putStringArray("camera",customCamera.clone());return b;}
    private void applyEditState(Bundle b){bodyValues=CameraFrame.read(b);marginTenths=b.getInt("marginTenths");verticalMarginTenths=b.getInt("verticalMarginTenths");cornerTenths=b.getInt("cornerTenths");borderTenths=b.getInt("borderTenths");shadowSizeTenths=b.getInt("shadowSizeTenths");shadowAngle=b.getInt("shadowAngle");canvasRatio=b.getInt("canvasRatio");backgroundMode=b.getInt("backgroundMode");borderColorMode=b.getInt("borderColorMode");filmStock=b.getInt("filmStock");watermarkMode=b.getInt("watermarkMode")==2?2:0;watermarkPosition=b.getInt("watermarkPosition");watermarkSize=b.getInt("watermarkSize");watermarkOpacity=b.getInt("watermarkOpacity");watermarkMarginTenths=b.getInt("watermarkMarginTenths");watermarkX=b.getInt("watermarkX");watermarkY=b.getInt("watermarkY");frostBlur=b.getInt("frostBlur");equalBorders=b.getBoolean("equalBorders");ratioLocked=b.getBoolean("ratioLocked");cameraCustom=b.getBoolean("cameraCustom");borderEnabled=b.getBoolean("borderEnabled");shadowEnabled=b.getBoolean("shadowEnabled");colorCamera=b.getBoolean("colorCamera");colorDate=b.getBoolean("colorDate");filmName=b.getString("filmName","");colorTitle=b.getString("colorTitle","");String[] values=b.getStringArray("camera");for(int i=0;i<6;i++)customCamera[i]=values==null?"":values[i];if(editorMode!=CAMERA_MODE)loadStamp(b.getString("activeStampPath",""));}
    private String editKey(String uri){return editorMode+"|"+uri;}
    private void storeCurrentState(){if(syncingInputs||busy||editingKey.isEmpty()||!photos.contains(editingKey))return;photoEdits.put(editKey(editingKey),captureEditState());}
    private final Map<String,Integer> cameraIds=new HashMap<>();
    private final Set<String> detecting=new HashSet<>();
    private Bundle stateFor(String uri){
        Bundle saved=photoEdits.get(editKey(uri));
        Bundle state=saved==null?defaultsFor(editorMode):new Bundle(saved);
        if(editorMode==CAMERA_MODE&&cameraIds.containsKey(uri)){
            int[] v=CameraFrame.read(state);
            if(v[0]<0){v[0]=cameraIds.get(uri);state.putIntArray("bodySettings",v);}
        }
        return state;
    }
    private void detected(String uri,CameraMetadata data){
        if(destroyed||!photos.contains(uri))return;
        int id=CameraFrame.detect(data);
        cameraIds.put(uri,id);
        if(id>=0&&editorMode==CAMERA_MODE&&uri.equals(editingKey)&&bodyValues[0]<0){
            bodyValues[0]=id;storeCurrentState();updateSettings();preview.invalidate();
        }
    }
    private void scanCameras(){
        for(String uri:photos)if(!cameraIds.containsKey(uri)&&detecting.add(uri)){
            previewWorker.execute(()->{
                CameraMetadata data=CameraMetadata.read(getContentResolver(),Uri.parse(uri));
                runOnUiThread(()->{detecting.remove(uri);detected(uri,data);});
            });
        }
    }
    private void switchPhotoState(){String uri=photos.isEmpty()?"":photos.get(index);if(uri.equals(editingKey))return;storeCurrentState();editingKey=uri;applyEditState(uri.isEmpty()?defaultsFor(editorMode):stateFor(uri));if(editorMode!=CAMERA_MODE){syncModeControls();updateSettings();}}
    private void syncAllPhotos(){if(busy||watermarkLoading||photos.isEmpty())return;storeCurrentState();Bundle state=captureEditState();
        for(String uri:photos){
            Bundle target;
            if(editorMode==CAMERA_MODE){
                target=stateFor(uri);
                CameraFrame.copyAppearance(bodyValues,target);
            }else if(editorMode==2){
                target=stateFor(uri);
                target.putString("colorTitle",colorTitle);
                target.putBoolean("colorCamera",colorCamera);
                target.putBoolean("colorDate",colorDate);
            }else target=new Bundle(state);
            photoEdits.put(editKey(uri),target);
        }
        syncButton.announceForAccessibility("已同步到全部 "+photos.size()+" 张照片");LinearLayout card=vertical();card.addView(label((editorMode==CAMERA_MODE||editorMode==2?"已同步样式 · ":"已同步 ")+photos.size()+" 张照片",19,INK,true));if(syncNotice!=null)syncNotice.dismiss();Dialog done=styledDialog(card);syncNotice=done;done.setOnDismissListener(d->{if(syncNotice==done)syncNotice=null;});mainHandler.postDelayed(()->{if(done.isShowing())done.dismiss();},1100);}
    private java.io.File newStampFile(){java.io.File directory=new java.io.File(getFilesDir(),"editing-watermarks");directory.mkdirs();return new java.io.File(directory,UUID.randomUUID().toString()+".png");}
    private void loadStamp(String path){if(path.equals(activeStampPath)&&((path.isEmpty()&&watermarkImage==null)||(!path.isEmpty()&&watermarkImage!=null)))return;Bitmap loaded=path.isEmpty()?null:BitmapFactory.decodeFile(path);if(watermarkImage!=null)watermarkImage.recycle();watermarkImage=loaded;activeStampPath=path;watermarkRevision++;}
    private String filmName="";private Button filmChoice;
    private AppTypography typography;
    private FrameLayout stage;
    private IntroView intro;
    private HomeScreen home;
    private PresetStore presets;
    private boolean presetSaving,syncingInputs;
    private final LinearLayout[] presetStrips=new LinearLayout[2];
    private final ArrayList<Button> presetSaveButtons=new ArrayList<>();
    private EditorLayout editor;
    private LinearLayout filmOptions,colorOptions,watermarkDetails;
    private int watermarkMode,watermarkPosition=8,watermarkSize=28,watermarkOpacity=80,watermarkMarginTenths=30,watermarkRevision;
    private String colorTitle="Nature's poetry";
    private boolean colorCamera=true,colorDate=true,watermarkLoading;
    private Bitmap watermarkImage;
    private CameraMetadata previewMetadata=CameraMetadata.EMPTY;
    private int[] previewPalette;
    private EditText colorTitleInput;
    private Button watermarkImport;
    private TextView watermarkSizeLabel,watermarkOpacityLabel,watermarkMarginLabel,cameraInfo;
    private SeekBar watermarkSizeSeek,watermarkOpacitySeek,watermarkMarginSeek;
    private MinimalSwitch colorCameraSwitch,colorDateSwitch;
    private final ArrayList<Button> watermarkModeButtons=new ArrayList<>(),watermarkPositionButtons=new ArrayList<>();
    private TextView editorTitle;
    private int editorMode,filmStock;
    private boolean homeVisible=true,panelExpanded;
    private final ArrayList<Button> filmButtons=new ArrayList<>();
    private SlidingPages pageHost;
    private Button ratioPicker; private PopupWindow ratioMenu;
    private final Handler mainHandler=new Handler(Looper.getMainLooper());
    private final Runnable finishIntro=this::finishIntro;
    private final Runnable estimateTask=this::estimateCurrentSize;
    private volatile int sizeToken;
    private String measuredSizeKey="",pendingSizeKey="";
    private long estimatedBytes=-1;
    private final ArrayList<String> photos=new ArrayList<>(),stripPhotos=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor(),thumbnailWorker=Executors.newSingleThreadExecutor();
    private final HashSet<String> pendingThumbnails=new HashSet<>(),failedThumbnails=new HashSet<>();
    private final LruCache<String,Bitmap> thumbnails=new LruCache<String,Bitmap>(8*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap bitmap) { return bitmap.getAllocationByteCount(); }
    };
    private Bitmap cameraBackdrop;
    private static final class PreviewEntry {
        final Bitmap bitmap,backdrop;
        final CameraMetadata metadata;
        final int[] palette;
        PreviewEntry(Bitmap bitmap,Bitmap backdrop,CameraMetadata metadata,int[] palette){
            this.bitmap=bitmap;this.backdrop=backdrop;this.metadata=metadata;this.palette=palette;
        }
    }
    private final ThreadPoolExecutor previewWorker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new LinkedBlockingDeque<Runnable>());private final Map<String,Runnable> previewJobs=new HashMap<>();private volatile Set<String> wantedPreviews=Collections.emptySet();
    private final HashSet<String> pendingPreviews=new HashSet<>();private String previewKey="";
    private int previewCacheHits;
    private final LruCache<String,PreviewEntry> previewCache=new LruCache<String,PreviewEntry>((int)Math.max(24L<<20,Math.min(54L<<20,Runtime.getRuntime().maxMemory()/6))){@Override protected int sizeOf(String key,PreviewEntry entry){return entry.bitmap.getAllocationByteCount()+(entry.backdrop==null?0:entry.backdrop.getAllocationByteCount());}@Override protected void entryRemoved(boolean evicted,String key,PreviewEntry old,PreviewEntry replacement){if(old!=replacement&&old.bitmap!=previewBitmap&&!old.bitmap.isRecycled())old.bitmap.recycle();}};
    private int index,previewToken,outputSize=2160,canvasRatio,quality=90,backgroundMode,borderColorMode,marginTenths=26,borderTenths=6,currentPage;
    private int shadowSizeTenths=40,shadowAngle=45,verticalMarginTenths=26,cornerTenths;
    private Dialog exportDialog;
    private LinearLayout exportCard;
    private LinearLayout exportSettings;
    private boolean busy,destroyed,borderEnabled=true,shadowEnabled;
    private volatile boolean cancel;
    private Bitmap previewBitmap;
    private Preview preview;
    private TextView count,position,marginLabel,borderLabel,qualityLabel,outputSummary;
    private TextView shadowSizeLabel,shadowAngleLabel,verticalMarginLabel,cornerLabel;
    private Button export;
    private Button marginMinus,marginPlus,borderMinus,borderPlus,verticalMarginMinus,verticalMarginPlus,cornerMinus,cornerPlus;
    private Button shadowSizeMinus,shadowSizePlus,shadowAngleMinus,shadowAnglePlus;
    private MinimalSwitch borderSwitch,shadowSwitch;
    private ActionTile addTile,clearTile;
    private SeekBar marginSeek,borderSeek,qualitySeek,verticalMarginSeek,cornerSeek;
    private SeekBar shadowSizeSeek,shadowAngleSeek;
    private ProgressBar progress;
    private LinearLayout strip,borderDetails,shadowDetails;
    private HorizontalScrollView horizontal;
    private static final int[] FILM_RATIOS={0,2,7};
    private final Button[] filmRatioButtons=new Button[FILM_RATIOS.length];
    private final ArrayList<Button> resolutionButtons=new ArrayList<>();
    private final ArrayList<MaterialTile> colorButtons=new ArrayList<>();
    private final ArrayList<NavItem> navButtons=new ArrayList<>();
    private final LinearLayout[] pages=new LinearLayout[3];

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        typography=new AppTypography(this);bodyExport=new CameraFrame.Materials(getAssets(),false,typography);presets=new PresetStore(this);
        if(state!=null){editorMode=Math.max(0,Math.min(CAMERA_MODE,state.getInt("editorMode",0)));homeVisible=state.getBoolean("home",false);}
        if(state!=null) { ArrayList<String> saved=state.getStringArrayList("photos"); if(saved!=null) photos.addAll(saved); index=Math.max(0,Math.min(state.getInt("index"),photos.size()-1)); currentPage=Math.max(0,Math.min(2,state.getInt("page"))); }
        if(state!=null){Bundle saved=state.getBundle("photoEdits");if(saved!=null)for(String key:saved.keySet()){Bundle item=saved.getBundle(key);if(item!=null)photoEdits.put(key,item);}}
        if(state!=null) {
            int restoredSize=state.getInt("batchOutputSize",2160);
            if(restoredSize==1080||restoredSize==2160||restoredSize==4096) outputSize=restoredSize;
            quality=Math.max(1,Math.min(100,state.getInt("batchQuality",90)));
        }
        applyEditState(photos.isEmpty()?defaultsFor(editorMode):stateFor(photos.get(index)));editingKey=photos.isEmpty()?"":photos.get(index);buildUi();updateSelection();updateSettings();showPage(currentPage);applyEditorMode();if(homeVisible)showHome();else{panelExpanded=false;applyEditorMode();}loadPreview();
        if(state==null){String version="1.11.2";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException ignored){}if(version==null||version.isEmpty())version="1.11.2";intro=new IntroView(this,typography,version);stage.addView(intro,new FrameLayout.LayoutParams(-1,-1));mainHandler.postDelayed(finishIntro,IntroView.DURATION_MS);}else requestInitialAlbumPermission();
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private void finishIntro() {if(destroyed)return;if(intro!=null){stage.removeView(intro);intro=null;}requestInitialAlbumPermission();}
    private GradientDrawable background(int color,int radius,int stroke) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); if(stroke!=0) d.setStroke(dp(1),stroke); return d; }
    private TextView label(String text,int size,int color,boolean bold) { TextView v=new AppTypography.Label(this,typography,bold); v.setText(text); v.setTextSize(size); v.setTextColor(color); v.setIncludeFontPadding(false); v.setLetterSpacing(size>=22?-.035f:-.012f); return v; }
    private Drawable surface(int color,int radius,int stroke) {return new RippleDrawable(ColorStateList.valueOf(0x14246950),background(color,radius,stroke),background(Color.WHITE,radius,0));}
    private Button button(String text,boolean primary) { Button b=new AppTypography.Control(this,typography); b.setAllCaps(false); b.setText(text); b.setTextSize(14); b.setIncludeFontPadding(false); b.setLetterSpacing(-.015f); b.setGravity(Gravity.CENTER); b.setTextColor(primary?Color.WHITE:GREEN); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(8),0,dp(8),0); b.setStateListAnimator(null);b.setElevation(0);b.setTranslationZ(0); b.setBackground(surface(primary?GREEN:GROUP,PILL_RADIUS,0)); return b; }
    private LinearLayout vertical() { LinearLayout v=new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v=new LinearLayout(this); v.setGravity(Gravity.CENTER_VERTICAL); return v; }
    private void space(LinearLayout parent,int height) { parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height))); }
    private LinearLayout panel(String title) { LinearLayout v=new RoundedPanel();v.setOrientation(LinearLayout.VERTICAL); v.setPadding(dp(18),dp(15),dp(18),dp(12)); v.setBackground(background(Color.WHITE,CARD_RADIUS,HAIRLINE)); if(title!=null){v.addView(label(title,17,INK,true));space(v,9);} return v; }
    private class RoundedPanel extends LinearLayout {
        final Path clip=new Path();RoundedPanel(){super(MainActivity.this);}
        @Override protected void dispatchDraw(Canvas canvas){clip.reset();clip.addRoundRect(new RectF(0,0,getWidth(),getHeight()),dp(CARD_RADIUS),dp(CARD_RADIUS),Path.Direction.CW);int save=canvas.save();canvas.clipPath(clip);super.dispatchDraw(canvas);canvas.restoreToCount(save);}
    }
    private void tint(SeekBar slider) {
        GradientDrawable track=background(0xFFE4E7DE,3,0),fill=background(GREEN,3,0);
        ClipDrawable clipped=new ClipDrawable(fill,Gravity.LEFT,ClipDrawable.HORIZONTAL);
        LayerDrawable layers=new LayerDrawable(new Drawable[]{track,clipped}); layers.setId(0,android.R.id.background); layers.setId(1,android.R.id.progress);
        for(int i=0;i<2;i++){layers.setLayerHeight(i,dp(4));layers.setLayerGravity(i,Gravity.CENTER_VERTICAL);}
        slider.setProgressDrawable(layers);slider.setThumb(new SliderThumb());slider.setThumbOffset(dp(14));slider.setSplitTrack(false);slider.setPadding(dp(14),0,dp(14),0);slider.setBackground(null);
    }
    private class SliderThumb extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); private int alpha=255; private boolean enabled=true;
        @Override public void draw(Canvas canvas) {
            Rect box=getBounds();float x=box.exactCenterX(),y=box.exactCenterY();paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setAlpha(enabled?alpha:alpha/2);canvas.drawCircle(x,y,dp(11.5f),paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(.5f));paint.setColor(0x28000000);canvas.drawCircle(x,y,dp(11.5f),paint);paint.setStyle(Paint.Style.FILL);
        }
        @Override public int getIntrinsicWidth(){return dp(28);}@Override public int getIntrinsicHeight(){return dp(28);}
        @Override public void setAlpha(int value){alpha=value;invalidateSelf();}@Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}@Override public boolean isStateful(){return true;}
        @Override protected boolean onStateChange(int[] states){enabled=false;for(int state:states)if(state==android.R.attr.state_enabled)enabled=true;invalidateSelf();return true;}
    }
    private LinearLayout.LayoutParams segmentItem(){return new LinearLayout.LayoutParams(0,dp(32),1);}
    private LinearLayout segmented() {LinearLayout group=row();group.setBackground(background(GROUP,PILL_RADIUS,0));group.setPadding(dp(3),dp(3),dp(3),dp(3));return group;}
    private SeekBar slider(LinearLayout parent,int max,int value,String tag){return frameSlider(parent,max,value,tag);}
    private SeekBar frameSlider(LinearLayout parent,int max,int value,String tag) {
        LinearLayout controls=row(); Button minus=button("−",false),plus=button("+",false); minus.setTag(tag+":minus"); plus.setTag(tag+":plus"); minus.setTextSize(22); plus.setTextSize(22); minus.setTextColor(GREEN); plus.setTextColor(GREEN);
        minus.setBackground(surface(GROUP,PILL_RADIUS,0));plus.setBackground(surface(GROUP,PILL_RADIUS,0));
        String name=tag.equals("margin")?"横向边框粗细":tag.equals("verticalMargin")?"竖向边框粗细":tag.equals("corner")?"照片圆角":tag.equals("border")?"边框":tag.equals("shadowSize")?"阴影大小":tag.equals("shadowAngle")?"阴影角度":tag.equals("quality")?"输出质量":tag.equals("watermark:size")?"水印大小":tag.equals("watermark:opacity")?"不透明度":tag.equals("frost:blur")?"毛玻璃模糊度":"边缘位置",step=tag.equals("shadowAngle")?" 1°":tag.equals("quality")||tag.equals("watermark:size")||tag.equals("watermark:opacity")||tag.equals("frost:blur")?" 1":" 0.1"; minus.setContentDescription("减少"+name+step); plus.setContentDescription("增加"+name+step); controls.addView(minus,new LinearLayout.LayoutParams(dp(32),dp(32)));
        SeekBar seek=new SeekBar(this); seek.setTag(tag); seek.setMax(max); seek.setProgress(value); tint(seek); controls.addView(seek,new LinearLayout.LayoutParams(0,dp(36),1)); controls.addView(plus,new LinearLayout.LayoutParams(dp(32),dp(32))); parent.addView(controls,new LinearLayout.LayoutParams(-1,dp(36)));
        minus.setOnClickListener(v->{if(!busy&&seek.getProgress()>0){seek.setProgress(seek.getProgress()-1);saveSettings();}}); plus.setOnClickListener(v->{if(!busy&&seek.getProgress()<seek.getMax()){seek.setProgress(seek.getProgress()+1);saveSettings();}});
        if(tag.equals("margin")){marginMinus=minus;marginPlus=plus;}else if(tag.equals("verticalMargin")){verticalMarginMinus=minus;verticalMarginPlus=plus;}else if(tag.equals("corner")){cornerMinus=minus;cornerPlus=plus;}else if(tag.equals("border")){borderMinus=minus;borderPlus=plus;}else if(tag.equals("shadowSize")){shadowSizeMinus=minus;shadowSizePlus=plus;}else if(tag.equals("shadowAngle")){shadowAngleMinus=minus;shadowAnglePlus=plus;}allSteppers.put(seek,new Button[]{minus,plus}); return seek;
    }
    private void updateStepperButtons() {
        verticalMarginMinus.setEnabled(!busy&&verticalMarginTenths>0);cornerMinus.setEnabled(!busy&&cornerTenths>0);cornerPlus.setEnabled(!busy&&cornerTenths<500);
        marginMinus.setEnabled(!busy&&marginTenths>0);  borderMinus.setEnabled(!busy&&borderEnabled&&borderTenths>0); borderPlus.setEnabled(!busy&&borderEnabled&&borderTenths<50);
        shadowSizeMinus.setEnabled(!busy&&shadowEnabled&&shadowSizeTenths>0);shadowSizePlus.setEnabled(!busy&&shadowEnabled&&shadowSizeTenths<100);shadowAngleMinus.setEnabled(!busy&&shadowEnabled&&shadowAngle>0);shadowAnglePlus.setEnabled(!busy&&shadowEnabled&&shadowAngle<360);
        for(Map.Entry<SeekBar,Button[]> entry:allSteppers.entrySet()){SeekBar seek=entry.getKey();Button[] buttons=entry.getValue();buttons[0].setEnabled(!busy&&seek.isEnabled()&&seek.getProgress()>0);buttons[1].setEnabled(!busy&&seek.isEnabled()&&seek.getProgress()<seek.getMax());for(Button button:buttons)button.setAlpha(button.isEnabled()?1f:.3f);}
        for(Button b:new Button[]{marginMinus,marginPlus,verticalMarginMinus,verticalMarginPlus,cornerMinus,cornerPlus,borderMinus,borderPlus,shadowSizeMinus,shadowSizePlus,shadowAngleMinus,shadowAnglePlus}) b.setAlpha(b.isEnabled()?1f:.3f);
    }
    private static final int CAMERA_MODE=3;
    private static final String[] NORMAL_TABS={"画框","画布","水印"}, BODY_TABS={"机身","背景","参数"};
    private MinimalSwitch showParams;
    private LinearLayout paramPanel;
    private final EditText[] params=new EditText[6];
    private final Button[] paramStyles=new Button[2];
    private LinearLayout extraParams;
    private static final int[] FIELD_INDEX={3,4,5,2,0,1};
    private int[] bodyValues=CameraFrame.DEFAULT.clone();
    private Button modelPicker;
    private PopupWindow modelMenu;
    private final MaterialTile[] deskChoices=new MaterialTile[CameraFrame.FINISH.length];
    private final SeekBar[] bodySliders=new SeekBar[CameraFrame.DEFAULT.length];
    private final TextView[] bodyLabels=new TextView[CameraFrame.DEFAULT.length];
    private final String[] sliderTitles=new String[CameraFrame.DEFAULT.length];
    private CameraFrame.Materials bodyPreview,bodyExport;
    private boolean loadingBodies,bodyFailed;
    private void loadBodies(){
        if(bodyPreview!=null||loadingBodies||destroyed)return;
        loadingBodies=true;bodyFailed=false;
        CameraFrame.Materials mat=new CameraFrame.Materials(getAssets(),true,typography);
        previewWorker.execute(()->{
            boolean ok=false;
            try{
                for(int model=0;model<CameraFrame.MODELS.length;model++)mat.load(model,1080,model==0);
                ok=true;
            }
            catch(java.io.IOException|RuntimeException|OutOfMemoryError failure){
                android.util.Log.e("FilmFrame","Camera preview",failure);
            }
            final boolean loaded=ok;
            runOnUiThread(()->{
                loadingBodies=false;
                if(destroyed||!loaded||homeVisible||editorMode!=CAMERA_MODE){mat.release();bodyFailed=!loaded;}
                else bodyPreview=mat;
                if(!destroyed){preview.invalidate();deskChoices[3].invalidate();}
            });
        });
    }
    private int pageIndex(int tab){
        return editorMode==CAMERA_MODE?pages.length+1+tab:editorMode==2?pages.length:tab;
    }
    private void updateNav(){
        String[] titles=editorMode==CAMERA_MODE?BODY_TABS:NORMAL_TABS;
        for(int i=0;i<3;i++){
            NavItem nav=navButtons.get(i);
            if(!titles[i].contentEquals(nav.text.getText())){
                nav.text.setText(titles[i]);nav.setContentDescription("切换到"+titles[i]+"页面");nav.icon.invalidate();
            }
        }
    }
    private void bodyChange(int key,int value){
        if(syncingInputs||busy||editorMode!=CAMERA_MODE||bodyValues[key]==value)return;
        bodyValues[key]=value;saveSettings();refreshBody();updateStepperButtons();
        requestSizeEstimate();preview.invalidate();
    }
    private LinearLayout bodyPanel(int index){
        LinearLayout pane=panel(null);pane.setPadding(0,0,0,0);pane.setTag("bodyPage:"+index);
        ScrollView scroll=settingsScroll("bodyScroll:"+index);
        LinearLayout stack=vertical();stack.setPadding(dp(16),dp(11),dp(16),dp(12));
        scroll.addView(stack,new ScrollView.LayoutParams(-1,-2));pane.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        pageHost.addView(pane,new FrameLayout.LayoutParams(-1,-1));return stack;
    }
    private void bodySlider(LinearLayout stack,int key,String title,int min,int max){
        sliderTitles[key]=title;
        TextView name=label("",13,INK,true);bodyLabels[key]=name;stack.addView(name);
        SeekBar bar=frameSlider(stack,max-min,bodyValues[key]-min,"body:"+CameraFrame.KEYS[key]);
        bodySliders[key]=bar;bar.setContentDescription(title);
        allSteppers.get(bar)[0].setContentDescription("减少"+title+" 1");
        allSteppers.get(bar)[1].setContentDescription("增加"+title+" 1");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int value,boolean user){bodyChange(key,min+value);}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
    }
    private void buildBodyPages(){
        LinearLayout body=bodyPanel(0);
        body.addView(label("相机型号",13,INK,true));
        space(body,5);
        modelPicker=button("",false);
        modelPicker.setTag("body:model");
        modelPicker.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        modelPicker.setPadding(dp(13),0,dp(13),0);
        modelPicker.setCompoundDrawables(null,null,new ModelMark(false),null);
        modelPicker.setOnClickListener(v->showModelMenu());
        body.addView(modelPicker,new LinearLayout.LayoutParams(-1,dp(42)));
        space(body,6);bodySlider(body,CameraFrame.SIZE,"机身大小",35,88);
        bodySlider(body,CameraFrame.Y,"垂直位置",0,100);
        LinearLayout desk=bodyPanel(1);desk.addView(label("背景材质",13,INK,true));space(desk,5);
        LinearLayout tiles=row();desk.addView(tiles,new LinearLayout.LayoutParams(-1,dp(67)));
        for(int i=0;i<deskChoices.length;i++){
            final int id=i;MaterialTile tile=new MaterialTile(i);deskChoices[i]=tile;
            tile.setOnClickListener(v->bodyChange(CameraFrame.DESK,id));
            tiles.addView(tile,new LinearLayout.LayoutParams(0,-1,1));
        }
        space(desk,6);bodySlider(desk,CameraFrame.LIGHT,"光影强度",0,100);
        bodySlider(desk,CameraFrame.SHADE,"阴影",0,100);
        final LinearLayout parameterPage=bodyPanel(2);
        LinearLayout toggle=row();parameterPage.addView(toggle);
        toggle.addView(label("显示参数",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        showParams=new MinimalSwitch(this);showParams.setTag("body:info");showParams.setContentDescription("显示参数");
        toggle.addView(showParams,new LinearLayout.LayoutParams(dp(52),dp(32)));
        showParams.setOnCheckedChangeListener((b,on)->{
            if(syncingInputs||busy)return;
            bodyChange(CameraFrame.INFO,on?1:0);
            if(on)parameterPage.post(()->{
                if(showParams.isChecked()&&parameterPage.getParent() instanceof ScrollView)
                    ((ScrollView)parameterPage.getParent()).smoothScrollTo(0,Math.max(0,toggle.getTop()-dp(8)));
            });
        });
        paramPanel=vertical();parameterPage.addView(paramPanel);space(paramPanel,8);
        LinearLayout styles=segmented();paramPanel.addView(styles);
        for(int i=0;i<2;i++){
            final int style=i;
            Button choice=paramStyles[i]=button(i==0?"经典":"信息卡",false);
            choice.setTag("body:style:"+i);choice.setOnClickListener(v->bodyChange(CameraFrame.STYLE,style));
            styles.addView(choice,segmentItem());
        }
        space(paramPanel,10);
        bodySlider(paramPanel,CameraFrame.FONT,"文字大小",30,150);
        bodySlider(paramPanel,CameraFrame.INSET,"上下边距",0,100);
        LinearLayout line=row();paramPanel.addView(line);
        extraParams=vertical();paramPanel.addView(extraParams);
        String[] titles={"光圈","快门","ISO","焦距","镜头","地点"};
        for(int i=0;i<6;i++){
            if(i>=3){space(extraParams,8);line=row();extraParams.addView(line);}
            final int k=i;LinearLayout col=vertical();col.setPadding(dp(2),0,dp(2),0);
            line.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            col.addView(label(titles[i],12,INK,true));space(col,4);
            EditText e=params[i]=input("","body:param:"+i,i>=4?48:14);e.setTextSize(13);
            e.setPadding(dp(6),0,dp(6),0);e.setGravity(Gravity.CENTER);e.setContentDescription(titles[i]);
            col.addView(e,new LinearLayout.LayoutParams(-1,dp(40)));
            watch(e,()->{customCamera[FIELD_INDEX[k]]=e.getText().toString();saveSettings();requestSizeEstimate();preview.invalidate();});
        }
    }
    private void chooseFromPreview(){
        if(busy||editorMode!=CAMERA_MODE||bodyValues[0]>=0)return;
        boolean opening=!panelExpanded||currentPage!=0;
        if(opening)showPage(0);
        ((ScrollView)editor.findViewWithTag("bodyScroll:0")).scrollTo(0,0);
        Runnable open=()->{
            if(!homeVisible&&modelPicker.isShown()&&panelExpanded&&currentPage==0&&bodyValues[0]<0&&modelMenu==null)showModelMenu();
        };
        if(opening)modelPicker.postDelayed(open,235);
        else modelPicker.post(open);
    }
    private void showModelMenu(){
        if(busy||editorMode!=CAMERA_MODE)return;
        closeModelMenu();
        LinearLayout menu=new LinearLayout(this);menu.setOrientation(LinearLayout.HORIZONTAL);menu.setTag("body:modelMenu");menu.setGravity(Gravity.TOP);
        PopupWindow popup=new PopupWindow(menu,modelPicker.getWidth(),dp(184),true);
        popup.setBackgroundDrawable(background(Color.WHITE,INSET_RADIUS,HAIRLINE));
        popup.setElevation(dp(5));popup.setOutsideTouchable(true);
        popup.setOnDismissListener(()->{if(modelMenu==popup)modelMenu=null;});
        modelMenu=popup;
        int current=bodyValues[CameraFrame.MODEL];
        int family=current==7||current==9?current-1:current;
        int brand=0;
        for(int k=0;k<CameraFrame.GROUPS.length;k++){
            for(int id:CameraFrame.GROUPS[k])if(id==family)brand=k;
        }
        fillPicker(menu,popup,brand,-1);
        popup.showAsDropDown(modelPicker,0,dp(4));
    }
    private void fillPicker(LinearLayout menu,PopupWindow popup,int brand,int family){
        menu.removeAllViews();
        int count=Math.max(CameraFrame.BRANDS.length,CameraFrame.GROUPS[brand].length);
        int height=Math.min(dp(44*count+8),popup.getMaxAvailableHeight(modelPicker,dp(4)));
        for(int col=0;col<(family<0?2:3);col++){
            boolean left=col==0,color=col==2;ScrollView pane=new ScrollView(this);
            LinearLayout list=vertical();list.setPadding(dp(4),dp(4),dp(4),dp(4));pane.addView(list);
            menu.addView(pane,new LinearLayout.LayoutParams(0,-1,family<0?(left?.43f:.57f):(left?.33f:color?.26f:.41f)));
            for(int i=0;i<(left?CameraFrame.BRANDS.length:color?2:CameraFrame.GROUPS[brand].length);i++){
                final int id=left?i:color?family+i:CameraFrame.GROUPS[brand][i];
                boolean finishes=!left&&!color&&(id==6||id==8);
                boolean active=left?id==brand:color?id==bodyValues[0]:family>=0?id==family:id==bodyValues[0]||finishes&&bodyValues[0]==id+1;
                String title=color?(i==0?"黑色":"银色"):left?CameraFrame.BRANDS[id]+"  ›":CameraFrame.MODELS[id].replaceFirst("^(Sony|Nikon|RICOH|LUMIX|Canon) ","").replace(" 黑色","  ›");
                Button b=button(title,false);b.setTag((left?"body:brand:":color?"body:color:":"body:model:")+id);
                b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setPadding(dp(7),0,dp(4),0);
                b.setTextSize(13);b.setSingleLine(true);b.setAutoSizeTextTypeUniformWithConfiguration(9,14,1,2);
                b.setTextColor(active?GREEN:INK);b.setBackground(surface(active?0xffe1ecdf:Color.WHITE,INSET_RADIUS,0));
                if(!left&&!finishes&&active)b.setCompoundDrawables(null,null,new ModelMark(true),null);
                b.setOnClickListener(v->{if(left)fillPicker(menu,popup,id,-1);else if(finishes)fillPicker(menu,popup,brand,id);else{closeModelMenu();bodyChange(0,id);}});
                list.addView(b,new LinearLayout.LayoutParams(-1,dp(44)));
                if(active&&!left&&!color)b.post(()->b.requestRectangleOnScreen(new Rect(0,0,b.getWidth(),b.getHeight()),true));
            }
        }
        if(popup.isShowing())popup.update(modelPicker,0,dp(4),modelPicker.getWidth(),height);
        else popup.setHeight(height);
    }
    private void closeModelMenu(){
        if(modelMenu!=null)modelMenu.dismiss();
    }
    private class ModelMark extends Drawable {
        private final boolean check;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ModelMark(boolean check){
            this.check=check;
            setBounds(0,0,dp(18),dp(18));
            paint.setColor(GREEN);paint.setStrokeWidth(dp(1.8f));paint.setStrokeCap(Paint.Cap.ROUND);
        }
        public void draw(Canvas c){
            c.drawLine(dp(3),dp(check?9:7),dp(8),dp(12),paint);
            c.drawLine(dp(8),dp(12),dp(15),dp(check?5:7),paint);
        }
        public void setAlpha(int alpha){paint.setAlpha(alpha);}
        public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
        public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private void refreshBody(){
        if(editorMode!=CAMERA_MODE||modelPicker==null)return;
        boolean previous=syncingInputs;
        syncingInputs=true;
        try{
            String model=bodyValues[0]<0?"选择相机":CameraFrame.MODELS[bodyValues[CameraFrame.MODEL]];
            if(!model.contentEquals(modelPicker.getText())){
                modelPicker.setText(model);
                modelPicker.setContentDescription("相机型号，"+model+"，展开选择");
            }
            modelPicker.setEnabled(!busy);
            showParams.setEnabled(!busy);showParams.setChecked(bodyValues[CameraFrame.INFO]!=0);
            paramPanel.setVisibility(showParams.isChecked()?View.VISIBLE:View.GONE);
            boolean card=CameraFrame.grouped(bodyValues);
            extraParams.setVisibility(card?View.VISIBLE:View.GONE);
            for(int i=0;i<2;i++){styleChoice(paramStyles[i],bodyValues[CameraFrame.STYLE]==i,true);paramStyles[i].setEnabled(!busy);}
            sliderTitles[CameraFrame.INSET]=card?"信息间距":"上下边距";
            bodySliders[CameraFrame.INSET].setContentDescription(sliderTitles[CameraFrame.INSET]);
            String[] hints={previewMetadata.aperture,previewMetadata.exposure,previewMetadata.iso,previewMetadata.focal,previewMetadata.lens,""};
            for(int k=0;k<6;k++){
                params[k].setEnabled(!busy);params[k].setHint(hints[k]);
                if(!customCamera[FIELD_INDEX[k]].equals(params[k].getText().toString()))params[k].setText(customCamera[FIELD_INDEX[k]]);
            }
            for(int i=0;i<deskChoices.length;i++){
                MaterialTile tile=deskChoices[i];
                tile.setEnabled(!busy);
                boolean selected=bodyValues[CameraFrame.DESK]==i;
                if(tile.isSelected()!=selected){tile.setSelected(selected);tile.invalidate();}
            }
            int[] limits=CameraFrame.limits(bodyValues,previewBitmap!=null&&CameraFrame.portrait(previewBitmap));
            bodySliders[CameraFrame.SIZE].setMax(card?30:53);
            bodySliders[CameraFrame.FONT].setMax(limits[0]-30);
            bodySliders[CameraFrame.INSET].setMax(limits[1]);
            for(int i=0;i<bodySliders.length;i++)if(bodySliders[i]!=null){
                boolean applies=i!=CameraFrame.LIGHT||bodyValues[CameraFrame.DESK]!=1&&bodyValues[CameraFrame.DESK]!=4;
                bodyLabels[i].setVisibility(applies?View.VISIBLE:View.GONE);
                ((View)bodySliders[i].getParent()).setVisibility(applies?View.VISIBLE:View.GONE);
                boolean waiting=bodyValues[0]<0&&(i==CameraFrame.SIZE||i==CameraFrame.Y);
                bodySliders[i].setEnabled(!busy&&applies&&!waiting);
                bodySliders[i].setAlpha(waiting?.32f:1f);
                bodyLabels[i].setAlpha(waiting?.5f:1f);
                bodySliders[i].setProgress(bodyValues[i]-(i==CameraFrame.SIZE?35:i==CameraFrame.FONT?30:0));
                String title=sliderTitles[i]+"  "+(i==CameraFrame.FONT?bodySliders[i].getProgress()+30:bodySliders[i].getProgress()+(i==CameraFrame.SIZE?35:0));
                if(!title.contentEquals(bodyLabels[i].getText()))bodyLabels[i].setText(title);
            }
        }finally{syncingInputs=previous;}
    }
    private class MaterialTile extends View {
        final int desk;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        MaterialTile(int index){super(MainActivity.this);desk=index;setContentDescription(CameraFrame.FINISH[index]);
            setTag("body:desk:"+index);setFocusable(true);}
        @Override protected void onDraw(Canvas c){
            float mid=getWidth()/2f,half=Math.min(dp(22),mid-dp(4));
            RectF box=new RectF(mid-half,dp(3),mid+half,dp(46));int r=dp(11);
            int saved=c.save();Path clip=new Path();clip.addRoundRect(box,r,r,Path.Direction.CW);c.clipPath(clip);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
            if(desk==3&&bodyPreview!=null)c.drawBitmap(bodyPreview.wood(),null,box,p);
            else{
                int[][] colors={{0xfff9f2da,0xffa4bcba,0xff43534d},{-1,-1},{0xff59595b,0xff101012},{0xff915535,0xff35180f},{0xfff5f0e5,0xfff5f0e5}};
                p.setShader(new LinearGradient(box.left,0,box.right,box.bottom,colors[desk],null,Shader.TileMode.CLAMP));
                c.drawRect(box,p);p.setShader(null);
            }
            c.restoreToCount(saved);
            p.setColor(isSelected()?GREEN:HAIRLINE);p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(isSelected()?2:1));c.drawRoundRect(box,r,r,p);
            if(isSelected()){
                float x=box.right-dp(6),y=dp(9);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
                c.drawCircle(x,y,dp(9),p);p.setColor(GREEN);c.drawCircle(x,y,dp(8),p);
                p.setColor(Color.WHITE);p.setStrokeWidth(dp(1.6f));p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x-dp(4),y,x-dp(1),y+dp(3),p);c.drawLine(x-dp(1),y+dp(3),x+dp(4),y-dp(3),p);
            }
            p.setStyle(Paint.Style.FILL);p.setColor(isSelected()?GREEN:INK);p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(11));p.setTypeface(typography.chinese(isSelected()));
            c.drawText(CameraFrame.FINISH[desk],mid,dp(62),p);
        }
    }

    private void buildUi() {
        EditorLayout root=new EditorLayout(this);editor=root; root.setTag("editor");root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener((v,insets)->{ Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()); v.setPadding(i.left,i.top,i.right,i.bottom); return insets; });
        stage=new FrameLayout(this);stage.setBackgroundColor(BG);stage.addView(root,new FrameLayout.LayoutParams(-1,-1));setContentView(stage);
        LinearLayout photoArea=vertical();photoArea.setTag("photoArea");root.addView(photoArea,new LinearLayout.LayoutParams(-1,0));
        LinearLayout title=row();title.setTag("header");title.setPadding(dp(20),dp(5),dp(20),dp(5));
                View back=new View(this){final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas c){p.setColor(GREEN);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);Path arrow=new Path();arrow.moveTo(dp(17),dp(10));arrow.lineTo(dp(10),dp(17));arrow.lineTo(dp(17),dp(24));c.drawPath(arrow,p);}};
        back.setTag("editor:back");back.setContentDescription("返回边框选择");back.setFocusable(true);back.setBackground(surface(Color.TRANSPARENT,PILL_RADIUS,0));back.setOnClickListener(v->{if(busy)onBackPressed();else showHome();});LinearLayout.LayoutParams backLp=new LinearLayout.LayoutParams(dp(30),dp(34));backLp.rightMargin=dp(4);title.addView(back,backLp);
        editorTitle=label("FilmFrame",22,INK,true);title.addView(editorTitle,new LinearLayout.LayoutParams(0,-2,1));
        export=button("导出",true);export.setTextSize(13); export.setContentDescription("设置参数并导出全部照片"); title.addView(export,new LinearLayout.LayoutParams(dp(70),dp(34))); photoArea.addView(title,new LinearLayout.LayoutParams(-1,dp(44)));
        export.setOnClickListener(v->{ if(busy) { cancel=true; export.setEnabled(false); export.setContentDescription("正在停止导出"); } else showExportSettings(); });
        preview=new Preview(); preview.setTag("preview"); preview.setContentDescription("画布和画框效果预览"); photoArea.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout info=row(); info.setPadding(dp(20),0,dp(20),0); count=label("",12,MUTED,false); position=label("",12,GREEN,true); info.addView(count,new LinearLayout.LayoutParams(0,-2,1)); info.addView(position); root.addView(info,new LinearLayout.LayoutParams(-1,dp(24)));
        horizontal=new HorizontalScrollView(this); horizontal.setTag("thumbnails"); horizontal.setHorizontalScrollBarEnabled(false); horizontal.setClipToPadding(false); horizontal.setPadding(dp(16),dp(4),dp(16),dp(4));
        strip=row(); horizontal.addView(strip,new HorizontalScrollView.LayoutParams(-2,-1)); LinearLayout thumbnailBar=row();thumbnailBar.setTag("thumbnailBar");thumbnailBar.setPadding(0,0,dp(16),0);thumbnailBar.addView(horizontal,new LinearLayout.LayoutParams(0,dp(64),1));syncButton=new SyncTile();syncButton.setTag("sync:all");syncButton.setContentDescription("将当前照片的编辑设置同步到所有照片");syncButton.setOnClickListener(v->syncAllPhotos());thumbnailBar.addView(syncButton,new LinearLayout.LayoutParams(dp(56),dp(56)));root.addView(thumbnailBar,new LinearLayout.LayoutParams(-1,dp(64)));
        horizontal.getViewTreeObserver().addOnScrollChangedListener(()->loadVisibleThumbnails()); horizontal.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->loadVisibleThumbnails());
        SlidingPages host=new SlidingPages(this);pageHost=host; host.setTag("pages"); LinearLayout.LayoutParams hostLp=new LinearLayout.LayoutParams(-1,0,1); hostLp.setMargins(dp(16),dp(6),dp(16),dp(6)); root.addView(host,hostLp);
        pages[0]=panel(null);pages[0].setPadding(0,0,0,0);ScrollView frameScroll=new ScrollView(this);frameScroll.setTag("frameScroll");frameScroll.setFillViewport(true);frameScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);frameScroll.setScrollBarSize(dp(2));frameScroll.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);if(Build.VERSION.SDK_INT>=29)frameScroll.setVerticalScrollbarThumbDrawable(background(0x66246950,2,0));LinearLayout frameControls=vertical();frameControls.setTag("frameControls");frameControls.setPadding(dp(18),dp(12),dp(18),dp(16));frameScroll.addView(frameControls,new ScrollView.LayoutParams(-1,-2));pages[0].addView(frameScroll,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout filmRatioPanel=vertical();filmRatioPanel.setTag("filmRatioPanel");
        filmRatioPanel.addView(label("画布比例",13,INK,true));space(filmRatioPanel,6);
        LinearLayout filmRatios=segmented();filmRatioPanel.addView(filmRatios);space(filmRatioPanel,12);
        for(int i=0;i<FILM_RATIOS.length;i++){
            final int ratio=FILM_RATIOS[i];
            Button b=button(CanvasSpec.LABELS[ratio],false);filmRatioButtons[i]=b;b.setTag("filmRatio:"+i);b.setTextSize(13);
            filmRatios.addView(b,segmentItem());
            b.setOnClickListener(v->{if(!busy&&editorMode==1){canvasRatio=ratio;saveSettings();updateSettings();}});
        }
        frameControls.addView(filmRatioPanel);
        LinearLayout equalRow=row();equalRow.setTag("equalRow");equalRow.addView(label("横竖边框等宽",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));equalSwitch=new MinimalSwitch(this);equalSwitch.setTag("equalSwitch");equalSwitch.setContentDescription("横竖边框等宽");equalSwitch.setChecked(equalBorders);equalRow.addView(equalSwitch,new LinearLayout.LayoutParams(dp(52),dp(32)));frameControls.addView(equalRow);space(frameControls,12);equalSwitch.setOnCheckedChangeListener((b,checked)->{if(syncingInputs)return;if(busy){syncingInputs=true;equalSwitch.setChecked(equalBorders);syncingInputs=false;return;}equalBorders=checked;ratioLocked=false;if(checked)verticalMarginTenths=marginTenths;syncModeControls();saveSettings();updateSettings();});
        marginLabel=label("",13,INK,true); frameControls.addView(marginLabel); marginSeek=frameSlider(frameControls,editorMode==1?250:Math.max(500,marginTenths),marginTenths,"margin");space(frameControls,8);
        verticalMarginLabel=label("",13,INK,true);frameControls.addView(verticalMarginLabel);verticalMarginSeek=frameSlider(frameControls,Math.max(500,verticalMarginTenths),verticalMarginTenths,"verticalMargin");space(frameControls,8);
        cornerLabel=label("",13,INK,true);frameControls.addView(cornerLabel);cornerSeek=frameSlider(frameControls,500,cornerTenths,"corner");space(frameControls,8);
        LinearLayout borderRow=row();borderRow.setTag("borderRow");borderRow.addView(label("添加边框",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));borderSwitch=new MinimalSwitch(this);borderSwitch.setTag("borderSwitch");borderSwitch.setContentDescription("添加边框");borderSwitch.setChecked(borderEnabled);borderRow.addView(borderSwitch,new LinearLayout.LayoutParams(dp(52),dp(32)));frameControls.addView(borderRow);space(frameControls,6);
        borderSwitch.setOnCheckedChangeListener((button,checked)->{if(syncingInputs||checked==borderEnabled)return;if(busy){borderSwitch.setChecked(borderEnabled);return;}borderEnabled=checked;saveSettings();updateSettings();});
        borderDetails=vertical();borderDetails.setTag("borderDetails");frameControls.addView(borderDetails);
        borderLabel=label("",13,INK,true); borderDetails.addView(borderLabel); borderSeek=frameSlider(borderDetails,50,borderTenths,"border");
        space(frameControls,12);LinearLayout shadowRow=row();shadowRow.setTag("shadowRow");shadowRow.addView(label("添加阴影",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));shadowSwitch=new MinimalSwitch(this);shadowSwitch.setTag("shadowSwitch");shadowSwitch.setContentDescription("添加阴影");shadowSwitch.setChecked(shadowEnabled);shadowRow.addView(shadowSwitch,new LinearLayout.LayoutParams(dp(52),dp(32)));frameControls.addView(shadowRow);space(frameControls,6);
        shadowDetails=vertical();shadowDetails.setTag("shadowDetails");frameControls.addView(shadowDetails);shadowSizeLabel=label("",13,INK,true);shadowDetails.addView(shadowSizeLabel);shadowSizeSeek=frameSlider(shadowDetails,100,shadowSizeTenths,"shadowSize");space(shadowDetails,8);shadowAngleLabel=label("",13,INK,true);shadowDetails.addView(shadowAngleLabel);shadowAngleSeek=frameSlider(shadowDetails,360,shadowAngle,"shadowAngle");
        shadowSwitch.setOnCheckedChangeListener((button,checked)->{if(syncingInputs||checked==shadowEnabled)return;if(busy){shadowSwitch.setChecked(shadowEnabled);return;}shadowEnabled=checked;saveSettings();updateSettings();});
        pages[1]=panel("画布比例");
        ratioPicker=button("自由比例",false);ratioPicker.setTag("ratioPicker");
        ratioPicker.setCompoundDrawables(null,null,new ModelMark(false),null);
        ratioPicker.setOnClickListener(v->openRatios());
        pages[1].addView(ratioPicker,new LinearLayout.LayoutParams(-1,dp(40)));
        space(pages[1],10);pages[1].addView(label("画布颜色",15,INK,true));space(pages[1],4);
        LinearLayout colors=row();colors.setTag("canvasColors");
        for(int i=0;i<3;i++){
            final int mode=i;MaterialTile tile=new MaterialTile(new int[]{1,2,0}[i]);
            tile.setTag("background:"+i);colorButtons.add(tile);
            tile.setOnClickListener(v->{if(!busy){backgroundMode=mode;saveSettings();updateSettings();}});
            colors.addView(tile,new LinearLayout.LayoutParams(0,-1,1));
        }
        pages[1].addView(colors,new LinearLayout.LayoutParams(-1,dp(67)));
        frostControls=vertical();frostControls.setTag("frostControls");frostControls.setPadding(dp(24),dp(10),dp(24),0);frostLabel=label("",13,INK,true);frostControls.addView(frostLabel);frostSeek=slider(frostControls,100,frostBlur,"frost:blur");pages[1].addView(frostControls);frostSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar seek,int value,boolean user){if(syncingInputs)return;frostBlur=value;preview.clearFrost();updateSettings();}public void onStartTrackingTouch(SeekBar seek){}public void onStopTrackingTouch(SeekBar seek){saveSettings();}});
        exportSettings=vertical();exportSettings.setTag("exportSettings");exportSettings.addView(label("清晰度",13,INK,true));space(exportSettings,8); LinearLayout resolutions=segmented();
        for(int size:new int[]{1080,2160,4096}) {String name=size==1080?"低":size==2160?"中":"高"; Button b=button(name,false); b.setTag(size); b.setContentDescription("清晰度"+name+"，输出长边 "+size+" 像素"); resolutionButtons.add(b); resolutions.addView(b,segmentItem()); b.setOnClickListener(v->{ if(!busy) { outputSize=size; updateSettings(); } }); }
        exportSettings.addView(resolutions); space(exportSettings,8); qualityLabel=label("",13,INK,true); exportSettings.addView(qualityLabel); qualitySeek=slider(exportSettings,99,quality-1,"quality");
        outputSummary=label("",12,GREEN,true);outputSummary.setTag("outputSummary");outputSummary.setLineSpacing(dp(2),1); exportSettings.addView(outputSummary);
        SeekBar.OnSeekBarChangeListener change=new SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(SeekBar s,int value,boolean fromUser) {if(syncingInputs)return; marginTenths=marginSeek.getProgress();verticalMarginTenths=verticalMarginSeek.getProgress();if(editorMode==0&&(s==marginSeek||s==verticalMarginSeek)){ratioLocked=false;if(equalBorders){if(s==marginSeek)verticalMarginTenths=marginTenths;else marginTenths=verticalMarginTenths;syncingInputs=true;marginSeek.setProgress(marginTenths);verticalMarginSeek.setProgress(verticalMarginTenths);syncingInputs=false;}}cornerTenths=cornerSeek.getProgress(); borderTenths=borderSeek.getProgress(); shadowSizeTenths=shadowSizeSeek.getProgress();shadowAngle=shadowAngleSeek.getProgress(); updateSettings(); } public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {saveSettings();} };
        marginSeek.setOnSeekBarChangeListener(change);verticalMarginSeek.setOnSeekBarChangeListener(change);cornerSeek.setOnSeekBarChangeListener(change); borderSeek.setOnSeekBarChangeListener(change); qualitySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser) {
                if(syncingInputs) return;
                quality=progress+1;
                updateSettings();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });shadowSizeSeek.setOnSeekBarChangeListener(change);shadowAngleSeek.setOnSeekBarChangeListener(change);
        LinearLayout canvasContent=pages[1];canvasContent.setBackground(null);pages[1]=panel(null);pages[1].setPadding(0,0,0,0);ScrollView canvasScroll=settingsScroll("canvasScroll");canvasScroll.addView(canvasContent,new ScrollView.LayoutParams(-1,-2));pages[1].addView(canvasScroll,new LinearLayout.LayoutParams(-1,-1));
        buildWatermarkPage();
        buildColorPage();
        for(int i=0;i<pages.length;i++) {
            pages[i].setTag("page:"+i);
            host.addView(pages[i],new FrameLayout.LayoutParams(-1,-1));
        }
        host.addView(colorOptions,new FrameLayout.LayoutParams(-1,-1));
        buildBodyPages();
        FrameLayout dock=new FrameLayout(this); dock.setClipChildren(false); dock.setClipToPadding(false);
        LinearLayout navigation=row(); navigation.setPadding(dp(6),dp(5),dp(6),dp(5)); navigation.setBackground(background(0xFCFFFFFF,PILL_RADIUS,HAIRLINE)); navigation.setElevation(0);
        String[] names={"画框","画布","水印"};
        for(int i=0;i<names.length;i++) { final int page=i; NavItem item=new NavItem(names[i],i); item.setTag("nav:"+i); navButtons.add(item); navigation.addView(item,new LinearLayout.LayoutParams(0,-1,1)); item.setOnClickListener(v->{if(panelExpanded&&currentPage==page)collapsePanel();else showPage(page);}); }
        FrameLayout.LayoutParams dockLp=new FrameLayout.LayoutParams(-1,dp(64)); dockLp.setMargins(dp(22),dp(4),dp(22),dp(8)); dock.addView(navigation,dockLp); root.addView(dock,new LinearLayout.LayoutParams(-1,dp(76)));
        filmOptions=panel("胶片文字");filmOptions.setTag("filmOptions");HorizontalScrollView filmScroll=new HorizontalScrollView(this);filmScroll.setTag("filmScroll");filmScroll.setHorizontalScrollBarEnabled(false);filmScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);LinearLayout filmRow=row();filmScroll.addView(filmRow,new HorizontalScrollView.LayoutParams(-2,-1));
        for(int i=0;i<FilmFrameRenderer.LABELS.length;i++){final int stock=i;Button choice=button(FilmFrameRenderer.LABELS[i],false);choice.setTextSize(12);choice.setTag("film:"+i);choice.setContentDescription("胶片文字 "+FilmFrameRenderer.LABELS[i]);filmButtons.add(choice);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(130),dp(38));if(i>0)lp.leftMargin=dp(6);filmRow.addView(choice,lp);choice.setOnClickListener(v->{if(!busy){filmStock=stock;saveSettings();updateFilmChoices();requestSizeEstimate();preview.invalidate();}});}
        filmOptions.addView(filmScroll,new LinearLayout.LayoutParams(-1,dp(38)));LinearLayout.LayoutParams filmLp=new LinearLayout.LayoutParams(-1,dp(110));filmLp.setMargins(dp(16),dp(6),dp(16),dp(6));root.addView(filmOptions,3,filmLp);filmOptions.setVisibility(View.GONE);
        root.setPhotoArea(photoArea);
        home=new HomeScreen(this,typography,this::enterEditor);refreshPresets();
        if(Build.VERSION.SDK_INT>=35)home.setOnApplyWindowInsetsListener((v,insets)->{Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});

    }
    private ScrollView settingsScroll(String tag){ScrollView scroll=new ScrollView(this);scroll.setTag(tag);scroll.setFillViewport(true);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);scroll.setScrollBarSize(dp(2));if(Build.VERSION.SDK_INT>=29)scroll.setVerticalScrollbarThumbDrawable(background(0x66246950,2,0));return scroll;}
    private EditText input(String value,String tag,int length){
        EditText edit=new EditText(this);edit.setTag(tag);edit.setSingleLine(true);edit.setTextSize(14);edit.setTextColor(INK);edit.setHintTextColor(MUTED);edit.setTypeface(typography.chinese(false));edit.setIncludeFontPadding(false);edit.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);edit.setPadding(dp(14),0,dp(14),0);edit.setBackground(background(GROUP,INSET_RADIUS,0));edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(length)});edit.setText(typography.format(value,false));edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);edit.setOnEditorActionListener((view,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){edit.clearFocus();((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(edit.getWindowToken(),0);return true;}return false;});return edit;
    }
    private void watch(EditText edit,Runnable changed){edit.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(!syncingInputs)changed.run();}public void afterTextChanged(android.text.Editable text){for(AppTypography.FontSpan span:text.getSpans(0,text.length(),AppTypography.FontSpan.class))text.removeSpan(span);if(text.length()==0)return;android.text.Spanned styled=(android.text.Spanned)typography.format(text.toString(),false);for(AppTypography.FontSpan span:styled.getSpans(0,styled.length(),AppTypography.FontSpan.class))text.setSpan(span,styled.getSpanStart(span),styled.getSpanEnd(span),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}});}
    private void buildWatermarkPage(){
        pages[2]=panel(null);pages[2].setPadding(0,0,0,0);ScrollView scroll=settingsScroll("watermarkScroll");LinearLayout controls=vertical();controls.setPadding(dp(18),dp(14),dp(18),dp(18));scroll.addView(controls,new ScrollView.LayoutParams(-1,-2));pages[2].addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        controls.addView(presetControls(0));LinearLayout modes=segmented();String[] labels={"关闭","图片"};for(int i=0;i<labels.length;i++){final int mode=i*2;Button b=button(labels[i],false);b.setTag("watermark:mode:"+mode);watermarkModeButtons.add(b);modes.addView(b,segmentItem());b.setOnClickListener(v->{if(!busy){watermarkMode=mode;saveSettings();updateSettings();}});}controls.addView(modes);space(controls,12);
        watermarkDetails=vertical();controls.addView(watermarkDetails);
        watermarkImport=button("导入图片",false);watermarkImport.setTag("watermark:image");watermarkImport.setOnClickListener(v->chooseWatermark());watermarkDetails.addView(watermarkImport,new LinearLayout.LayoutParams(-1,dp(44)));


        space(watermarkDetails,12);watermarkSizeLabel=label("",13,INK,true);watermarkDetails.addView(watermarkSizeLabel);watermarkSizeSeek=slider(watermarkDetails,60,watermarkSize-10,"watermark:size");watermarkOpacityLabel=label("",13,INK,true);watermarkDetails.addView(watermarkOpacityLabel);watermarkOpacitySeek=slider(watermarkDetails,90,watermarkOpacity-10,"watermark:opacity");
        SeekBar.OnSeekBarChangeListener listener=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int value,boolean user){if(syncingInputs)return;watermarkSize=watermarkSizeSeek.getProgress()+10;watermarkOpacity=watermarkOpacitySeek.getProgress()+10;updateWatermarkControls();requestSizeEstimate();updateStepperButtons();preview.invalidate();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){saveSettings();}};watermarkSizeSeek.setOnSeekBarChangeListener(listener);watermarkOpacitySeek.setOnSeekBarChangeListener(listener);
        space(watermarkDetails,6);watermarkDetails.addView(label("位置",13,INK,true));for(int row=0;row<3;row++){space(watermarkDetails,6);LinearLayout positions=segmented();for(int col=0;col<3;col++){final int position=row*3+col;Button b=button(WatermarkRenderer.POSITIONS[position],false);b.setTag("watermark:position:"+position);b.setTextSize(12);watermarkPositionButtons.add(b);positions.addView(b,segmentItem());b.setOnClickListener(v->{if(!busy){watermarkPosition=position;watermarkX=position%3*500;watermarkY=position/3*500;syncingInputs=true;watermarkXSeek.setProgress(watermarkX);watermarkYSeek.setProgress(watermarkY);syncingInputs=false;saveSettings();updateSettings();}});}watermarkDetails.addView(positions);}
        space(watermarkDetails,12);watermarkMarginLabel=label("",13,INK,true);watermarkDetails.addView(watermarkMarginLabel);watermarkMarginSeek=slider(watermarkDetails,1000,watermarkMarginTenths,"watermark:margin");watermarkMarginSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar seek,int value,boolean user){if(syncingInputs)return;watermarkMarginTenths=value;updateWatermarkControls();requestSizeEstimate();updateStepperButtons();preview.invalidate();}public void onStartTrackingTouch(SeekBar seek){}public void onStopTrackingTouch(SeekBar seek){saveSettings();}});
        space(watermarkDetails,10);watermarkXLabel=label("",13,INK,true);watermarkDetails.addView(watermarkXLabel);watermarkXSeek=slider(watermarkDetails,1000,watermarkX,"watermark:x");watermarkYLabel=label("",13,INK,true);watermarkDetails.addView(watermarkYLabel);watermarkYSeek=slider(watermarkDetails,1000,watermarkY,"watermark:y");SeekBar.OnSeekBarChangeListener xy=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar seek,int value,boolean user){if(syncingInputs)return;watermarkX=watermarkXSeek.getProgress();watermarkY=watermarkYSeek.getProgress();updateWatermarkControls();requestSizeEstimate();preview.invalidate();}public void onStartTrackingTouch(SeekBar seek){}public void onStopTrackingTouch(SeekBar seek){saveSettings();}};watermarkXSeek.setOnSeekBarChangeListener(xy);watermarkYSeek.setOnSeekBarChangeListener(xy);
    }
    private void buildColorPage(){
        colorOptions=panel(null);colorOptions.setTag("colorOptions");colorOptions.setPadding(0,0,0,0);ScrollView scroll=settingsScroll("colorScroll");LinearLayout controls=vertical();controls.setPadding(dp(18),dp(14),dp(18),dp(16));scroll.addView(controls,new ScrollView.LayoutParams(-1,-2));colorOptions.addView(scroll,new LinearLayout.LayoutParams(-1,-1));controls.addView(label("标题",13,INK,true));space(controls,8);colorTitleInput=input(colorTitle,"color:title",60);colorTitleInput.setContentDescription("色卡边框标题");controls.addView(colorTitleInput,new LinearLayout.LayoutParams(-1,dp(44)));watch(colorTitleInput,()->{colorTitle=colorTitleInput.getText().toString();saveSettings();requestSizeEstimate();preview.invalidate();});
        space(controls,14);LinearLayout camera=row();camera.addView(label("相机参数",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));colorCameraSwitch=new MinimalSwitch(this);colorCameraSwitch.setTag("color:camera");colorCameraSwitch.setContentDescription("显示相机品牌和参数");colorCameraSwitch.setChecked(colorCamera);camera.addView(colorCameraSwitch,new LinearLayout.LayoutParams(dp(52),dp(32)));controls.addView(camera);colorCameraSwitch.setOnCheckedChangeListener((b,checked)->{if(syncingInputs||checked==colorCamera)return;if(busy){colorCameraSwitch.setChecked(colorCamera);return;}colorCamera=checked;saveSettings();updateSettings();});
        LinearLayout time=row();time.addView(label("拍摄时间",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));colorDateSwitch=new MinimalSwitch(this);colorDateSwitch.setTag("color:date");colorDateSwitch.setContentDescription("显示原图拍摄时间");colorDateSwitch.setChecked(colorDate);time.addView(colorDateSwitch,new LinearLayout.LayoutParams(dp(52),dp(32)));controls.addView(time);colorDateSwitch.setOnCheckedChangeListener((b,checked)->{if(syncingInputs||checked==colorDate)return;if(busy){colorDateSwitch.setChecked(colorDate);return;}colorDate=checked;saveSettings();updateSettings();});colorDetails=vertical();controls.addView(colorDetails);space(colorDetails,8);cameraInfo=label("—",12,MUTED,false);cameraInfo.setTag("color:metadata");cameraInfo.setLineSpacing(dp(4),1);colorDetails.addView(cameraInfo);buildCameraInputs(colorDetails);
    }
    private void buildCameraInputs(LinearLayout controls){
        space(controls,10);LinearLayout modes=segmented();for(int i=0;i<2;i++){final boolean custom=i==1;Button choice=button(custom?"自定义":"读取 EXIF",false);choice.setTag("camera:mode:"+i);cameraModes.add(choice);modes.addView(choice,segmentItem());choice.setOnClickListener(v->{if(busy)return;cameraCustom=custom;saveSettings();updateSettings();});}controls.addView(modes);
        cameraCustomFields=vertical();cameraCustomFields.setTag("camera:fields");controls.addView(cameraCustomFields);String[] names={"品牌","型号","焦距","光圈","快门","ISO"};for(int i=0;i<6;i++){final int at=i;space(cameraCustomFields,8);LinearLayout line=row();TextView title=label(names[i],12,INK,true);line.addView(title,new LinearLayout.LayoutParams(dp(48),-2));EditText edit=input(customCamera[i],"camera:custom:"+i,48);edit.setContentDescription("自定义相机"+names[i]);cameraInputs[i]=edit;line.addView(edit,new LinearLayout.LayoutParams(0,dp(42),1));cameraCustomFields.addView(line);watch(edit,()->{customCamera[at]=edit.getText().toString();saveSettings();requestSizeEstimate();updateCameraInfo();preview.invalidate();});}
        space(cameraCustomFields,8);LinearLayout filmRow=row();filmRow.addView(label("胶卷",12,INK,true),new LinearLayout.LayoutParams(dp(48),-2));filmChoice=button("选择胶卷",false);filmChoice.setTag("color:film");filmChoice.setOnClickListener(v->chooseFilm());filmRow.addView(filmChoice,new LinearLayout.LayoutParams(0,dp(42),1));cameraCustomFields.addView(filmRow);
    }
    private void chooseFilm(){
        if(busy)return;LinearLayout card=vertical();card.setTag("film:dialog");card.addView(label("胶卷",22,INK,true));space(card,16);EditText name=input(filmName,"film:input",48);name.setContentDescription("自定义胶卷名称");watch(name,()->{});card.addView(name,new LinearLayout.LayoutParams(-1,dp(44)));space(card,14);String[] stocks={"Kodak Gold 200","Kodak ColorPlus 200","Kodak UltraMax 400","Kodak Ektar 100","Fujifilm 200","Fujifilm 400"};
        for(int i=0;i<stocks.length;i+=2){LinearLayout choices=row();for(int j=i;j<Math.min(i+2,stocks.length);j++){final String value=stocks[j];Button choice=button(value,false);choice.setTag("film:choice:"+j);choice.setTextSize(12);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(34),1);if(j>i)lp.leftMargin=dp(8);choices.addView(choice,lp);choice.setOnClickListener(v->name.setText(typography.format(value,false)));}card.addView(choices);space(card,6);}space(card,16);LinearLayout actions=row();Button cancel=button("取消",false),save=button("确定",true);cancel.setTag("film:cancel");save.setTag("film:save");actions.addView(cancel,new LinearLayout.LayoutParams(0,dp(44),1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.leftMargin=dp(8);actions.addView(save,lp);card.addView(actions);Dialog dialog=styledDialog(card);cancel.setOnClickListener(v->dialog.dismiss());save.setOnClickListener(v->{filmName=name.getText().toString().replaceAll("\\s+"," ").trim();dialog.dismiss();saveSettings();updateSettings();});
    }
    private CameraMetadata resolvedMetadata(CameraMetadata original){return resolveMetadata(original,cameraCustom,customCamera);}
    private static CameraMetadata resolveMetadata(CameraMetadata original,boolean custom,String[] values){return custom?CameraMetadata.custom(values,original.date):original;}
    private WatermarkRenderer.Spec watermarkSpec(){return new WatermarkRenderer.Spec(watermarkMode,"",watermarkPosition,watermarkSize,watermarkOpacity,Color.BLACK,watermarkMarginTenths/10.0);}
    private ColorWatermarkRenderer.Spec colorSpec(){return new ColorWatermarkRenderer.Spec(colorTitle,colorCamera,colorDate,cameraCustom?filmName:"");}
    private Bitmap snapshotWatermark(){return watermarkMode==2&&watermarkImage!=null?watermarkImage.copy(Bitmap.Config.ARGB_8888,false):null;}
    private void updateWatermarkControls(){
        for(Button save:presetSaveButtons)save.setEnabled(!busy&&!presetSaving&&!watermarkLoading);for(LinearLayout strip:presetStrips)if(strip!=null)for(int i=0;i<strip.getChildCount();i++)strip.getChildAt(i).setEnabled(!busy&&!presetSaving&&!watermarkLoading);
        for(int i=0;i<watermarkModeButtons.size();i++){styleChoice(watermarkModeButtons.get(i),i*2==watermarkMode,true);watermarkModeButtons.get(i).setEnabled(!busy&&!watermarkLoading);}watermarkDetails.setVisibility(watermarkMode==0?View.GONE:View.VISIBLE);watermarkImport.setVisibility(watermarkMode==2?View.VISIBLE:View.GONE);watermarkImport.setText(watermarkLoading?"正在读取…":watermarkImage==null?"导入图片":"更换图片");watermarkImport.setEnabled(!busy&&!watermarkLoading);watermarkSizeSeek.setEnabled(!busy);watermarkOpacitySeek.setEnabled(!busy);watermarkMarginSeek.setEnabled(!busy);watermarkMarginLabel.setVisibility(editorMode==1?View.VISIBLE:View.GONE);((View)watermarkMarginSeek.getParent()).setVisibility(editorMode==1?View.VISIBLE:View.GONE);watermarkXLabel.setVisibility(editorMode==0?View.VISIBLE:View.GONE);watermarkYLabel.setVisibility(editorMode==0?View.VISIBLE:View.GONE);((View)watermarkXSeek.getParent()).setVisibility(editorMode==0?View.VISIBLE:View.GONE);((View)watermarkYSeek.getParent()).setVisibility(editorMode==0?View.VISIBLE:View.GONE);watermarkXLabel.setText("距左边  "+percent(watermarkX));watermarkYLabel.setText("距上边  "+percent(watermarkY));watermarkXSeek.setEnabled(!busy);watermarkYSeek.setEnabled(!busy);watermarkMarginLabel.setText("距边框  "+percent(watermarkMarginTenths));watermarkSizeLabel.setText("大小  "+watermarkSize+"");watermarkOpacityLabel.setText("不透明度  "+watermarkOpacity+"");for(int i=0;i<watermarkPositionButtons.size();i++){watermarkPositionButtons.get(i).setVisibility(editorMode==1&&i<6?View.GONE:View.VISIBLE);((View)watermarkPositionButtons.get(i).getParent()).setVisibility(editorMode==1&&i<6?View.GONE:View.VISIBLE);styleChoice(watermarkPositionButtons.get(i),editorMode==1?i==watermarkPosition:(watermarkX==i%3*500&&watermarkY==i/3*500),true);watermarkPositionButtons.get(i).setEnabled(!busy);}colorDetails.setVisibility(colorCamera?View.VISIBLE:View.GONE);cameraCustomFields.setVisibility(cameraCustom&&colorCamera?View.VISIBLE:View.GONE);for(int i=0;i<cameraModes.size();i++){styleChoice(cameraModes.get(i),(i==1)==cameraCustom,true);cameraModes.get(i).setEnabled(!busy&&colorCamera);}for(EditText edit:cameraInputs)edit.setEnabled(!busy&&colorCamera);filmChoice.setText(filmName.isEmpty()?"选择胶卷":filmName);filmChoice.setEnabled(!busy&&colorCamera);colorTitleInput.setEnabled(!busy);colorCameraSwitch.setEnabled(!busy);colorDateSwitch.setEnabled(!busy);colorCameraSwitch.setChecked(colorCamera);colorDateSwitch.setChecked(colorDate);updateCameraInfo();updateStepperButtons();
    }
    private void updateCameraInfo(){if(cameraInfo==null)return;CameraMetadata metadata=resolvedMetadata(previewMetadata);String info=metadata.summary();if(!previewMetadata.date.isEmpty())info+=(info.isEmpty()?"":"\n")+previewMetadata.date;cameraInfo.setText(photos.isEmpty()?"—":info.isEmpty()?"未读取到相机参数":info);}
    private void chooseWatermark(){if(busy||watermarkLoading)return;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(intent,104);}catch(ActivityNotFoundException e){toast("未找到系统图片选择器");}}
    private void importWatermark(Uri uri){
        if(uri==null||busy||watermarkLoading)return;watermarkLoading=true;final java.io.File file=newStampFile();updateSelection();updateWatermarkControls();worker.execute(()->{Bitmap image=null;String error=null;try{image=FrameRenderer.decode(getContentResolver(),uri,2048);PresetStore.writeBitmap(file,image);}catch(Exception|OutOfMemoryError e){if(image!=null)image.recycle();image=null;error="无法导入此图片水印，请重新选择";}final Bitmap imported=image;final String message=error;runOnUiThread(()->{if(destroyed){if(imported!=null)imported.recycle();return;}watermarkLoading=false;if(imported!=null){if(watermarkImage!=null)watermarkImage.recycle();watermarkImage=imported;activeStampPath=file.getAbsolutePath();watermarkRevision++;watermarkMode=2;saveSettings();}else toast(message);updateSelection();updateSettings();});});
    }

    private LinearLayout presetControls(int kind){LinearLayout group=vertical();LinearLayout top=row();top.addView(label("预设",13,INK,true),new LinearLayout.LayoutParams(0,-2,1));Button save=button("保存预设",false);save.setTextSize(12);save.setTag("preset:save:"+kind);save.setOnClickListener(v->namePreset(kind));presetSaveButtons.add(save);top.addView(save,new LinearLayout.LayoutParams(dp(92),dp(30)));group.addView(top);HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setTag("preset:scroll:"+kind);scroll.setHorizontalScrollBarEnabled(false);LinearLayout strip=row();presetStrips[kind==0?0:1]=strip;scroll.addView(strip,new HorizontalScrollView.LayoutParams(-2,-1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(36));lp.topMargin=dp(8);group.addView(scroll,lp);space(group,12);return group;}
    private void refreshPresets(){
        for(int slot=0;slot<2;slot++){final int kind=slot==0?0:2;LinearLayout strip=presetStrips[slot];if(strip==null)continue;strip.removeAllViews();java.util.List<org.json.JSONObject> saved=presets.list(kind);((View)strip.getParent()).setVisibility(saved.isEmpty()?View.GONE:View.VISIBLE);for(org.json.JSONObject preset:saved){Button choice=button(preset.optString("name"),false);choice.setTag("preset:item:"+preset.optString("id"));choice.setTextSize(12);choice.setContentDescription("使用预设 "+preset.optString("name")+"，长按删除");choice.setEnabled(!busy&&!presetSaving&&!watermarkLoading);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(34));lp.rightMargin=dp(6);strip.addView(choice,lp);choice.setOnClickListener(v->applyPreset(preset));choice.setOnLongClickListener(v->{if(busy||presetSaving||watermarkLoading)return true;showConfirm("删除预设？",preset.optString("name"),"删除",()->{try{presets.remove(preset);refreshPresets();}catch(Exception e){toast("无法删除预设");}},"保留");return true;});}}
    }
    private org.json.JSONObject presetSettings(int kind) throws org.json.JSONException {org.json.JSONObject item=new org.json.JSONObject();if(kind==2)return item.put("title",colorTitle).put("camera",colorCamera).put("date",colorDate);return item.put("mode",watermarkMode).put("position",watermarkPosition).put("x",watermarkX).put("y",watermarkY).put("gapRatioTenths",watermarkMarginTenths).put("size",watermarkSize).put("opacity",watermarkOpacity);}
    private void namePreset(int kind){
        if(busy||presetSaving||watermarkLoading)return;if(kind==0&&(watermarkMode!=2||watermarkImage==null)){toast("请先导入图片水印");return;}LinearLayout card=vertical();card.addView(label("保存水印预设",22,INK,true));space(card,16);EditText name=input("预设 "+(presets.list(kind).size()+1),"preset:name",24);name.setContentDescription("预设名称");watch(name,()->{});card.addView(name,new LinearLayout.LayoutParams(-1,dp(46)));space(card,20);LinearLayout row=row();Button cancel=button("取消",false),save=button("保存",true);save.setTag("preset:confirm");row.addView(cancel,new LinearLayout.LayoutParams(0,dp(46),1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);lp.leftMargin=dp(10);row.addView(save,lp);card.addView(row);Dialog dialog=styledDialog(card);cancel.setOnClickListener(v->dialog.dismiss());save.setOnClickListener(v->{String title=name.getText().toString().trim();if(title.isEmpty()){name.setHint("请输入名称");name.requestFocus();return;}dialog.dismiss();savePreset(kind,title);});
    }
    private void savePreset(int kind,String name){
        if(busy||presetSaving||watermarkLoading)return;final org.json.JSONObject settings;final Bitmap image;try{settings=presetSettings(kind);image=kind==0?snapshotWatermark():null;}catch(Exception|OutOfMemoryError e){toast("无法保存预设");return;}presetSaving=true;updateWatermarkControls();refreshPresets();worker.execute(()->{String error=null;try{presets.save(kind,name,settings,image);}catch(Exception|OutOfMemoryError e){error="无法保存预设";}finally{if(image!=null)image.recycle();}final String failure=error;runOnUiThread(()->{if(destroyed)return;presetSaving=false;updateWatermarkControls();refreshPresets();if(failure!=null)toast(failure);});});
    }
    private void applyPreset(org.json.JSONObject item){
        if(busy||presetSaving||watermarkLoading)return;if(item.optInt("kind")==0&&item.optInt("mode")==2){watermarkLoading=true;final java.io.File file=newStampFile();updateSelection();refreshPresets();worker.execute(()->{Bitmap bitmap=null;String error=null;try{bitmap=presets.image(item);PresetStore.writeBitmap(file,bitmap);}catch(Exception|OutOfMemoryError e){if(bitmap!=null)bitmap.recycle();bitmap=null;error="无法读取预设图片";}final Bitmap loaded=bitmap;final String message=error;runOnUiThread(()->{if(destroyed){if(loaded!=null)loaded.recycle();return;}watermarkLoading=false;if(loaded!=null){if(watermarkImage!=null)watermarkImage.recycle();watermarkImage=loaded;activeStampPath=file.getAbsolutePath();watermarkRevision++;applyPresetValues(item);}else toast(message);updateSelection();refreshPresets();});});}else applyPresetValues(item);
    }
    private void applyPresetValues(org.json.JSONObject item){
        syncingInputs=true;try{if(item.optInt("kind")==2){colorTitle=item.optString("title","");colorCamera=item.optBoolean("camera",true);colorDate=item.optBoolean("date",true);colorTitleInput.setText(typography.format(colorTitle,false));}else{watermarkMode=item.optInt("mode")==2?2:0;watermarkPosition=Math.max(0,Math.min(8,item.optInt("position",8)));if(editorMode==1)watermarkPosition=6+watermarkPosition%3;watermarkX=Math.max(0,Math.min(1000,item.optInt("x",watermarkPosition%3*500)));watermarkY=Math.max(0,Math.min(1000,item.optInt("y",watermarkPosition/3*500)));watermarkMarginTenths=Math.max(0,Math.min(1000,item.optInt("gapRatioTenths",500)));watermarkSize=Math.max(10,Math.min(70,item.optInt("size",28)));watermarkOpacity=Math.max(10,Math.min(100,item.optInt("opacity",80)));watermarkSizeSeek.setProgress(watermarkSize-10);watermarkOpacitySeek.setProgress(watermarkOpacity-10);watermarkMarginSeek.setProgress(watermarkMarginTenths);watermarkXSeek.setProgress(watermarkX);watermarkYSeek.setProgress(watermarkY);}}finally{syncingInputs=false;}saveSettings();updateSettings();
    }

    private void updateFilmChoices(){for(int i=0;i<filmButtons.size();i++){Button choice=filmButtons.get(i);choice.setSelected(i==filmStock);choice.setTextColor(i==filmStock?Color.WHITE:MUTED);choice.setBackground(surface(i==filmStock?GREEN:GROUP,PILL_RADIUS,0));choice.setEnabled(!busy);}}
    private void syncModeControls(){syncingInputs=true;try{qualitySeek.setProgress(quality-1);frostSeek.setProgress(frostBlur);colorTitleInput.setText(typography.format(colorTitle,false));for(int i=0;i<6;i++)cameraInputs[i].setText(typography.format(customCamera[i],false));marginSeek.setMax(editorMode==1?250:Math.max(500,marginTenths));verticalMarginSeek.setMax(Math.max(500,verticalMarginTenths));marginSeek.setProgress(marginTenths);verticalMarginSeek.setProgress(verticalMarginTenths);cornerSeek.setProgress(cornerTenths);borderSeek.setProgress(borderTenths);shadowSizeSeek.setProgress(shadowSizeTenths);shadowAngleSeek.setProgress(shadowAngle);watermarkSizeSeek.setProgress(watermarkSize-10);watermarkOpacitySeek.setProgress(watermarkOpacity-10);watermarkMarginSeek.setProgress(watermarkMarginTenths);watermarkXSeek.setProgress(watermarkX);watermarkYSeek.setProgress(watermarkY);}finally{syncingInputs=false;}}
    private double renderVertical(int mode,double horizontal,double vertical,int width,int height,WatermarkRenderer.Spec spec){return mode==1?WatermarkRenderer.reserveVertical(horizontal,width,height,spec):vertical;}
    private int effectiveBackground(){return editorMode==1?0:backgroundMode;}
    private void drawWatermark(Canvas canvas,FrameGeometry geometry,int mode,WatermarkRenderer.Spec spec,Bitmap stamp,int x,int y){if(mode==1)WatermarkRenderer.drawOutside(canvas,geometry,spec,stamp,typography);else WatermarkRenderer.drawFree(canvas,geometry.canvasWidth,geometry.canvasHeight,spec,stamp,typography,x/10.0,y/10.0);}

    private void applyEditorMode(){updateNav();if(syncButton!=null)syncButton.setContentDescription(editorMode==CAMERA_MODE?"同步机身大小、位置、背景和参数样式":editorMode==2?"同步标题及相机参数和拍摄时间的显示开关":"将当前照片的编辑设置同步到所有照片");if(editorMode==CAMERA_MODE&&!homeVisible&&!bodyFailed)loadBodies();boolean square=editorMode==1,color=editorMode==2;editor.setFilmMode(false);pageHost.setVisibility(panelExpanded?View.VISIBLE:View.GONE);editor.setCollapsed(!panelExpanded);filmOptions.setVisibility(View.GONE);navButtons.get(1).setVisibility(square||color?View.GONE:View.VISIBLE);navButtons.get(2).setVisibility(color?View.GONE:View.VISIBLE);editor.findViewWithTag("filmRatioPanel").setVisibility(square?View.VISIBLE:View.GONE);editor.findViewWithTag("equalRow").setVisibility(editorMode==0?View.VISIBLE:View.GONE);syncingInputs=true;equalSwitch.setChecked(equalBorders);syncingInputs=false;equalSwitch.setEnabled(!busy);editorTitle.setText(editorMode==CAMERA_MODE?"相机边框":color?"色卡边框":square?"胶片边框":"简约边框");editorTitle.setTextSize(18);marginLabel.setText((square?"最小留白  ":"横向边框粗细  ")+percent(marginTenths));verticalMarginLabel.setVisibility(square?View.GONE:View.VISIBLE);((View)verticalMarginSeek.getParent()).setVisibility(square?View.GONE:View.VISIBLE);editor.findViewWithTag("borderRow").setVisibility(square?View.VISIBLE:View.GONE);borderDetails.setVisibility(square&&borderEnabled?View.VISIBLE:View.GONE);shadowDetails.setVisibility(shadowEnabled?View.VISIBLE:View.GONE);for(int i=0;i<navButtons.size();i++)navButtons.get(i).setActive(panelExpanded&&i==currentPage);editor.requestLayout();}
    private void showHome(){if(busy||watermarkLoading)return;
        if(editorMode==CAMERA_MODE){closeModelMenu();bodyPreview=null;cancelSizeEstimate();worker.execute(bodyExport::release);}
        homeVisible=true;editor.setVisibility(View.GONE);if(home.getParent()==null)stage.addView(home,new FrameLayout.LayoutParams(-1,-1));home.setVisibility(View.VISIBLE);home.requestApplyInsets();saveSettings();}
    private void enterEditor(int mode){if(busy||watermarkLoading)return;storeCurrentState();int nextMode=Math.max(0,Math.min(CAMERA_MODE,mode));
        if((nextMode==CAMERA_MODE)!=(editorMode==CAMERA_MODE))previewCache.evictAll();
        editorMode=nextMode;editor.findViewWithTag("frameScroll").scrollTo(0,0);bodyFailed=false;String prefix=editorMode+"|";for(String key:new ArrayList<>(photoEdits.keySet()))if(key.startsWith(prefix))photoEdits.remove(key);editingKey="";applyEditState(defaultsFor(editorMode));syncModeControls();currentPage=0;panelExpanded=false;homeVisible=false;preview.clearPhotoSlide();if(home.getParent()!=null)stage.removeView(home);editor.setVisibility(View.VISIBLE);applyEditorMode();loadPreview();updateSelection();updateSettings();editor.requestApplyInsets();}
    private void animatePanel(){android.transition.TransitionManager.endTransitions(editor);if(android.animation.ValueAnimator.areAnimatorsEnabled()&&editor.isLaidOut()){android.transition.TransitionSet set=new android.transition.TransitionSet();set.addTransition(new android.transition.ChangeBounds());set.addTransition(new android.transition.Slide(Gravity.BOTTOM).addTarget(pageHost));set.setDuration(220);android.transition.TransitionManager.beginDelayedTransition(editor,set);}}
    private void collapsePanel(){
        closeModelMenu();
        pageHost.showImmediate(pageIndex(currentPage));
        animatePanel();
        panelExpanded=false;
        pageHost.setVisibility(View.GONE);
        editor.setCollapsed(true);
        for(NavItem item:navButtons) item.setActive(false);
        editor.requestLayout();
    }
    private void showPage(int page) {
        closeModelMenu();
        if(editorMode==2||(editorMode==1&&page==1)) page=0;
        int panel=pageIndex(page);
        if(!panelExpanded) {
            pageHost.showImmediate(panel);
            animatePanel();
        } else {
            pageHost.showPage(panel);
        }
        panelExpanded=true;
        currentPage=page;
        pageHost.setVisibility(View.VISIBLE);
        editor.setCollapsed(false);
        for(int i=0;i<navButtons.size();i++) navButtons.get(i).setActive(i==page);
        if(ratioMenu!=null)ratioMenu.dismiss();
        editor.requestLayout();
    }
    private void openRatios(){
        if(busy)return;
        ScrollView scroll=new ScrollView(this);LinearLayout list=vertical();scroll.addView(list);
        PopupWindow popup=ratioMenu=new PopupWindow(scroll,ratioPicker.getWidth(),-2,true);
        popup.setBackgroundDrawable(background(Color.WHITE,INSET_RADIUS,HAIRLINE));
        popup.setOutsideTouchable(true);popup.setElevation(dp(5));
        for(int ratio:CanvasSpec.DISPLAY_ORDER){
            Button choice=button(CanvasSpec.LABELS[ratio],false);choice.setTag("ratio:"+ratio);
            styleChoice(choice,ratioLocked&&ratio==canvasRatio,true);
            choice.setOnClickListener(v->{popup.dismiss();canvasRatio=ratio;ratioLocked=true;equalBorders=false;
                updateRatioThickness();syncModeControls();saveSettings();updateSettings();});
            list.addView(choice,new LinearLayout.LayoutParams(-1,dp(42)));
        }
        popup.setHeight(Math.min(dp(336),popup.getMaxAvailableHeight(ratioPicker,dp(4))));
        popup.setOnDismissListener(()->ratioMenu=null);popup.showAsDropDown(ratioPicker,0,dp(4));
    }
    private void styleChoice(Button b,boolean selected,boolean solid) { b.setSelected(selected); b.setTextColor(selected?GREEN:MUTED); b.setBackground(surface(selected?Color.WHITE:Color.TRANSPARENT,PILL_RADIUS,selected?0xFFE4E7DF:0));b.setElevation(0);b.setTranslationZ(0); }
    private void updateRatioThickness(){if(editorMode!=0||!ratioLocked||previewBitmap==null)return;double[] m=SimpleFrameGeometry.margins(previewBitmap.getWidth(),previewBitmap.getHeight(),marginTenths/10.0,verticalMarginTenths/10.0,canvasRatio);marginTenths=(int)Math.round(m[0]*10);verticalMarginTenths=(int)Math.round(m[1]*10);}
    private FrameGeometry frameGeometry(Bitmap source,int longest,int mode,double horizontal,double vertical,int ratio,double border,PhotoShadow.Spec shadow,WatermarkRenderer.Spec wm){
        int width=source.getWidth(),height=source.getHeight();
        if(mode==0) {
            FrameGeometry frame=SimpleFrameGeometry.geometry(width,height,horizontal,vertical,ratio,longest);
            return PhotoShadow.reserveForSimpleFrame(frame,width,height,shadow);
        }
        int[] size=CanvasSpec.dimensions(ratio==2||ratio==7?ratio:0,longest);
        double marginY=horizontal*size[0]/size[1];
        return PhotoShadow.geometry(width,height,horizontal,renderVertical(mode,marginY,vertical,size[0],size[1],wm),border,size[0],size[1],shadow);
    }
    private int[] dimensions(){if(editorMode==CAMERA_MODE)return previewBitmap==null?new int[]{outputSize*3/4,outputSize}:CameraFrame.dimensions(previewBitmap,outputSize);if(previewBitmap!=null){if(editorMode==2)return ColorWatermarkRenderer.dimensions(previewBitmap.getWidth(),previewBitmap.getHeight(),outputSize);FrameGeometry g=frameGeometry(previewBitmap,outputSize,editorMode,marginTenths/10.0,verticalMarginTenths/10.0,(editorMode==1||ratioLocked)?canvasRatio:-1,effectiveBorderPercent(),shadowSpec(),watermarkSpec());return new int[]{g.canvasWidth,g.canvasHeight};}return CanvasSpec.dimensions(canvasRatio,outputSize);}
    private String percent(int tenths) { return String.format(Locale.ROOT,"%.1f",tenths/10.0); }
    private void saveSettings(){storeCurrentState();}
    private double effectiveBorderPercent(){return editorMode==1&&borderEnabled?borderTenths/10.0:0.0;}
    private PhotoShadow.Spec shadowSpec(){return new PhotoShadow.Spec(shadowEnabled,shadowSizeTenths/10.0,shadowAngle);}
    private void updateSettings() {
        if(editorMode==CAMERA_MODE){
            refreshBody();updateStepperButtons();
            qualityLabel.setText("JPG 输出质量  "+quality);
            for(Button b:resolutionButtons)styleChoice(b,((Integer)b.getTag())==outputSize,true);
            requestSizeEstimate();preview.invalidate();
            return;
        }
        marginLabel.setText((editorMode==1?"最小留白  ":"横向边框粗细  ")+percent(marginTenths));verticalMarginLabel.setText("竖向边框粗细  "+percent(verticalMarginTenths));cornerLabel.setText("照片圆角  "+percent(cornerTenths)); borderLabel.setText("边框粗细  "+percent(borderTenths)); qualityLabel.setText("JPG 输出质量  "+quality+"");
        borderDetails.setVisibility(borderEnabled?View.VISIBLE:View.GONE);borderSeek.setEnabled(!busy&&borderEnabled);borderSwitch.setChecked(borderEnabled);borderSwitch.setEnabled(!busy);
        shadowSwitch.setChecked(shadowEnabled);shadowSwitch.setEnabled(!busy);shadowDetails.setVisibility(shadowEnabled?View.VISIBLE:View.GONE);shadowSizeSeek.setEnabled(!busy&&shadowEnabled);shadowAngleSeek.setEnabled(!busy&&shadowEnabled);shadowSizeLabel.setText("阴影大小  "+percent(shadowSizeTenths));shadowAngleLabel.setText("阴影角度  "+shadowAngle+"°");
        updateWatermarkControls();updateFilmChoices();updateStepperButtons(); for(int i=0;i<colorButtons.size();i++) colorButtons.get(i).setSelected(i==backgroundMode);
        if(editorMode==1)for(int i=0;i<FILM_RATIOS.length;i++)styleChoice(filmRatioButtons[i],canvasRatio==FILM_RATIOS[i],true);
        ratioPicker.setText(ratioLocked?CanvasSpec.LABELS[canvasRatio]:"自由比例");
        for(Button b:resolutionButtons) styleChoice(b,((Integer)b.getTag())==outputSize,true);
        frostControls.setVisibility(backgroundMode==2?View.VISIBLE:View.GONE);frostLabel.setText("毛玻璃模糊度  "+frostBlur);frostSeek.setEnabled(!busy);
        requestSizeEstimate();applyEditorMode(); preview.invalidate();
    }
    private String sizeKey(){return photos.isEmpty()?"":photos.get(index)+"|"+editorMode+"|"+Arrays.toString(bodyValues)+"|"+frostBlur+"|"+equalBorders+"|"+ratioLocked+"|"+cameraCustom+"|"+filmName+"|"+Arrays.toString(customCamera)+"|"+filmStock+"|"+watermarkX+"|"+watermarkY+"|"+watermarkSpec().key()+"|"+watermarkRevision+"|"+colorTitle+"|"+colorCamera+"|"+colorDate+"|"+outputSize+"|"+canvasRatio+"|"+quality+"|"+backgroundMode+"|"+marginTenths+"|"+verticalMarginTenths+"|"+cornerTenths+"|"+borderEnabled+"|"+borderTenths+"|"+borderColorMode+"|"+shadowEnabled+"|"+shadowSizeTenths+"|"+shadowAngle;}
    private void updateOutputSummary(){int[] d=dimensions();String size=photos.isEmpty()?"—":estimatedBytes>=0?"约 "+JpegSizeEstimator.format(estimatedBytes):estimatedBytes==-2?"大小暂不可用":"大小计算中…";String dimensions=editorMode>0&&previewBitmap==null?"长边 "+outputSize+" px":d[0]+" × "+d[1]+" px";outputSummary.setText("当前照片  "+dimensions+"  ·  JPG  ·  "+quality+"  ·  "+size);}
    private void cancelSizeEstimate(){mainHandler.removeCallbacks(estimateTask);sizeToken++;pendingSizeKey="";}
    private void requestSizeEstimate(){
        if(busy||destroyed||homeVisible)return;String key=sizeKey();
        if(key.isEmpty()){cancelSizeEstimate();measuredSizeKey="";estimatedBytes=-1;updateOutputSummary();return;}
        if(key.equals(measuredSizeKey)||key.equals(pendingSizeKey)){updateOutputSummary();return;}
        cancelSizeEstimate();measuredSizeKey="";estimatedBytes=-1;pendingSizeKey=key;updateOutputSummary();mainHandler.postDelayed(estimateTask,250);
    }
    private WatermarkRenderer.Spec watermarkFor(Bundle state){return new WatermarkRenderer.Spec(state.getInt("watermarkMode"),"",state.getInt("watermarkPosition"),state.getInt("watermarkSize"),state.getInt("watermarkOpacity"),Color.BLACK,state.getInt("watermarkMarginTenths")/10.0);}
    private Bitmap renderEdited(Bitmap source,Uri uri,Bundle state,int mode,int longest) throws java.io.IOException {
        if(mode==CAMERA_MODE){
            int[] values=CameraFrame.read(state);
            String line=values[CameraFrame.INFO]==0?"":CameraFrame.caption(CameraMetadata.read(getContentResolver(),uri),state.getStringArray("camera"),values);
            return CameraFrame.render(bodyExport,source,longest,values,line);
        }
        if(mode==2)return ColorWatermarkRenderer.render(source,longest,new ColorWatermarkRenderer.Spec(state.getString("colorTitle",""),state.getBoolean("colorCamera"),state.getBoolean("colorDate"),state.getBoolean("cameraCustom")?state.getString("filmName",""):""),resolveMetadata(CameraMetadata.read(getContentResolver(),uri),state.getBoolean("cameraCustom"),state.getStringArray("camera")),typography);
        WatermarkRenderer.Spec wm=watermarkFor(state);PhotoShadow.Spec shadow=new PhotoShadow.Spec(state.getBoolean("shadowEnabled"),state.getInt("shadowSizeTenths")/10.0,state.getInt("shadowAngle"));FrameGeometry geometry=frameGeometry(source,longest,mode,state.getInt("marginTenths")/10.0,state.getInt("verticalMarginTenths")/10.0,(mode==1||state.getBoolean("ratioLocked"))?state.getInt("canvasRatio"):-1,mode==1&&state.getBoolean("borderEnabled")?state.getInt("borderTenths")/10.0:0,shadow,wm);
        Bitmap stamp=null,result=null;try{String path=state.getString("activeStampPath","");if(wm.mode==2&&!path.isEmpty()){stamp=BitmapFactory.decodeFile(path);if(stamp==null)throw new java.io.IOException("图片水印无法读取，请重新导入");}result=FrameRenderer.render(source,geometry,mode==1?0:state.getInt("backgroundMode"),Color.BLACK,shadow,state.getInt("cornerTenths")/10.0,state.getInt("frostBlur"));drawWatermark(new Canvas(result),geometry,mode,wm,stamp,state.getInt("watermarkX"),state.getInt("watermarkY"));return result;}catch(RuntimeException|OutOfMemoryError e){if(result!=null)result.recycle();throw e;}finally{if(stamp!=null)stamp.recycle();}
    }
    private void estimateCurrentSize(){
        if(destroyed||busy||photos.isEmpty())return;final int token=sizeToken,mode=editorMode,longest=outputSize,selectedQuality=quality;final String key=pendingSizeKey;final Uri uri=Uri.parse(photos.get(index));final Bundle state=captureEditState();worker.execute(()->{Bitmap source=null,output=null;long bytes=-2;try{if(token!=sizeToken)return;source=FrameRenderer.decode(getContentResolver(),uri,Math.max(2160,longest));if(token!=sizeToken)return;output=renderEdited(source,uri,state,mode,longest);if(token!=sizeToken)return;bytes=JpegSizeEstimator.measure(output,selectedQuality);}catch(Exception|OutOfMemoryError ignored){}finally{if(source!=null)source.recycle();if(output!=null)output.recycle();}final long measured=bytes;runOnUiThread(()->{if(destroyed||token!=sizeToken)return;pendingSizeKey="";measuredSizeKey=key;estimatedBytes=measured;updateOutputSummary();});});
    }
    private void select(int target) {
        if(busy||watermarkLoading||target<0||target>=photos.size()||target==index)return;
        preview.captureSlide(target>index?1:-1);
        setThumbnailSelected(index,false);
        index=target;
        setThumbnailSelected(index,true);
        position.setText("当前 "+(index+1)+" / "+photos.size());
        revealCurrentThumbnail();
        loadPreview();
    }
    private void updateSelection() {
        refreshBody();
        syncButton.setEnabled(!busy&&!watermarkLoading&&photos.size()>1);syncButton.invalidate();count.setText(photos.isEmpty()?"尚未导入照片":"已导入 "+photos.size()+" 张"); position.setText(photos.isEmpty()?"":"当前 "+(index+1)+" / "+photos.size());
        updateWatermarkControls();updateFilmChoices();updateStepperButtons(); for(MaterialTile b:colorButtons) b.setEnabled(!busy);
        borderSwitch.setEnabled(!busy);
        shadowSwitch.setEnabled(!busy);shadowSizeSeek.setEnabled(!busy&&shadowEnabled);shadowAngleSeek.setEnabled(!busy&&shadowEnabled);
        marginSeek.setEnabled(!busy);verticalMarginSeek.setEnabled(!busy);cornerSeek.setEnabled(!busy); borderSeek.setEnabled(!busy&&borderEnabled); qualitySeek.setEnabled(!busy); ratioPicker.setEnabled(!busy); for(Button b:resolutionButtons) b.setEnabled(!busy);
        updateStepperButtons();export.setContentDescription(busy?"停止导出":"设置参数并导出全部照片");export.setEnabled(busy||(!photos.isEmpty()&&!watermarkLoading)); export.setText(busy?"停止":"导出"); export.setAlpha(export.isEnabled()?1f:.4f);
        if(!stripPhotos.equals(photos)||strip.getChildCount()==0) {
            stripPhotos.clear(); stripPhotos.addAll(photos); strip.removeAllViews(); failedThumbnails.clear();
            for(int i=0;i<photos.size();i++) {
                final int target=i; FrameLayout tile=new FrameLayout(this); tile.setTag("thumbnail:"+i); tile.setContentDescription("第"+(i+1)+"张原图缩略图");
                tile.addView(new Thumbnail(photos.get(i),i),new FrameLayout.LayoutParams(-1,-1)); tile.setOnClickListener(v->select(target));
                CloseMark close=new CloseMark(); close.setTag("remove:"+i); close.setContentDescription("移除第"+(i+1)+"张照片"); FrameLayout.LayoutParams closeLp=new FrameLayout.LayoutParams(dp(32),dp(32),Gravity.TOP|Gravity.RIGHT); tile.addView(close,closeLp); close.setOnClickListener(v->removePhoto(target));
                addStripTile(tile);
            }
            addTile=new ActionTile(false); addTile.setTag("action:add"); addTile.setContentDescription("批量添加照片"); addTile.setOnClickListener(v->choosePhotos()); addStripTile(addTile);
            clearTile=new ActionTile(true); clearTile.setTag("action:clear"); clearTile.setContentDescription("移除全部已选照片"); clearTile.setOnClickListener(v->requestClearPhotos()); addStripTile(clearTile);
        }
        for(int i=0;i<photos.size();i++) { FrameLayout tile=(FrameLayout)strip.getChildAt(i); tile.setSelected(i==index); tile.setEnabled(!busy); tile.getChildAt(1).setEnabled(!busy); tile.getChildAt(1).setAlpha(busy?.35f:1f); invalidateThumbnail(i); }
        addTile.setEnabled(!busy); addTile.setAlpha(busy?.4f:1f); clearTile.setEnabled(!busy&&!photos.isEmpty()); clearTile.setAlpha(clearTile.isEnabled()?1f:.35f);
        loadVisibleThumbnails();
        requestSizeEstimate();
        revealCurrentThumbnail();
    }
    private void setThumbnailSelected(int at,boolean selected){
        strip.getChildAt(at).setSelected(selected);
        invalidateThumbnail(at);
    }
    private void revealCurrentThumbnail(){
        horizontal.post(()->{ if(destroyed) return; int x=index*dp(64),visible=horizontal.getWidth()-dp(32); if(x<horizontal.getScrollX()) horizontal.scrollTo(x,0); else if(x+dp(56)>horizontal.getScrollX()+visible) horizontal.scrollTo(Math.max(0,x+dp(56)-visible),0); loadVisibleThumbnails(); });
    }
    private void addStripTile(View tile) {LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(56),dp(56)); lp.rightMargin=dp(8); strip.addView(tile,lp);}
    private void invalidateThumbnail(int target) {if(target>=0&&target<photos.size()&&target<strip.getChildCount()) {FrameLayout tile=(FrameLayout)strip.getChildAt(target); tile.invalidate(); tile.getChildAt(0).invalidate();}}
    private void removePhoto(int target) {
        if(busy||watermarkLoading||target<0||target>=photos.size()) return;
        storeCurrentState();String removed=photos.remove(target);cameraIds.remove(removed);for(int mode=0;mode<=CAMERA_MODE;mode++)photoEdits.remove(mode+"|"+removed);if(removed.equals(editingKey))editingKey="";if(target<index) index--; index=Math.max(0,Math.min(index,photos.size()-1));
        updateSelection(); loadPreview(); 
    }
    private void requestClearPhotos() {
        if(busy||watermarkLoading||photos.isEmpty()) return;
        showConfirm("清空已选照片？","只移除当前列表中的照片，原图和已导出的照片会保留。","清空",()->{photos.clear();cameraIds.clear();photoEdits.clear();editingKey="";applyEditState(defaultsFor(editorMode));syncModeControls(); index=0; updateSelection(); loadPreview(); },"保留");
    }
    private class SyncTile extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);SyncTile(){super(MainActivity.this);setFocusable(true);setBackground(surface(Color.WHITE,TILE_RADIUS,HAIRLINE));}
        @Override protected void onDraw(Canvas canvas){float cx=getWidth()/2f,cy=dp(22);paint.setColor(GREEN);paint.setAlpha(isEnabled()?255:90);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.6f));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);Path arrows=new Path();arrows.moveTo(cx-dp(10),cy-dp(1));arrows.cubicTo(cx-dp(10),cy-dp(11),cx+dp(9),cy-dp(11),cx+dp(9),cy-dp(2));arrows.moveTo(cx+dp(4),cy-dp(5));arrows.lineTo(cx+dp(9),cy-dp(1));arrows.lineTo(cx+dp(12),cy-dp(6));arrows.moveTo(cx+dp(10),cy+dp(2));arrows.cubicTo(cx+dp(10),cy+dp(12),cx-dp(9),cy+dp(12),cx-dp(9),cy+dp(3));arrows.moveTo(cx-dp(4),cy+dp(6));arrows.lineTo(cx-dp(9),cy+dp(2));arrows.lineTo(cx-dp(12),cy+dp(7));canvas.drawPath(arrows,paint);paint.setStyle(Paint.Style.FILL);paint.setTypeface(typography.chinese(false));paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(10));canvas.drawText("同步",cx,getHeight()-dp(9),paint);}
    }
    private class CloseMark extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        CloseMark() {super(MainActivity.this);}
        @Override protected void onDraw(Canvas c) {float x=getWidth()-dp(10),y=dp(10); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); c.drawCircle(x,y,dp(9),paint); paint.setColor(GREEN); paint.setStrokeWidth(dp(1.7f)); paint.setStrokeCap(Paint.Cap.ROUND); c.drawLine(x-dp(3),y-dp(3),x+dp(3),y+dp(3),paint); c.drawLine(x+dp(3),y-dp(3),x-dp(3),y+dp(3),paint);}
    }
    private class ActionTile extends View {
        final boolean clearAll; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ActionTile(boolean clearAll) {super(MainActivity.this); this.clearAll=clearAll;}
        @Override protected void onDraw(Canvas c) {
            float cx=getWidth()/2f,cy=dp(22); paint.setColor(GREEN); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(1.3f)); paint.setPathEffect(new DashPathEffect(new float[]{dp(4),dp(3)},0)); c.drawRoundRect(new RectF(dp(3),dp(3),getWidth()-dp(3),getHeight()-dp(3)),dp(TILE_RADIUS),dp(TILE_RADIUS),paint); paint.setPathEffect(null); paint.setStrokeWidth(dp(1.8f)); paint.setStrokeCap(Paint.Cap.ROUND);
            if(clearAll) {c.drawLine(cx-dp(8),cy-dp(6),cx+dp(8),cy-dp(6),paint); c.drawLine(cx-dp(3),cy-dp(9),cx+dp(3),cy-dp(9),paint); c.drawRoundRect(cx-dp(6),cy-dp(4),cx+dp(6),cy+dp(8),dp(2),dp(2),paint); c.drawLine(cx-dp(2),cy-dp(1),cx-dp(2),cy+dp(5),paint); c.drawLine(cx+dp(2),cy-dp(1),cx+dp(2),cy+dp(5),paint);}
            else {c.drawLine(cx-dp(8),cy,cx+dp(8),cy,paint); c.drawLine(cx,cy-dp(8),cx,cy+dp(8),paint);}
            paint.setStyle(Paint.Style.FILL); paint.setTypeface(typography.chinese(false));paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(dp(10)); c.drawText(clearAll?"清空":"添加",cx,getHeight()-dp(10),paint);
        }
    }
    private class NavItem extends LinearLayout {
        final TextView text; final NavIcon icon;
        NavItem(String title,int kind) {super(MainActivity.this); setOrientation(VERTICAL); setGravity(Gravity.CENTER); setContentDescription("切换到"+title+"页面"); icon=new NavIcon(kind); addView(icon,new LinearLayout.LayoutParams(dp(23),dp(23))); space(this,3); text=label(title,11,MUTED,true); text.setGravity(Gravity.CENTER); addView(text,new LinearLayout.LayoutParams(-2,-2));}
        void setActive(boolean active) {setSelected(active); setBackground(surface(active?0xFFE8EFE6:Color.TRANSPARENT,PILL_RADIUS,0));text.setTextColor(active?GREEN:MUTED); icon.active=active; icon.invalidate();}
    }
    private class NavIcon extends View {
        final int kind; boolean active; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        NavIcon(int kind) {super(MainActivity.this); this.kind=kind;}
        @Override protected void onDraw(Canvas c) {
            c.save(); c.scale(getWidth()/24f,getHeight()/24f); paint.setColor(active?GREEN:MUTED); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.8f); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            if(editorMode==CAMERA_MODE){
                if(kind==0){
                    Path frame=new Path();frame.moveTo(5,6);frame.lineTo(8,6);frame.lineTo(10,3);frame.lineTo(14,3);frame.lineTo(16,6);frame.lineTo(19,6);
                    frame.quadTo(22,6,22,9);frame.lineTo(22,17);frame.quadTo(22,20,19,20);frame.lineTo(5,20);
                    frame.quadTo(2,20,2,17);frame.lineTo(2,9);frame.quadTo(2,6,5,6);frame.close();
                    c.drawPath(frame,paint);c.drawCircle(12,13,4,paint);
                }else if(kind==1){
                    Path layers=new Path();layers.moveTo(2,7);layers.lineTo(12,2);layers.lineTo(22,7);layers.lineTo(12,12);layers.close();
                    for(int i=0;i<2;i++){layers.moveTo(2,12+5*i);layers.lineTo(12,17+5*i);layers.lineTo(22,12+5*i);}
                    c.drawPath(layers,paint);
                }else{
                    paint.setStyle(Paint.Style.FILL);paint.setTextSize(18);paint.setTypeface(typography.latin(false));
                    paint.setTextAlign(Paint.Align.CENTER);c.drawText("Aa",12,18,paint);
                }
            }else if(kind==0) {c.drawRoundRect(3,3,21,21,3,3,paint); c.drawRect(7,7,17,17,paint);}
            else if(kind==1) {c.drawRoundRect(5,2,19,22,2,2,paint); c.drawLine(8,6,16,6,paint); c.drawLine(8,18,16,18,paint);}
            else {c.drawLine(3,6,21,6,paint);c.drawLine(3,12,21,12,paint);c.drawLine(3,18,21,18,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(active?0xFFE8EFE6:Color.WHITE);c.drawCircle(8,6,3,paint);c.drawCircle(16,12,3,paint);c.drawCircle(10,18,3,paint);paint.setStyle(Paint.Style.STROKE);paint.setColor(active?GREEN:MUTED);c.drawCircle(8,6,2.6f,paint);c.drawCircle(16,12,2.6f,paint);c.drawCircle(10,18,2.6f,paint);}
            c.restore();
        }
    }
    private void loadVisibleThumbnails() {
        if(destroyed||photos.isEmpty()||horizontal==null) return;
        int first=Math.max(0,horizontal.getScrollX()/dp(64)-1),last=Math.min(stripPhotos.size(),first+Math.max(2,horizontal.getWidth()/dp(64)+3));
        for(int i=first;i<last;i++) { final String uri=stripPhotos.get(i); if(thumbnails.get(uri)!=null||pendingThumbnails.contains(uri)||failedThumbnails.contains(uri)) continue; pendingThumbnails.add(uri);
            thumbnailWorker.execute(()->{ Bitmap bitmap=null; try {bitmap=FrameRenderer.decode(getContentResolver(),Uri.parse(uri),144);} catch(Exception|OutOfMemoryError ignored) {} final Bitmap loaded=bitmap;
                runOnUiThread(()->{ pendingThumbnails.remove(uri); if(destroyed) {if(loaded!=null) loaded.recycle(); return;} if(loaded!=null) thumbnails.put(uri,loaded); else failedThumbnails.add(uri); for(int n=first;n<Math.min(last,strip.getChildCount());n++) invalidateThumbnail(n); }); });
        }
    }
    private class Thumbnail extends View {
        final String uri; final int number; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Thumbnail(String uri,int number) {super(MainActivity.this); this.uri=uri; this.number=number;}
        @Override protected void onDraw(Canvas c) {
            RectF box=new RectF(dp(3),dp(3),getWidth()-dp(3),getHeight()-dp(3)); Path clip=new Path(); clip.addRoundRect(box,dp(TILE_RADIUS-2),dp(TILE_RADIUS-2),Path.Direction.CW); c.save(); c.clipPath(clip); paint.setColor(0xFFE3E8E0); c.drawRect(box,paint);
            Bitmap bitmap=thumbnails.get(uri); if(bitmap!=null&&!bitmap.isRecycled()) { int side=Math.min(bitmap.getWidth(),bitmap.getHeight()),x=(bitmap.getWidth()-side)/2,y=(bitmap.getHeight()-side)/2; c.drawBitmap(bitmap,new Rect(x,y,x+side,y+side),box,paint); }
            else { paint.setColor(MUTED); paint.setTextSize(dp(16)); paint.setTextAlign(Paint.Align.CENTER); c.drawText(failedThumbnails.contains(uri)?"!":"…",getWidth()/2f,getHeight()/2f+dp(5),paint); }
            c.restore(); if(number==index) {paint.setColor(GREEN); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2)); c.drawRoundRect(new RectF(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1)),dp(TILE_RADIUS),dp(TILE_RADIUS),paint); paint.setStyle(Paint.Style.FILL);}
        }
    }
    private void requestInitialAlbumPermission() {
        int sdk=Build.VERSION.SDK_INT;
        if(sdk>=34&&checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED) return;
        ArrayList<String> requested=new ArrayList<>();
        if(sdk>=33) {
            if(checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)==PackageManager.PERMISSION_GRANTED) return;
            requested.add(Manifest.permission.READ_MEDIA_IMAGES); if(sdk>=34) requested.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        } else {
            if(checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) requested.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            if(sdk<=28&&checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) requested.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        if(requested.isEmpty()||getPreferences(0).getBoolean("albumPermissionPrompted",false)) return;
        getPreferences(0).edit().putBoolean("albumPermissionPrompted",true).apply(); requestPermissions(requested.toArray(new String[0]),103);
    }
    private void choosePhotos() {
        if (busy) return;
        Intent intent;
        if (Build.VERSION.SDK_INT >= 33) {
            intent = new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
            intent.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, MediaStore.getPickImagesMaxLimit());
            try { startActivityForResult(intent,101); return; } catch (ActivityNotFoundException ignored) { }
        }
        intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(intent,101); } catch (ActivityNotFoundException e) { toast("未找到系统图片选择器"); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==104){if(result==RESULT_OK&&data!=null&&!busy)importWatermark(data.getData());return;}
        if(request!=101 || result!=RESULT_OK || data==null || busy) return;
        ArrayList<Uri> incoming=new ArrayList<>();
        if(data.getClipData()!=null) for(int i=0;i<data.getClipData().getItemCount();i++) incoming.add(data.getClipData().getItemAt(i).getUri());
        else if(data.getData()!=null) incoming.add(data.getData());
        int added=0;
        for(Uri uri:incoming) {
            if(uri==null || photos.contains(uri.toString())) continue;
            try { getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (SecurityException ignored) { }
            if(photos.isEmpty()&&editorMode==CAMERA_MODE)photoEdits.put(editKey(uri.toString()),captureEditState());
            photos.add(uri.toString()); added++;
        }
        updateSelection(); loadPreview();
    }
    private void releaseActivePreview(){Bitmap old=previewBitmap;previewBitmap=null;cameraBackdrop=null;previewKey="";if(old!=null&&!old.isRecycled()){boolean retained=false;for(PreviewEntry item:previewCache.snapshot().values())if(item.bitmap==old){retained=true;break;}if(!retained)old.recycle();}}
    private void loadPreview(){
        previewToken++;HashSet<String> wanted=new HashSet<>();for(int at=Math.max(0,index-2);at<Math.min(photos.size(),index+3);at++)wanted.add(photos.get(at));wantedPreviews=wanted;preview.clearFrost();preview.clearShadow();releaseActivePreview();previewMetadata=CameraMetadata.EMPTY;previewPalette=null;switchPhotoState();if(editorMode==CAMERA_MODE)scanCameras();updateCameraInfo();
        for(String key:new ArrayList<>(previewCache.snapshot().keySet()))if(!photos.contains(key))previewCache.remove(key);
        if(photos.isEmpty()){preview.clearPhotoSlide();preview.message="";preview.invalidate();return;}
        String key=photos.get(index);PreviewEntry ready=previewCache.get(key);if(ready!=null&&!ready.bitmap.isRecycled()){previewCacheHits++;installPreview(key,ready);return;}
        preview.message="正在读取照片…";preview.invalidate();requestPreview(key);preloadNeighbors();
    }
    private void requestPreview(String key){
        if(destroyed||previewCache.get(key)!=null)return;
        if(pendingPreviews.contains(key)){prioritizePreview(key);return;}
        pendingPreviews.add(key);
        boolean camera=editorMode==CAMERA_MODE;
        Runnable job=()->{
            PreviewEntry entry=null;
            Bitmap image=null;
            boolean started=wantedPreviews.contains(key);
            if(started){
                try{
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                    Uri uri=Uri.parse(key);
                    image=FrameRenderer.decode(getContentResolver(),uri,1600);
                    Bitmap backdrop=camera?CameraFrame.backdrop(image):null;
                    CameraMetadata metadata=CameraMetadata.read(getContentResolver(),uri);
                    int[] colors=camera?null:PhotoPalette.colors(image);
                    image.prepareToDraw();
                    if(backdrop!=null)backdrop.prepareToDraw();
                    entry=new PreviewEntry(image,backdrop,metadata,colors);
                }catch(Exception|OutOfMemoryError failure){
                    if(image!=null)image.recycle();
                }
            }
            final PreviewEntry ready=entry;
            runOnUiThread(()->{
                pendingPreviews.remove(key);
                previewJobs.remove(key);
                if(destroyed||!photos.contains(key)||(busy&&!photos.get(index).equals(key))){
                    if(ready!=null)ready.bitmap.recycle();
                    return;
                }
                boolean selected=!photos.isEmpty()&&photos.get(index).equals(key);
                if(ready!=null){
                    if((editorMode==CAMERA_MODE)!=(ready.backdrop!=null)){
                        ready.bitmap.recycle();
                        requestPreview(key);
                        return;
                    }
                    previewCache.put(key,ready);
                    if(selected&&!key.equals(previewKey))installPreview(key,ready);
                }else if(selected&&!started){
                    requestPreview(key);
                }else if(selected){
                    preview.message="无法预览此图，请重新选择";
                    preview.clearPhotoSlide();
                    preview.invalidate();
                }
            });
        };
        previewJobs.put(key,job);
        previewWorker.execute(job);
        prioritizePreview(key);
    }
    private void prioritizePreview(String key){if(!photos.isEmpty()&&photos.get(index).equals(key)){Runnable job=previewJobs.get(key);if(job!=null&&previewWorker.getQueue().remove(job))((LinkedBlockingDeque<Runnable>)previewWorker.getQueue()).offerFirst(job);}}
    private void installPreview(String key,PreviewEntry entry){if(!key.equals(previewKey))releaseActivePreview();previewBitmap=entry.bitmap;cameraBackdrop=entry.backdrop;previewKey=key;previewMetadata=entry.metadata;detected(key,entry.metadata);previewPalette=entry.palette;preview.message="";updateRatioThickness();if(editorMode!=CAMERA_MODE)syncModeControls();updateSettings();updateCameraInfo();preview.startPhotoSlide();preview.invalidate();preloadNeighbors();}
    private void preloadNeighbors(){if(destroyed||photos.isEmpty())return;for(int distance=1;distance<=2;distance++)for(int direction:new int[]{1,-1}){int target=index+distance*direction;if(target>=0&&target<photos.size())requestPreview(photos.get(target));}}
    private void showExportSettings() {
        if(busy||watermarkLoading||photos.isEmpty()||(exportDialog!=null&&exportDialog.isShowing()))return;
        if(editorMode==CAMERA_MODE){
            storeCurrentState();
            for(int i=0;i<photos.size();i++)if(CameraFrame.read(stateFor(photos.get(i)))[0]<0){
                if(!cameraIds.containsKey(photos.get(i))){toast("正在识别相机，请稍后再试");return;}
                if(index!=i)select(i);
                toast("请先为第 "+(i+1)+" 张照片选择相机");
                chooseFromPreview();return;
            }
        }
        if(exportSettings.getParent()!=null)((ViewGroup)exportSettings.getParent()).removeView(exportSettings);
        LinearLayout card=vertical();card.setTag("exportCard");card.addView(label("导出设置",22,INK,true));space(card,8);card.addView(label("应用于全部 "+photos.size()+" 张照片",13,MUTED,false));space(card,12);card.addView(exportSettings,new LinearLayout.LayoutParams(-1,-2));space(card,22);
        LinearLayout actions=row();Button back=button("取消",false),confirm=button("确认导出",true);confirm.setTag("export:confirm");confirm.setContentDescription("确认参数并导出 "+photos.size()+" 张照片");actions.addView(back,new LinearLayout.LayoutParams(0,dp(48),1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.leftMargin=dp(10);actions.addView(confirm,lp);card.addView(actions);
        Dialog dialog=openExportDialog(card);
        back.setOnClickListener(v->dialog.dismiss());
        confirm.setOnClickListener(v->{saveSettings();requestExport(confirm);});
        updateSettings();
    }
    private Dialog openExportDialog(LinearLayout card) {
        Dialog dialog=styledDialog(card);
        exportDialog=dialog;
        exportCard=card;
        dialog.setOnDismissListener(d->{
            if(exportDialog==dialog) {
                exportDialog=null;
                exportCard=null;
                progress=null;
            }
        });
        return dialog;
    }
    private void requestExport(Button confirm) {
        if(photos.isEmpty()) return;
        if(Build.VERSION.SDK_INT<29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) {
            confirm.setEnabled(false);
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},102);
            return;
        }
        beginExport();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request!=102||exportDialog==null||!exportDialog.isShowing()) return;
        if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED) {
            beginExport();
        } else {
            View confirm=exportCard.findViewWithTag("export:confirm");
            if(confirm!=null) confirm.setEnabled(true);
            toast("需要相册写入权限才能保存图片");
        }
    }
    private TextView showExportProgress(int count) {
        boolean newDialog=exportDialog==null||!exportDialog.isShowing();
        LinearLayout card=newDialog?vertical():exportCard;
        card.removeAllViews();
        card.addView(label("正在导出",22,INK,true));
        space(card,16);
        TextView status=label("已处理 0 / "+count+" 张",14,MUTED,false);
        card.addView(status);
        space(card,10);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setTag("exportProgress");
        progress.setMax(count);
        progress.setProgressTintList(ColorStateList.valueOf(GREEN));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFE1E8DF));
        progress.setContentDescription(status.getText());
        card.addView(progress,new LinearLayout.LayoutParams(-1,dp(12)));
        space(card,20);
        Button stop=button("停止导出",false);
        card.addView(stop,new LinearLayout.LayoutParams(-1,dp(48)));
        stop.setOnClickListener(v->{
            cancel=true;
            stop.setEnabled(false);
            stop.setText("正在停止");
        });
        Dialog dialog=newDialog?openExportDialog(card):exportDialog;
        dialog.setCancelable(false);
        return status;
    }
    private void beginExport() {
        if(busy||watermarkLoading||photos.isEmpty()) return;
        storeCurrentState();final ArrayList<String> batch=new ArrayList<>(photos);final ArrayList<Bundle> states=new ArrayList<>();for(String uri:batch)states.add(stateFor(uri));final int selectedMode=editorMode,selectedQuality=quality,longest=outputSize;final int[] selectedDimensions=dimensions();
        busy=true;previewCache.evictAll();cancelSizeEstimate();cancel=false;updateSelection();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        TextView status=showExportProgress(batch.size());
        final String prefix="FilmFrame_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.ROOT).format(new Date());
        worker.execute(()->{ int saved=0,failed=0,processed=0; String firstError=""; ArrayList<String> failedPhotos=new ArrayList<>();
            for(int i=0;i<batch.size()&&!cancel;i++) { Bitmap source=null,output=null;
                try {Bundle state=states.get(i);Uri uri=Uri.parse(batch.get(i));source=FrameRenderer.decode(getContentResolver(),uri,Math.max(2160,longest));output=renderEdited(source,uri,state,selectedMode,longest);GalleryWriter.save(getApplicationContext(),output,prefix+String.format(Locale.ROOT,"_%04d.jpg",i+1),selectedQuality); saved++; }
                catch(Exception|OutOfMemoryError e) {failed++; failedPhotos.add(batch.get(i)); if(firstError.isEmpty()) firstError=e.getMessage()==null?"图片无法读取或存储空间不足":e.getMessage();}
                finally {if(source!=null) source.recycle(); if(output!=null) output.recycle();}
                final int done=i+1; processed=done; runOnUiThread(()->{if(!destroyed) {progress.setProgress(done);status.setText("已处理 "+done+" / "+batch.size()+" 张");progress.setContentDescription(status.getText());}});
            }
            if(selectedMode==CAMERA_MODE)bodyExport.release();
            final int ok=saved,bad=failed; final String detail=firstError; final boolean stopped=cancel; final ArrayList<String> remaining=new ArrayList<>(failedPhotos); if(stopped) remaining.addAll(batch.subList(processed,batch.size()));
            runOnUiThread(()->{ if(destroyed) return; busy=false;preloadNeighbors(); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if(stopped) {photos.clear(); photos.addAll(remaining); index=0;} updateSelection(); if(stopped) loadPreview();
                showExportResult(ok,bad,selectedDimensions[0],selectedDimensions[1],selectedQuality,stopped,detail,selectedMode==2||batch.size()>1,longest,()->{photos.clear(); photos.addAll(failedPhotos); index=0; updateSelection(); loadPreview();});
            });
        });
    }
    private void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    private Dialog styledDialog(LinearLayout card) {
        Dialog dialog=new Dialog(this); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        card.setPadding(dp(24),dp(24),dp(24),dp(24)); card.setBackground(background(Color.WHITE,CARD_RADIUS,HAIRLINE));
        ScrollView wrapper=new ScrollView(this); wrapper.setFillViewport(false); wrapper.addView(card);
        dialog.setContentView(wrapper); Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams attributes=window.getAttributes(); attributes.dimAmount=.32f; window.setAttributes(attributes);
        dialog.show(); window.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(40),dp(420)),-2);
        return dialog;
    }
    private void showConfirm(String title,String message,String action,Runnable onAction,String cancelText) {
        LinearLayout card=vertical(); card.addView(label(title,22,INK,true)); space(card,12);
        TextView description=label(message,14,MUTED,false); description.setLineSpacing(dp(3),1); card.addView(description); space(card,24);
        LinearLayout buttons=row(); Button secondary=button(cancelText,false),primary=button(action,true);
        buttons.addView(secondary,new LinearLayout.LayoutParams(0,dp(48),1)); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1); lp.leftMargin=dp(10); buttons.addView(primary,lp); card.addView(buttons);
        Dialog dialog=styledDialog(card); secondary.setOnClickListener(v -> dialog.dismiss()); primary.setOnClickListener(v -> { dialog.dismiss(); onAction.run(); });
    }
    private void showExportResult(int saved,int failed,int width,int height,int quality,boolean stopped,String error,boolean showLongEdge,int longest,Runnable retryFailed) {
        LinearLayout card=exportCard;
        card.removeAllViews();
        LinearLayout top=row(); View mark=new ResultMark(failed==0&&!stopped); top.addView(mark,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView eyebrow=label(stopped?"导出已停止":failed>0?"部分图片未导出":"导出成功",15,GREEN,true);
        LinearLayout.LayoutParams eyebrowLp=new LinearLayout.LayoutParams(-2,-2); eyebrowLp.leftMargin=dp(12); top.addView(eyebrow,eyebrowLp); card.addView(top);
        space(card,22); card.addView(label("已保存 "+saved+" 张照片",25,INK,true)); space(card,8);
        TextView subtitle=label(saved>0?"照片已经收进 FilmFrame 相册":"原图会保留，可返回检查后重试",14,MUTED,false); card.addView(subtitle); space(card,12);
        card.addView(progress,new LinearLayout.LayoutParams(-1,dp(12)));
        space(card,12);
        LinearLayout details=vertical(); details.setPadding(dp(16),dp(14),dp(16),dp(14)); details.setBackground(background(GROUP,INSET_RADIUS,0));
        details.addView(label(showLongEdge?"长边 "+longest+" px  /  JPG":width+" × "+height+"  /  JPG",16,INK,true)); space(details,6);
        details.addView(label("JPG 输出质量 "+quality,12,MUTED,false)); space(details,10);
        details.addView(label("相册  FilmFrame",13,GREEN,true)); card.addView(details);
        if(failed>0||stopped) {
            space(card,14); TextView issue=label(stopped?"列表中保留了未处理和失败的照片，可继续导出。":"失败 "+failed+" 张："+error,12,MUTED,false); issue.setLineSpacing(dp(3),1); card.addView(issue);
        }
        space(card,22); Button done=button("完成",true); card.addView(done,new LinearLayout.LayoutParams(-1,dp(50)));
        Button retry=null;
        if(failed>0&&!stopped) { space(card,8); retry=button("仅保留失败项",false); card.addView(retry,new LinearLayout.LayoutParams(-1,dp(46))); }
        Dialog dialog=exportDialog; done.setOnClickListener(v -> dialog.dismiss());
        if(retry!=null) retry.setOnClickListener(v -> { dialog.dismiss(); retryFailed.run(); });
    }
    private class ResultMark extends View {
        final boolean success; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ResultMark(boolean success) { super(MainActivity.this); this.success=success; }
        @Override protected void onDraw(Canvas c) {
            float cx=getWidth()/2f,cy=getHeight()/2f; paint.setStyle(Paint.Style.FILL); paint.setColor(0xFFE1EBDF); c.drawCircle(cx,cy,Math.min(cx,cy),paint);
            paint.setColor(GREEN); paint.setStrokeWidth(dp(2.5f)); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); paint.setStyle(Paint.Style.STROKE);
            if(success) { Path check=new Path(); check.moveTo(cx-dp(9),cy); check.lineTo(cx-dp(2),cy+dp(7)); check.lineTo(cx+dp(10),cy-dp(7)); c.drawPath(check,paint); }
            else { c.drawLine(cx,cy-dp(9),cx,cy+dp(2),paint); c.drawPoint(cx,cy+dp(9),paint); }
        }
    }
    @Override public void onBackPressed() {
        if(watermarkLoading)return;
        if(busy) showConfirm("停止批量导出？","已保存的图片会保留。","停止",()->{cancel=true; export.setEnabled(false); export.setContentDescription("正在停止导出");},"继续导出");
        else if(homeVisible)super.onBackPressed();else if(panelExpanded)collapsePanel();else showHome();
    }
    @Override protected void onSaveInstanceState(Bundle state) { state.putInt("batchOutputSize",outputSize);state.putInt("batchQuality",quality);state.putBoolean("home",homeVisible);state.putInt("editorMode",editorMode);state.putStringArrayList("photos",photos); state.putInt("index",index); state.putInt("page",currentPage); saveSettings();Bundle edits=new Bundle();for(Map.Entry<String,Bundle> entry:photoEdits.entrySet())edits.putBundle(entry.getKey(),entry.getValue());state.putBundle("photoEdits",edits); super.onSaveInstanceState(state); }
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_RUNNING_LOW){previewCache.evictAll();thumbnails.evictAll();}}
    @Override protected void onDestroy() { destroyed=true;closeModelMenu();if(syncNotice!=null)syncNotice.dismiss();if(exportDialog!=null)exportDialog.dismiss();if(home!=null)home.release();if(watermarkImage!=null){watermarkImage.recycle();watermarkImage=null;}mainHandler.removeCallbacks(finishIntro);cancelSizeEstimate(); cancel=true; previewToken++; worker.execute(bodyExport::release);worker.shutdown();previewWorker.shutdownNow(); thumbnailWorker.shutdownNow(); thumbnails.evictAll(); preview.clearPhotoSlide();preview.clearFrost();preview.clearShadow(); releaseActivePreview();previewCache.evictAll();super.onDestroy(); }
    private class Preview extends View {
        final RectF choice=new RectF();
        private void drawChoice(Canvas c,int[] d,float scale){
            boolean vertical=CameraFrame.portrait(previewBitmap);
            float side=(vertical?d[1]:d[0])*scale;
            float x=getWidth()/2f+(vertical?side/3-d[0]*scale/2:0);
            float y=getHeight()/2f+(vertical?0:side/3-d[1]*scale/2);
            float u=Math.min(dp(1),side/(vertical?186f:128f));
            choice.set(x-56*u,y-18*u,x+56*u,y+18*u);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xEDFFFFFF);
            c.drawRoundRect(choice,18*u,18*u,p);
            c.save();c.translate(x,y);c.scale(u,u);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.55f);p.setColor(GREEN);
            c.drawRoundRect(-39,-6,-21,7,3,3,p);c.drawCircle(-30,.5f,3.7f,p);
            c.drawLine(-34,-8,-26,-8,p);
            p.setStyle(Paint.Style.FILL);p.setTextSize(14);p.setTypeface(typography.chinese(true));
            c.drawText("选择相机",-13,5,p);c.restore();
        }
        String message=""; Bitmap frosted; int frostedRatio=-1,frostedWidth,frostedHeight,frostedBlur=-1; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        PhotoShadow.Layer shadowLayer;String shadowKey="";
        float touchX,touchY;boolean swiping;
        Preview() {super(MainActivity.this);setClickable(true);}
        @Override public boolean onTouchEvent(MotionEvent event){if(busy||watermarkLoading)return true;switch(event.getActionMasked()){case MotionEvent.ACTION_DOWN:touchX=event.getX();touchY=event.getY();swiping=false;return true;case MotionEvent.ACTION_MOVE:if(Math.abs(event.getX()-touchX)>dp(8)&&Math.abs(event.getX()-touchX)>Math.abs(event.getY()-touchY)*1.5f){swiping=true;getParent().requestDisallowInterceptTouchEvent(true);}return true;case MotionEvent.ACTION_UP:float dx=event.getX()-touchX,dy=event.getY()-touchY;if(Math.abs(dx)>=dp(48)&&Math.abs(dx)>Math.abs(dy)*1.5f)select(index+(dx<0?1:-1));else if(!swiping&&choice.contains(touchX,touchY)&&choice.contains(event.getX(),event.getY()))performClick();getParent().requestDisallowInterceptTouchEvent(false);return true;case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);return true;}return true;}
        @Override public boolean performClick(){super.performClick();if(previewBitmap!=null)chooseFromPreview();return true;}
        void clearFrost() {if(frosted!=null){frosted.recycle();frosted=null;}frostedRatio=-1;}
        void clearShadow(){if(shadowLayer!=null){shadowLayer.recycle();shadowLayer=null;}shadowKey="";}
        Bitmap slideSnapshot,slideIncoming;android.animation.ValueAnimator photoAnimation;float photoFraction;int photoDirection;
        void clearPhotoSlide(){if(photoAnimation!=null){photoAnimation.removeAllListeners();photoAnimation.cancel();photoAnimation=null;}if(slideSnapshot!=null){slideSnapshot.recycle();slideSnapshot=null;}if(slideIncoming!=null){slideIncoming.recycle();slideIncoming=null;}invalidate();}
        void captureSlide(int direction){if((previewBitmap==null&&slideSnapshot==null)||getWidth()<1||getHeight()<1||!android.animation.ValueAnimator.areAnimatorsEnabled()){clearPhotoSlide();return;}Bitmap captured=null;try{captured=Bitmap.createBitmap(getWidth(),getHeight(),Bitmap.Config.ARGB_8888);onDraw(new Canvas(captured));clearPhotoSlide();slideSnapshot=captured;photoDirection=direction;photoFraction=0;}catch(OutOfMemoryError e){if(captured!=null)captured.recycle();clearPhotoSlide();}}
        void startPhotoSlide(){if(slideSnapshot==null)return;if(previewBitmap==null||!android.animation.ValueAnimator.areAnimatorsEnabled()){clearPhotoSlide();return;}try{if(editorMode!=CAMERA_MODE){slideIncoming=Bitmap.createBitmap(getWidth(),getHeight(),Bitmap.Config.ARGB_8888);drawContent(new Canvas(slideIncoming));}}catch(OutOfMemoryError e){clearPhotoSlide();return;}photoAnimation=android.animation.ValueAnimator.ofFloat(0,1);photoAnimation.setDuration(220);photoAnimation.setInterpolator(new android.view.animation.PathInterpolator(.22f,.68f,0f,1f));photoAnimation.addUpdateListener(value->{photoFraction=(Float)value.getAnimatedValue();invalidate();});photoAnimation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator animator){clearPhotoSlide();}});photoAnimation.start();}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);if(w!=oldw||h!=oldh)clearPhotoSlide();}
        @Override protected void onDraw(Canvas c){if(slideSnapshot==null){drawContent(c);return;}c.drawColor(BG);int save=c.save();c.clipRect(0,0,getWidth(),getHeight());c.drawBitmap(slideSnapshot,-photoDirection*getWidth()*photoFraction,0,paint);float incomingX=photoDirection*getWidth()*(1-photoFraction);
            if(slideIncoming!=null)c.drawBitmap(slideIncoming,incomingX,0,paint);
            else if(editorMode==CAMERA_MODE&&photoAnimation!=null){
                c.translate(incomingX,0);
                c.clipRect(0,0,getWidth(),getHeight());
                drawContent(c);
            }
            c.restoreToCount(save);}
        private void drawContent(Canvas c) {
            choice.setEmpty();c.drawColor(BG); if(getHeight()<1) return;
            if(editorMode==CAMERA_MODE){
                if(previewBitmap==null||bodyPreview==null){
                    paint.setTextSize(dp(13));paint.setTypeface(typography.chinese(false));paint.setTextAlign(Paint.Align.CENTER);paint.setColor(MUTED);
                    c.drawText(bodyFailed?"机身加载失败":previewBitmap!=null?"正在加载机身…":message.isEmpty()?"点下方＋添加照片":message,getWidth()/2f,getHeight()/2f+dp(4),paint);return;
                }
                int[] d=dimensions();
                float s=Math.min(Math.max(1,getWidth()-dp(32))/(float)d[0],Math.max(1,getHeight()-dp(12))/(float)d[1]);
                int save=c.save();c.translate((getWidth()-d[0]*s)/2,(getHeight()-d[1]*s)/2);c.scale(s,s);
                c.clipRect(0,0,d[0],d[1]);
                CameraFrame.draw(c,bodyPreview,previewBitmap,bodyValues,d[0],d[1],cameraBackdrop,CameraFrame.caption(previewMetadata,customCamera,bodyValues));
                c.restoreToCount(save);if(bodyValues[0]<0)drawChoice(c,d,s);return;
            }
            if(editorMode==2){
                if(previewBitmap!=null){ColorWatermarkRenderer.Frame frame=ColorWatermarkRenderer.geometry(previewBitmap.getWidth(),previewBitmap.getHeight(),outputSize);float scale=Math.min(Math.max(1,getWidth()-dp(32))/(float)frame.width,Math.max(1,getHeight()-dp(12))/(float)frame.height);int save=c.save();c.translate((getWidth()-frame.width*scale)/2,(getHeight()-frame.height*scale)/2);c.scale(scale,scale);c.clipRect(0,0,frame.width,frame.height);ColorWatermarkRenderer.draw(c,previewBitmap,frame,colorSpec(),resolvedMetadata(previewMetadata),previewPalette==null?new int[]{Color.LTGRAY}:previewPalette,typography);c.restoreToCount(save);}
                else{paint.setColor(MUTED);paint.setTypeface(typography.chinese(false));paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(13));c.drawText(message.isEmpty()?"点下方＋添加照片":message,getWidth()/2f,getHeight()/2f+dp(4),paint);}return;
            }

            int[] d=dimensions(); float availableW=Math.max(1,getWidth()-dp(32)),availableH=Math.max(1,getHeight()-dp(12)); float scale=Math.min(availableW/d[0],availableH/d[1]),w=d[0]*scale,h=d[1]*scale,x=(getWidth()-w)/2,y=(getHeight()-h)/2;
            paint.setColor(effectiveBackground()==1?Color.BLACK:Color.WHITE);paint.setShadowLayer(dp(8),0,dp(3),0x16000000);c.drawRect(x,y,x+w,y+h,paint);paint.clearShadowLayer();
            if(previewBitmap!=null) {
                if(effectiveBackground()==2&&(frosted==null||frostedWidth!=d[0]||frostedHeight!=d[1]||frostedBlur!=frostBlur)){clearFrost();frosted=FrostedBackground.create(previewBitmap,d[0],d[1],frostBlur);frostedRatio=canvasRatio;frostedWidth=d[0];frostedHeight=d[1];frostedBlur=frostBlur;}
                PhotoShadow.Spec shadow=shadowSpec();FrameGeometry g=frameGeometry(previewBitmap,outputSize,editorMode,marginTenths/10.0,verticalMarginTenths/10.0,(editorMode==1||ratioLocked)?canvasRatio:-1,effectiveBorderPercent(),shadow,watermarkSpec());String key=g.left+":"+g.top+":"+g.width+":"+g.height+":"+g.border+":"+g.canvasWidth+":"+g.canvasHeight+":"+shadow.sizePercent+":"+shadow.angle+":"+cornerTenths;
                if(!shadow.visible())clearShadow();else if(!key.equals(shadowKey)){clearShadow();shadowLayer=PhotoShadow.create(g,shadow,cornerTenths/10.0);shadowKey=key;}
                c.save(); c.translate(x,y); c.scale(scale,scale); c.clipRect(0,0,d[0],d[1]); FrameRenderer.draw(c,previewBitmap,g,effectiveBackground(),frosted,Color.BLACK,shadowLayer,cornerTenths/10.0,frostBlur);drawWatermark(c,g,editorMode,watermarkSpec(),watermarkImage,watermarkX,watermarkY); c.restore();
            }
            else {paint.setColor(MUTED);paint.setTypeface(typography.chinese(false)); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(dp(13)); c.drawText(message.isEmpty()?(w<dp(150)?"添加照片":"点下方＋添加照片"):message,getWidth()/2f,getHeight()/2f+dp(4),paint);}
        }
    }
}

