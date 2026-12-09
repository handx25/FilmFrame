package cn.whiteframe.album;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;

/** Flat sliding switch with click, drag, keyboard and checkable accessibility. */
public final class MinimalSwitch extends CompoundButton {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float position,downX,downY,downPosition;
    private boolean dragging;
    private ValueAnimator animator;
    public MinimalSwitch(Context context){super(context);setButtonDrawable(null);setBackground(null);setPadding(0,0,0,0);setMinWidth(0);setMinHeight(0);setElevation(0);setStateListAnimator(null);setFocusable(true);setClickable(true);}
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
    private void stopAnimation(){if(animator!=null){animator.cancel();animator=null;}}
    private void moveTo(float target){
        stopAnimation();
        if(!isAttachedToWindow()||!isLaidOut()||!ValueAnimator.areAnimatorsEnabled()){position=target;invalidate();return;}
        animator=ValueAnimator.ofFloat(position,target);animator.setDuration(160);animator.setInterpolator(new DecelerateInterpolator());animator.addUpdateListener(value->{position=(Float)value.getAnimatedValue();invalidate();});animator.start();
    }
    @Override public void setChecked(boolean checked){if(checked==isChecked())return;super.setChecked(checked);moveTo(isChecked()?1:0);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){setMeasuredDimension(resolveSize(Math.round(dp(52)),widthSpec),resolveSize(Math.round(dp(32)),heightSpec));}
    @Override protected void onDraw(Canvas canvas){
        float width=Math.min(dp(48),getWidth()-dp(4)),height=Math.min(dp(28),getHeight()-dp(4)),left=(getWidth()-width)/2,top=(getHeight()-height)/2;
        int off=0xFFE6E9E1,on=0xFF246950;int red=Math.round(android.graphics.Color.red(off)+(android.graphics.Color.red(on)-android.graphics.Color.red(off))*position),green=Math.round(android.graphics.Color.green(off)+(android.graphics.Color.green(on)-android.graphics.Color.green(off))*position),blue=Math.round(android.graphics.Color.blue(off)+(android.graphics.Color.blue(on)-android.graphics.Color.blue(off))*position);
        paint.setStyle(Paint.Style.FILL);paint.setColor(android.graphics.Color.rgb(red,green,blue));paint.setAlpha(isEnabled()?255:100);canvas.drawRoundRect(left,top,left+width,top+height,height/2,height/2,paint);
        float radius=Math.max(1,height/2-dp(2)),cx=left+height/2+(width-height)*position,cy=getHeight()/2f;paint.setColor(android.graphics.Color.WHITE);paint.setAlpha(isEnabled()?255:160);canvas.drawCircle(cx,cy,radius,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(.5f));paint.setColor(0x18000000);canvas.drawCircle(cx,cy,radius,paint);paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(!isEnabled())return false;
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:downX=event.getX();downY=event.getY();downPosition=position;dragging=false;break;
            case MotionEvent.ACTION_MOVE:
                float dx=event.getX()-downX;
                if(!dragging&&Math.abs(dx)>ViewConfiguration.get(getContext()).getScaledTouchSlop()&&Math.abs(dx)>Math.abs(event.getY()-downY)){dragging=true;stopAnimation();setPressed(false);getParent().requestDisallowInterceptTouchEvent(true);}
                if(dragging){position=Math.max(0,Math.min(1,downPosition+dx/dp(20)));invalidate();return true;}break;
            case MotionEvent.ACTION_UP:
                if(dragging){dragging=false;getParent().requestDisallowInterceptTouchEvent(false);boolean checked=position>=.5f;if(checked==isChecked())moveTo(checked?1:0);else setChecked(checked);setPressed(false);return true;}break;
            case MotionEvent.ACTION_CANCEL:
                if(dragging){dragging=false;getParent().requestDisallowInterceptTouchEvent(false);moveTo(isChecked()?1:0);setPressed(false);return true;}break;
        }
        return super.onTouchEvent(event);
    }
    @Override public CharSequence getAccessibilityClassName(){return "android.widget.Switch";}
    @Override protected void onDetachedFromWindow(){stopAnimation();position=isChecked()?1:0;super.onDetachedFromWindow();}
}
