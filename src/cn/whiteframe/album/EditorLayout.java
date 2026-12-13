package cn.whiteframe.album;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Keeps the photo area near 50% while reserving room for the complete editor. */
public final class EditorLayout extends LinearLayout {
    private View photoArea;
    private boolean filmMode,collapsed;
    public void setCollapsed(boolean value){collapsed=value;requestLayout();}
    public void setFilmMode(boolean film){filmMode=film;requestLayout();}
    public EditorLayout(Context context) {super(context);setOrientation(VERTICAL);}
    public void setPhotoArea(View photoArea) {this.photoArea=photoArea;}
    private int dp(int value) {return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        if(photoArea!=null&&MeasureSpec.getMode(heightSpec)!=MeasureSpec.UNSPECIFIED) {
            int height=Math.max(0,MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom());
            int reserve=dp(collapsed?24+64+76:filmMode?24+64+122:24+64+216+12+76);
            if(!collapsed&&!filmMode)reserve=Math.min(reserve,Math.max(dp(176),height-dp(110)));
            photoArea.getLayoutParams().height=Math.max(0,((filmMode||collapsed)?height-reserve:Math.min(Math.round(height*.50f),height-reserve)));
        }
        super.onMeasure(widthSpec,heightSpec);
    }
}
