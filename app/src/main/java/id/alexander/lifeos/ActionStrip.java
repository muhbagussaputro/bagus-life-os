package id.alexander.lifeos;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Wrap actions at their measured width, including user font scaling. */
final class ActionStrip extends ViewGroup {
    private final int spacing;
    ActionStrip(Context context) {
        super(context);
        spacing=Math.round(4*getResources().getDisplayMetrics().density);
    }
    @Override protected LayoutParams generateDefaultLayoutParams(){
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }
    private int arrange(int width,boolean layout){
        int x=0,y=0,height=0;
        for(int i=0;i<getChildCount();i++){
            View child=getChildAt(i);
            if(child.getVisibility()==GONE)continue;
            if(!layout)child.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            int w=child.getMeasuredWidth(),h=child.getMeasuredHeight();
            if(x>0&&x+w>width){y+=height;x=0;height=0;}
            int left=getLayoutDirection()==LAYOUT_DIRECTION_RTL?width-x-w:x;
            if(layout)child.layout(left,y,left+w,y+h);
            height=Math.max(height,h);
            x+=w+spacing;
        }
        return y+height;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width,resolveSize(arrange(width,false),heightSpec));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        arrange(r-l,true);
    }
}
