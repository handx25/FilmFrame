package cn.whiteframe.album;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** The four top-level editing destinations, using the existing cream/green palette. */
public final class HomeScreen extends FrameLayout {
    public interface Selection {void open(int mode);}
    private final AppTypography fonts;
    private final Bitmap sample;
    private static final int BG=0xFFF5F5F0,INK=0xFF1D2821,GREEN=0xFF246950;
    public HomeScreen(Context context,AppTypography fonts,Selection selection){
        super(context);
        this.fonts=fonts;
        sample=sample();
        setTag("home");
        setBackgroundColor(BG);

        LinearLayout column=new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20),dp(16),dp(20),dp(14));
        addView(column,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout heading=new LinearLayout(context);
        heading.setGravity(Gravity.BOTTOM);
        heading.addView(label("FilmFrame",28,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView version=label("v1.11.1",11,0xFF90968F,false);
        version.setTag("home:version");
        LinearLayout.LayoutParams versionLp=new LinearLayout.LayoutParams(-2,-2);
        versionLp.bottomMargin=dp(2);
        heading.addView(version,versionLp);
        column.addView(heading,new LinearLayout.LayoutParams(-1,-2));

        String[] names={"简约边框","胶片边框","色卡边框","相机边框"};
        for(int i=0;i<names.length;i++) {
            final int mode=i;
            LinearLayout card=new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10),dp(8),dp(10),dp(8));
            card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14246950),background(),background()));
            card.setClipToOutline(true);
            card.setTag("home:"+i);
            card.setContentDescription("进入"+names[i]+"编辑");
            card.setFocusable(true);
            card.setOnClickListener(v->selection.open(mode));
            card.addView(new SampleView(context,i),new LinearLayout.LayoutParams(-1,0,1));

            LinearLayout titleRow=new LinearLayout(context);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.setPadding(dp(10),dp(8),dp(8),0);
            titleRow.addView(label(names[i],16,INK,true),new LinearLayout.LayoutParams(0,-2,1));
            titleRow.addView(new Chevron(context),new LinearLayout.LayoutParams(dp(14),dp(18)));
            card.addView(titleRow,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);
            lp.topMargin=dp(i==0?12:8);
            column.addView(card,lp);
        }
    }
    @Override protected void onMeasure(int width,int height){
        int available=MeasureSpec.getSize(height)-getPaddingTop()-getPaddingBottom();
        boolean shortScreen=available<dp(460);
        LinearLayout col=(LinearLayout)getChildAt(0);
        int pad=dp(shortScreen?4:16);
        if(col.getPaddingTop()!=pad){
            col.setPadding(dp(20),pad,dp(20),dp(shortScreen?4:14));
            for(int i=1;i<col.getChildCount();i++){
                ViewGroup card=(ViewGroup)col.getChildAt(i);
                int gap=dp(shortScreen?2:8);
                card.setPadding(dp(10),gap,dp(10),gap);
                card.getChildAt(1).setPadding(dp(10),gap,dp(8),0);
                ((LinearLayout.LayoutParams)card.getLayoutParams()).topMargin=dp(shortScreen?3:i==1?12:8);
            }
        }
        super.onMeasure(width,height);
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color,boolean bold){TextView view=new AppTypography.Label(getContext(),fonts,bold);view.setText(text);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);view.setLetterSpacing(-.025f);return view;}
    private GradientDrawable background(){GradientDrawable drawable=new GradientDrawable();drawable.setColor(Color.WHITE);drawable.setCornerRadius(dp(34));drawable.setStroke(dp(1),0xFFE7E9E1);return drawable;}
    private class Chevron extends View {final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);Chevron(Context c){super(c);}@Override protected void onDraw(Canvas canvas){paint.setColor(GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();path.moveTo(getWidth()*.35f,getHeight()*.25f);path.lineTo(getWidth()*.65f,getHeight()*.5f);path.lineTo(getWidth()*.35f,getHeight()*.75f);canvas.drawPath(path,paint);}}
    private class SampleView extends View {
        final int mode;SampleView(Context context,int mode){super(context);this.mode=mode;}
        @Override protected void onDraw(Canvas canvas){
            int save=canvas.save();Path clip=new Path();clip.addRoundRect(new RectF(0,0,getWidth(),getHeight()),dp(23),dp(23),Path.Direction.CW);canvas.clipPath(clip);canvas.drawColor(0xFFEBEEE6);
            if(mode==3){
                float zoom=Math.min((getWidth()-dp(12))/600f,(getHeight()-dp(6))/360f);
                if(zoom>0){
                    canvas.translate((getWidth()-600*zoom)/2,(getHeight()-360*zoom)/2);
                    canvas.scale(zoom,zoom);
                    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
                    p.setColor(0xFF244B3B);
                    canvas.drawRoundRect(10,70,590,350,36,36,p);
                    Path top=new Path();top.moveTo(161,78);top.lineTo(194,10);top.lineTo(374,10);top.lineTo(407,78);top.close();
                    canvas.drawPath(top,p);canvas.drawRoundRect(475,46,550,88,11,11,p);
                    p.setColor(0xFFEBEEE6);canvas.drawRoundRect(227,30,341,69,8,8,p);
                    canvas.drawRoundRect(88,104,436,334,9,9,p);
                    canvas.drawBitmap(sample,null,new Rect(93,109,431,329),p);
                    canvas.drawCircle(510,170,15,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(7);
                    canvas.drawCircle(510,253,31,p);
                }
                canvas.restoreToCount(save);return;
            }
            int width=720,height=540;FilmFrameRenderer.Frame film=FilmFrameRenderer.geometry(sample.getWidth(),sample.getHeight(),720);if(mode==1){width=720;height=720;}ColorWatermarkRenderer.Frame color=ColorWatermarkRenderer.geometry(600,400,720);if(mode==2){width=color.width;height=color.height;}
            float scale=Math.min((getWidth()-dp(12))/(float)width,(getHeight()-dp(8))/(float)height);if(scale<=0){canvas.restoreToCount(save);return;}canvas.translate((getWidth()-width*scale)/2,(getHeight()-height*scale)/2);canvas.scale(scale,scale);canvas.clipRect(0,0,width,height);
            if(mode==2)ColorWatermarkRenderer.draw(canvas,sample,color,new ColorWatermarkRenderer.Spec("Nature's poetry",true,true),CameraMetadata.EMPTY,PhotoPalette.colors(sample),fonts);else if(mode==1)FrameRenderer.draw(canvas,sample,new FrameGeometry(600,400,6.0,.45,720,720),0,null);else FrameRenderer.draw(canvas,sample,new FrameGeometry(600,400,6.0,.45,width,height),0,null);
            canvas.restoreToCount(save);
        }
    }
    private static Bitmap sample(){
        Bitmap bitmap=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0,0,0,400,new int[]{0xFF849F9A,0xFFDCE2CA},null,Shader.TileMode.CLAMP));canvas.drawPaint(paint);paint.setShader(null);paint.setColor(0xFFF1E9CE);canvas.drawCircle(438,92,38,paint);
        paint.setColor(0xFF4D7160);Path hills=new Path();hills.moveTo(0,310);hills.lineTo(190,142);hills.lineTo(340,295);hills.lineTo(530,168);hills.lineTo(600,245);hills.lineTo(600,400);hills.lineTo(0,400);hills.close();canvas.drawPath(hills,paint);
        paint.setColor(0xFF2B5140);Path foreground=new Path();foreground.moveTo(0,345);foreground.cubicTo(180,240,400,410,600,275);foreground.lineTo(600,400);foreground.lineTo(0,400);foreground.close();canvas.drawPath(foreground,paint);return bitmap;
    }
    public void release(){if(!sample.isRecycled())sample.recycle();}
}
