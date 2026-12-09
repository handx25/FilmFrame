package cn.whiteframe.album;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** The three top-level editing destinations, using the existing cream/green palette. */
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
        TextView version=label("v1.10.14",11,0xFF90968F,false);
        version.setTag("home:version");
        LinearLayout.LayoutParams versionLp=new LinearLayout.LayoutParams(-2,-2);
        versionLp.bottomMargin=dp(2);
        heading.addView(version,versionLp);
        column.addView(heading,new LinearLayout.LayoutParams(-1,-2));

        String[] names={"简约边框","胶片边框","色卡边框"};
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
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color,boolean bold){TextView view=new AppTypography.Label(getContext(),fonts,bold);view.setText(text);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);view.setLetterSpacing(-.025f);return view;}
    private GradientDrawable background(){GradientDrawable drawable=new GradientDrawable();drawable.setColor(Color.WHITE);drawable.setCornerRadius(dp(34));drawable.setStroke(dp(1),0xFFE7E9E1);return drawable;}
    private class Chevron extends View {final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);Chevron(Context c){super(c);}@Override protected void onDraw(Canvas canvas){paint.setColor(GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();path.moveTo(getWidth()*.35f,getHeight()*.25f);path.lineTo(getWidth()*.65f,getHeight()*.5f);path.lineTo(getWidth()*.35f,getHeight()*.75f);canvas.drawPath(path,paint);}}
    private class SampleView extends View {
        final int mode;SampleView(Context context,int mode){super(context);this.mode=mode;}
        @Override protected void onDraw(Canvas canvas){
            int save=canvas.save();Path clip=new Path();clip.addRoundRect(new RectF(0,0,getWidth(),getHeight()),dp(23),dp(23),Path.Direction.CW);canvas.clipPath(clip);canvas.drawColor(0xFFEBEEE6);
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
