package cn.whiteframe.album;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Sliding settings pages. Repeated taps cancel cleanly into the newest target. */
public final class SlidingPages extends FrameLayout {
    public static final long DURATION_MS=220;
    private int selected=-1,generation;
    private ValueAnimator animation;
    private boolean transitioning;
    public SlidingPages(Context context){super(context);setClipChildren(true);setClipToPadding(true);}
    public boolean isTransitioning(){return transitioning;}
    private void cancelAnimation(){generation++;if(animation!=null){animation.cancel();animation=null;}transitioning=false;}
    private void settle(){for(int i=0;i<getChildCount();i++){View page=getChildAt(i);page.setTranslationX(0);page.setVisibility(i==selected?VISIBLE:GONE);}}
    public void showImmediate(int target){cancelAnimation();selected=target;settle();}
    public void showPage(int target){
        if(target==selected)return;
        final int previous=selected;cancelAnimation();selected=target;settle();
        if(previous<0||getWidth()==0||!ValueAnimator.areAnimatorsEnabled())return;
        final View outgoing=getChildAt(previous),incoming=getChildAt(target);
        final float distance=(target>previous?1:-1)*getWidth();final int token=generation;
        outgoing.setVisibility(VISIBLE);incoming.setVisibility(VISIBLE);incoming.setTranslationX(distance);transitioning=true;
        animation=ValueAnimator.ofFloat(0,1);animation.setDuration(DURATION_MS);animation.setInterpolator(new DecelerateInterpolator(1.5f));
        animation.addUpdateListener(value->{float fraction=(Float)value.getAnimatedValue();outgoing.setTranslationX(-distance*fraction);incoming.setTranslationX(distance*(1-fraction));});
        animation.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator ignored){if(token==generation){animation=null;transitioning=false;settle();}}});
        animation.start();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){return transitioning||super.onInterceptTouchEvent(event);}
    @Override public boolean onTouchEvent(MotionEvent event){return transitioning||super.onTouchEvent(event);}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);if(transitioning&&w!=oldw){cancelAnimation();settle();}}
    @Override protected void onDetachedFromWindow(){cancelAnimation();settle();super.onDetachedFromWindow();}
}
