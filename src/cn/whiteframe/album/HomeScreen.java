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
    private final LinearLayout[] cards=new LinearLayout[4];
    private static final int BG=0xFFF5F5F0,INK=0xFF1D2821,GREEN=0xFF246950;
    public HomeScreen(Context context,AppTypography fonts,Selection selection){
        super(context);
        this.fonts=fonts;

        setTag("home");
        setBackgroundColor(BG);

        LinearLayout heading=new LinearLayout(context);
        heading.setGravity(Gravity.BOTTOM);
        heading.addView(label("FilmFrame",28,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView version=label("v1.11.2",11,0xFF90968F,false);
        version.setTag("home:version");
        LinearLayout.LayoutParams versionLp=new LinearLayout.LayoutParams(-2,-2);
        versionLp.bottomMargin=dp(2);
        heading.addView(version,versionLp);
        addView(heading,new FrameLayout.LayoutParams(-1,-2));

        String[] names={"简约边框","胶片边框","色卡边框","相机边框"};
        for(int i=0;i<names.length;i++) {
            final int mode=i;
            LinearLayout card=new LinearLayout(context);
            cards[i]=card;
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14246950),background(),background()));
            card.setClipToOutline(true);
            card.setTag("home:"+i);
            card.setContentDescription("进入"+names[i]+"编辑");
            card.setFocusable(true);
            card.setOnClickListener(v->selection.open(mode));
            ImageView icon=new ImageView(context);
            try(java.io.InputStream stream=context.getAssets().open("home-"+i+".png")){
                icon.setImageBitmap(BitmapFactory.decodeStream(stream));
            }catch(java.io.IOException error){throw new IllegalStateException(error);}
            card.addView(icon,new LinearLayout.LayoutParams(0,0));
            TextView title=label(names[i],18,INK,true);
            title.setGravity(Gravity.CENTER);
            title.setSingleLine(true);
            title.setAutoSizeTextTypeUniformWithConfiguration(10,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            card.addView(title,new LinearLayout.LayoutParams(0,-1,1));
            card.addView(new Chevron(context),new LinearLayout.LayoutParams(dp(14),dp(18)));
            addView(card,new FrameLayout.LayoutParams(-1,-2));
        }
    }
    @Override protected void onMeasure(int width,int height){
        int w=MeasureSpec.getSize(width)-getPaddingLeft()-getPaddingRight();
        int h=MeasureSpec.getSize(height)-getPaddingTop()-getPaddingBottom();
        int cols=w>h&&w>=dp(480)?2:1,rows=4/cols;
        int gap=h<dp(560)?dp(8):dp(16);
        int side=w<dp(320)?dp(10):dp(20);
        View heading=getChildAt(0);
        FrameLayout.LayoutParams header=(FrameLayout.LayoutParams)heading.getLayoutParams();
        header.leftMargin=header.rightMargin=side;
        header.topMargin=h<dp(460)?dp(4):dp(16);
        measureChildWithMargins(heading,width,0,height,0);
        int top=header.topMargin+heading.getMeasuredHeight();
        int space=Math.max(0,h-top);
        int rowLimit=Math.max(1,(space-gap*(rows+1))/rows);
        int cardWidth=Math.max(1,Math.min(dp(440),Math.min((w-2*side-gap*(cols-1))/cols,4*Math.max(dp(48),rowLimit-dp(10)))));
        int icon=Math.round(cardWidth/4f);
        int pad=Math.max(0,Math.min(dp(18),(rowLimit-icon)/2));
        int cardHeight=icon+2*pad;
        int left=(w-cols*cardWidth-(cols-1)*gap)/2;
        int first=top+Math.max(0,(space-rows*cardHeight-(rows-1)*gap)/2);
        for(int i=0;i<cards.length;i++){
            LinearLayout card=cards[i];
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)card.getLayoutParams();
            lp.width=cardWidth;lp.height=cardHeight;
            lp.leftMargin=left+i%cols*(cardWidth+gap);
            lp.topMargin=first+i/cols*(cardHeight+gap);
            card.setPadding(pad,pad,Math.max(dp(10),pad),pad);
            ViewGroup.LayoutParams image=card.getChildAt(0).getLayoutParams();
            image.width=image.height=icon;
        }
        super.onMeasure(width,height);
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color,boolean bold){TextView view=new AppTypography.Label(getContext(),fonts,bold);view.setText(text);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);view.setLetterSpacing(-.025f);return view;}
    private GradientDrawable background(){GradientDrawable drawable=new GradientDrawable();drawable.setColor(Color.WHITE);drawable.setCornerRadius(dp(32));drawable.setStroke(dp(1),0xFFE7E9E1);return drawable;}
    private class Chevron extends View {final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);Chevron(Context c){super(c);}@Override protected void onDraw(Canvas canvas){paint.setColor(GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();path.moveTo(getWidth()*.35f,getHeight()*.25f);path.lineTo(getWidth()*.65f,getHeight()*.5f);path.lineTo(getWidth()*.35f,getHeight()*.75f);canvas.drawPath(path,paint);}}
    public void release(){for(LinearLayout card:cards)((ImageView)card.getChildAt(0)).setImageDrawable(null);}
}
