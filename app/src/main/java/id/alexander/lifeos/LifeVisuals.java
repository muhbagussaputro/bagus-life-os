package id.alexander.lifeos;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.FrameLayout;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;

/** Resolution-independent line art, using a 24-unit grid. */
final class LifeVisuals {
    static final int HOME=0, ROUTINE=1, WALLET=2, JOURNAL=3, SETTINGS=4,
        WATCH=5, MOON=6, GRAPH=7, EDIT=8, DOWN=9, PLUS=10, UP=11, SPARK=12, EYE=13, EYE_OFF=14, COIN=15, TARGET=16, IN=17, OUT=18, SWAP=19;
    static View icon(Context context,int symbol,int color){
        return new View(context){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path=new Path();
            @Override protected void onDraw(Canvas c){
                float scale=Math.min(getWidth(),getHeight())/24f;
                c.translate((getWidth()-24*scale)/2,(getHeight()-24*scale)/2);
                c.scale(scale,scale);
                Paint p=pen;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);
                p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(color);
                path.reset();
                switch(symbol){
                case IN:case OUT:
                    if(symbol==IN)c.rotate(180,12,12);
                    path.moveTo(5,19);path.lineTo(19,5);path.lineTo(8,5);
                    path.moveTo(19,5);path.lineTo(19,16);break;
                case SWAP:
                    path.moveTo(3,8);path.lineTo(20,8);path.lineTo(16,4);
                    path.moveTo(21,16);path.lineTo(4,16);path.lineTo(8,20);break;
                case HOME:
                    path.moveTo(3,10);path.lineTo(12,2.8f);path.lineTo(21,10);path.lineTo(21,19);
                    path.quadTo(21,21,19,21);path.lineTo(5,21);path.quadTo(3,21,3,19);path.close();
                    c.drawLine(10,16,14,16,p);break;
                case ROUTINE:
                    c.drawRoundRect(3,3,21,21,5,5,p);path.moveTo(7.5f,12);path.lineTo(11,15.5f);path.lineTo(17,9);break;
                case WALLET:
                    c.drawRoundRect(2,6,22,20,3,3,p);c.drawRoundRect(15,11,22,15,2,2,p);
                    path.moveTo(3,7);path.lineTo(16,2.5f);path.lineTo(17,5.5f);break;
                case JOURNAL:
                    c.drawRoundRect(4,2,20,22,3,3,p);c.drawLine(9,8,16,8,p);c.drawLine(9,12,14,12,p);
                    c.drawLine(2,7,5,7,p);c.drawLine(2,16,5,16,p);break;
                case SETTINGS:
                    for(int i=0;i<3;i++){
                        int x=i==1?16:8,y=5+i*7;
                        c.drawLine(2,y,x-2.5f,y,p);c.drawCircle(x,y,2.5f,p);c.drawLine(x+2.5f,y,22,y,p);
                    }break;
                case WATCH:
                    c.drawRoundRect(5,5,19,19,5,5,p);c.drawLine(9,2,15,2,p);c.drawLine(9,22,15,22,p);
                    path.moveTo(12,9);path.lineTo(12,12);path.lineTo(14,13);break;
                case MOON:
                    path.moveTo(10,3);path.cubicTo(-3,7,4,26,17,20);path.quadTo(20,18,21,15);
                    path.cubicTo(13,18,7,10,10,3);break;
                case GRAPH:
                    c.drawLine(4,19,4,13,p);c.drawLine(12,19,12,5,p);c.drawLine(20,19,20,9,p);break;
                case EDIT:
                    path.moveTo(3,21);path.lineTo(4,16);path.lineTo(17,3);path.lineTo(21,7);
                    path.lineTo(8,20);path.close();c.drawLine(14,6,18,10,p);break;
                case DOWN:case UP:
                    if(symbol==UP)c.rotate(180,12,12);
                    path.moveTo(6,9);path.lineTo(12,15);path.lineTo(18,9);break;
                case EYE:case EYE_OFF:
                    path.moveTo(2,12);path.cubicTo(6.5f,4.5f,17.5f,4.5f,22,12);path.cubicTo(17.5f,19.5f,6.5f,19.5f,2,12);path.close();
                    c.drawCircle(12,12,3,p);if(symbol==EYE_OFF)c.drawLine(4,21,20,3,p);break;
                case COIN:c.drawCircle(12,12,9,p);c.drawCircle(12,12,4.5f,p);break;
                case TARGET:c.drawCircle(12,12,9,p);c.drawCircle(12,12,4.5f,p);c.drawPoint(12,12,p);c.drawLine(12,12,20,4,p);break;
                case PLUS:c.drawLine(12,4,12,20,p);c.drawLine(4,12,20,12,p);break;
                case SPARK:
                    path.moveTo(12,2);path.quadTo(13,11,22,12);path.quadTo(13,13,12,22);
                    path.quadTo(11,13,2,12);path.quadTo(11,11,12,2);break;
                }
                c.drawPath(path,p);
            }
        };
    }
    static RippleDrawable touch(GradientDrawable shape,boolean light){
        GradientDrawable mask=(GradientDrawable)shape.getConstantState().newDrawable().mutate();
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(light?0x30123543:0x37c8fff6),shape,mask);
    }
    /** Curved linework confined to the right edge of the balance panel. */
    static final class BalanceSurface extends GradientDrawable {
        final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path shape=new Path();
        final float density;
        BalanceSurface(Context c,boolean over){
            super(Orientation.TL_BR,over?new int[]{0xffffe2d1,0xffffbdaa}:new int[]{0xffbcf5da,0xff82e7ce,0xff78d2d8});
            density=c.getResources().getDisplayMetrics().density;
            setCornerRadius(24*density);
            line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(density);line.setColor(0x1b06495a);
        }
        @Override public void draw(Canvas canvas){
            super.draw(canvas);
            Rect b=getBounds();float w=b.width(),h=b.height(),r=24*density;
            int save=canvas.save();
            shape.reset();shape.addRoundRect(b.left,b.top,b.right,b.bottom,r,r,Path.Direction.CW);
            canvas.clipPath(shape);canvas.translate(b.right,b.top);
            for(int i=0;i<17;i++){
                float dx=(i-9)*density*6;
                shape.reset();shape.moveTo(dx-20*density,-10*density);
                shape.cubicTo(dx-130*density,h*.36f,dx+88*density,h*.52f,dx-Math.min(.36f*w,140*density),h+8*density);
                canvas.drawPath(shape,line);
            }
            canvas.restoreToCount(save);
        }
    }
    static final class Ring extends FrameLayout {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        float fraction;
        Ring(Context ctx,float value,boolean animate){
            super(ctx);setWillNotDraw(false);
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
            fraction=value;
            if(animate && value>0 && ValueAnimator.areAnimatorsEnabled()){
                ValueAnimator animator=ValueAnimator.ofFloat(0,value);
                animator.setInterpolator(new DecelerateInterpolator());animator.setDuration(480);
                animator.addUpdateListener(v->{fraction=(float)v.getAnimatedValue();invalidate();});
                animator.start();
            }
        }
        @Override protected void onDraw(Canvas c){
            float size=Math.min(getWidth(),getHeight()),pad=size*.06f;
            pen.setStrokeWidth(size*.087f);pen.setColor(0xff304351);
            c.drawCircle(size/2,size/2,size/2-pad,pen);
            pen.setColor(MainActivity.MINT);
            if(fraction>0)c.drawArc(pad,pad,size-pad,size-pad,-90,360*fraction,false,pen);
        }
    }
}
