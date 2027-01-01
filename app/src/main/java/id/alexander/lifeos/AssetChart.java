package id.alexander.lifeos;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.LocalDate;
import java.util.List;

/** Line of recorded days. A day without a price breaks the line; it is never drawn as zero. */
final class AssetChart extends View {
    private final List<AssetLogic.Point> points;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    AssetChart(Context c,List<AssetLogic.Point> p){super(c);points=p;}
    @Override protected void onDraw(Canvas c){
        if(points.isEmpty())return;
        float d=getResources().getDisplayMetrics().density,pad=8*d,w=getWidth()-2*pad,h=getHeight()-2*pad;
        double lo=Double.MAX_VALUE,hi=0;
        for(AssetLogic.Point p:points){double v=p.value.doubleValue();lo=Math.min(lo,v);hi=Math.max(hi,v);}
        long first=LocalDate.parse(points.get(0).day).toEpochDay(),span=Math.max(1,LocalDate.parse(points.get(points.size()-1).day).toEpochDay()-first);
        boolean flat=hi-lo<hi*1e-9;
        pen.setColor(MainActivity.LINE);pen.setStrokeWidth(d);c.drawLine(pad,pad+h,pad+w,pad+h,pen);
        float px=0,py=0;long previous=Long.MIN_VALUE;
        for(int i=0;i<points.size();i++){
            AssetLogic.Point p=points.get(i);long day=LocalDate.parse(p.day).toEpochDay();
            float x=points.size()==1?pad+w/2:pad+w*(day-first)/span,y=flat?pad+h/2:(float)(pad+h*(hi-p.value.doubleValue())/(hi-lo));
            pen.setColor(p.estimated?MainActivity.MUTED:MainActivity.MINT);
            if(previous==day-1){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2.2f*d);c.drawLine(px,py,x,y,pen);}
            boolean last=i==points.size()-1,alone=previous!=day-1&&(last||LocalDate.parse(points.get(i+1).day).toEpochDay()!=day+1);
            if(last||alone){
                pen.setStyle(Paint.Style.FILL);c.drawCircle(x,y,3.6f*d,pen);
                if(p.temporary){pen.setColor(MainActivity.CARD);c.drawCircle(x,y,1.8f*d,pen);}
            }
            px=x;py=y;previous=day;
        }
    }
}
