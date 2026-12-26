package id.alexander.lifeos;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.time.*;
class Reminders {
    static final String CHANNEL="lifeos_habit_v1";
    static final String FIRE="id.alexander.lifeos.FIRE", MARK="id.alexander.lifeos.MARK";
    static void channel(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Rutinitas harian",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Pengingat kebiasaan pribadi"); nm.createNotificationChannel(ch);
    }
    static PendingIntent pending(Context c,String id,String action,boolean noCreate){
        Intent i=new Intent(c,ReminderReceiver.class).setAction(action).setData(Uri.parse("lifeos://"+action+"/"+id)).putExtra("id",id);
        return PendingIntent.getBroadcast(c,0,i,(noCreate?PendingIntent.FLAG_NO_CREATE:PendingIntent.FLAG_UPDATE_CURRENT)|PendingIntent.FLAG_IMMUTABLE);
    }
    static void cancel(Context ctx,String id){
        PendingIntent p=pending(ctx,id,FIRE,true);if(p!=null){ctx.getSystemService(AlarmManager.class).cancel(p);p.cancel();}
        ctx.getSystemService(NotificationManager.class).cancel(id,1);
    }
    static void schedule(Context ctx,JSONObject h){
        String id=h.optString("id");cancel(ctx,id);
        if(!h.optBoolean("notify",false))return;
        ZonedDateTime now=ZonedDateTime.now(), next=Logic.nextAlarm(h,now);
        if(next==null)return;
        AlarmManager am=ctx.getSystemService(AlarmManager.class);
        PendingIntent p=pending(ctx,id,FIRE,false); long when=next.toInstant().toEpochMilli();
        try{if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);}
        catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);}
    }
    static void scheduleAll(Context c,Store s){channel(c);JSONArray a=s.arr("habits");for(int i=0;i<a.length();i++)schedule(c,a.optJSONObject(i));}
    static void fire(Context c,String id){
        Store s=new Store(c);JSONObject h=s.habit(id);if(h==null||!h.optBoolean("notify"))return;
        schedule(c,h);
        if(!Logic.active(h,LocalDate.now())||s.done(Logic.today(),id))return;
        channel(c);
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        Intent i=new Intent(c,MainActivity.class).setData(Uri.parse("lifeos://open/"+id)).putExtra("tab",1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open=PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent markIntent=new Intent(c,ReminderReceiver.class).setAction(MARK).setData(Uri.parse("lifeos://mark/"+id+"/"+Logic.today())).putExtra("id",id).putExtra("day",Logic.today());
        PendingIntent mark=PendingIntent.getBroadcast(c,0,markIntent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle(h.optString("title")).setContentText("Rutinitas "+h.optString("time")+" • "+h.optString("category")).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Tandai selesai",mark).build()).build();
        c.getSystemService(NotificationManager.class).notify(id,1,n);
    }
}
