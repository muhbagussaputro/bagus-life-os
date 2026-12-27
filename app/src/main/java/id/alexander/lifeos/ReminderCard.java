package id.alexander.lifeos;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;

/** The same two-step surface for the in-app demo and an opted-in overlay. */
final class ReminderCard {
    private static final int TEXT=0xfff4f7ff,SOFT=0xffb7c8da,MINT=0xff84e7ca,RED=0xffff9a9f;
    private final Context ctx;
    private final Dialog dialog;
    private final String title,meta;
    private final boolean demo;
    private final Runnable pause,complete;
    private final Logic.CheckIn state=new Logic.CheckIn(SystemClock.elapsedRealtime());
    private final ScrollView scroll;
    private final LinearLayout card;
    private int dp(int n){return Math.round(n*ctx.getResources().getDisplayMetrics().density);}
    ReminderCard(Context context,JSONObject habit,boolean preview,Runnable snooze,Runnable done){
        ctx=context;demo=preview;pause=snooze;complete=done;
        title=habit.optString("title");meta=habit.optString("time")+"  ·  "+habit.optString("category");
        dialog=new Dialog(ctx,android.R.style.Theme_Material_Dialog_NoActionBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w=dialog.getWindow();
        if(!demo)w.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        w.setGravity(Gravity.CENTER);w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND|WindowManager.LayoutParams.FLAG_SECURE);
        w.setDimAmount(.62f);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(d->dispatch(state.pause()));
        scroll=new ScrollView(ctx);scroll.setVerticalScrollBarEnabled(false);
        card=new LinearLayout(ctx);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(21),dp(20),dp(21),dp(19));
        scroll.addView(card);dialog.setContentView(scroll);
        draw();
    }
    void show(){
        dialog.show();
        int width=ctx.getResources().getDisplayMetrics().widthPixels;
        dialog.getWindow().setLayout(Math.min(dp(400),width-dp(32)),WindowManager.LayoutParams.WRAP_CONTENT);
    }
    void close(){dialog.dismiss();}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private TextView text(String label,int size,int color,boolean bold){
        TextView t=new TextView(ctx);t.setText(label);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    private void gap(int n){card.addView(new View(ctx),1,dp(n));}
    private Button action(String label,int bg,int ink,Runnable click){
        Button b=new Button(ctx);b.setAllCaps(false);b.setText(label);b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setTextColor(ink);
        b.setSingleLine(false);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setBackground(LifeVisuals.touch(shape(bg,16),ink!=TEXT));
        b.setStateListAnimator(null);b.setMinHeight(dp(50));b.setMinimumHeight(dp(50));
        b.setPadding(dp(7),dp(10),dp(7),dp(10));b.setFilterTouchesWhenObscured(true);
        b.setOnClickListener(v->click.run());return b;
    }
    private void dispatch(Logic.CheckIn.Result result){
        switch(result){
            case ASK:case RETURN:draw();break;
            case COMPLETE:close();complete.run();break;
            case PAUSE:close();pause.run();break;
            default:break;
        }
    }
    private void draw(){
        boolean ask=state.asking;int accent=ask?RED:MINT;
        card.removeAllViews();
        GradientDrawable bg=shape(ask?0xff311d28:0xff172436,26);
        bg.setStroke(dp(1),ask?0xff7b3949:0xff355265);scroll.setBackground(bg);
        LinearLayout top=new LinearLayout(ctx);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(LifeVisuals.icon(ctx,ask?LifeVisuals.SPARK:LifeVisuals.ROUTINE,accent),dp(22),dp(22));
        top.addView(new View(ctx),dp(9),1);
        TextView brand=text(demo?"SIMULASI  ·  LIFE OS":ask?"LIFE OS  ·  CEK DIRI":"LIFE OS  ·  RUTINITAS",11,accent,true);
        brand.setLetterSpacing(.08f);top.addView(brand);card.addView(top);gap(18);
        card.addView(text(ask?title:meta,14,SOFT,true));gap(6);
        String heading=ask?"Apakah kamu membohongi diri sendiri?":title;
        card.addView(text(heading,24,ask?RED:TEXT,true));gap(12);
        String detail=ask?(state.quick?"Kamu cepat menekan Selesai. Cek lagi dengan jujur.":"Ingat lagi apa yang sudah kamu lakukan."):
            demo?"Coba kedua tombol. Simulasi tidak mengubah rutinitas.":"Tandai setelah kamu melakukannya.";
        if(ask)detail+="\nYa = belum selesai. Tidak = sudah selesai.";
        card.addView(text(detail,14,SOFT,false));gap(20);
        LinearLayout bar=new LinearLayout(ctx);bar.setGravity(Gravity.CENTER_VERTICAL);
        String pauseLabel=Logic.snoozeUntil(java.time.ZonedDateTime.now())==null?"Jeda hari ini":"Jeda 10 mnt";
        Button left=action(ask?"Ya":pauseLabel,ask?0xff633042:0xff2b4057,TEXT,
            ()->dispatch(ask?state.answer(true,SystemClock.elapsedRealtime()):state.pause()));
        Button right=action(ask?"Tidak":"Selesai",accent,ask?0xff471820:0xff0c322d,
            ()->dispatch(ask?state.answer(false,SystemClock.elapsedRealtime()):state.finish(SystemClock.elapsedRealtime())));
        if(ask){
            left.setContentDescription("Ya, belum selesai. Kembali ke pengingat");
            right.setContentDescription("Tidak, sudah selesai. Tandai selesai");
        }
        bar.addView(left,new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(new View(ctx),dp(9),1);bar.addView(right,new LinearLayout.LayoutParams(0,-2,1));
        card.addView(bar);scroll.scrollTo(0,0);
        if(scroll.isAttachedToWindow())scroll.announceForAccessibility(heading);
    }
}
