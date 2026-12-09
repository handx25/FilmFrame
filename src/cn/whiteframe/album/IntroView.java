package cn.whiteframe.album;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Short brand reveal; no network, artificial loading, or separate activity. */
public final class IntroView extends View {
    public static final long DURATION_MS=1000;
    private final long start=SystemClock.uptimeMillis();
    private final AppTypography typography;
    private final String version;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    public IntroView(Context context,AppTypography typography,String version) {
        super(context);this.typography=typography;this.version=version;
        setTag("intro");setClickable(true);setFocusable(true);setContentDescription("FilmFrame，版本 "+version);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    private float dp(float value) {return value*getResources().getDisplayMetrics().density;}
    @Override protected void onDraw(Canvas canvas) {
        long elapsed=Math.max(0,SystemClock.uptimeMillis()-start);
        float enter=Math.min(1,elapsed/180f),ease=1-(float)Math.pow(1-enter,3);
        float exit=elapsed<=800?1:Math.max(0,(DURATION_MS-elapsed)/200f);
        paint.setColor(0xFFF5F5F0);paint.setAlpha(Math.round(255*exit));canvas.drawRect(0,0,getWidth(),getHeight(),paint);
        float cx=getWidth()/2f,cy=getHeight()*.40f,scale=.96f+.04f*ease;
        canvas.save();canvas.translate(0,dp(7)*(1-ease));canvas.scale(scale,scale,cx,cy);
        paint.setTypeface(typography.latin(true));paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(34));paint.setColor(0xFF246950);paint.setAlpha(Math.round(255*ease*exit));
        Paint.FontMetrics metrics=paint.getFontMetrics();float baseline=cy-(metrics.ascent+metrics.descent)/2;
        canvas.drawText("FilmFrame",cx,baseline,paint);
        canvas.restore();
        paint.setTypeface(typography.latin(false));paint.setTextSize(dp(13));paint.setColor(0xFF707871);paint.setAlpha(Math.round(255*ease*exit));
        metrics=paint.getFontMetrics();canvas.drawText("v"+version,cx,getHeight()*.75f-(metrics.ascent+metrics.descent)/2,paint);
        if(elapsed<DURATION_MS)postInvalidateOnAnimation();
    }
}
