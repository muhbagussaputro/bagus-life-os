package id.alexander.lifeos;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.time.*;

final class Reminders {
    static final String CHANNEL="lifeos_habit_v1";
    static final String FIRE="id.alexander.lifeos.FIRE", MARK="id.alexander.lifeos.MARK",
        SNOOZE="id.alexander.lifeos.SNOOZE", AGAIN="id.alexander.lifeos.AGAIN";
    static final int FLAGS=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;

    static void channel(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Rutinitas harian",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Pengingat kebiasaan pribadi");nm.createNotificationChannel(ch);
    }
    static boolean canPost(Context c,String name){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(name);
        return FinanceInbox.canNotify(c)&&nm.areNotificationsEnabled()&&channel!=null
            &&channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static void refresh(Context c){
        c.getSharedPreferences("lifeos",0).edit().putLong("remoteReminder",System.nanoTime()).apply();
    }
    // Separate identities for daily alarms, one-shot snoozes and dated actions.
    private static PendingIntent pending(Context c,String id,String action,String day,boolean lookup){
        String suffix=MARK.equals(action)||SNOOZE.equals(action)?"/"+day:"";
        Intent i=new Intent(c,ReminderReceiver.class).setAction(action)
            .setData(Uri.parse("lifeos://"+action+"/"+Uri.encode(id)+suffix))
            .putExtra("id",id).putExtra("day",day);
        return PendingIntent.getBroadcast(c,0,i,lookup?PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE:FLAGS);
    }
    private static void removeAlarm(Context c,String id,String action){
        PendingIntent p=pending(c,id,action,null,true);
        if(p!=null){c.getSystemService(AlarmManager.class).cancel(p);p.cancel();}
    }
    static SharedPreferences pauses(Context c){return c.getSharedPreferences("routine_pauses",Context.MODE_PRIVATE);}
    static void dismiss(Context c,String id){
        pauses(c).edit().remove(id).apply();
        removeAlarm(c,id,AGAIN);
        c.getSystemService(NotificationManager.class).cancel(id,1);
    }
    static void cancel(Context c,String id){
        removeAlarm(c,id,FIRE);dismiss(c,id);
    }
    private static void alarm(Context c,String id,String action,ZonedDateTime next){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent p=pending(c,id,action,next.toLocalDate().toString(),false);
        long when=next.toInstant().toEpochMilli();
        try{
            if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);
        }catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);}
    }
    static void schedule(Context c,JSONObject h){
        String id=h.optString("id");
        if(!h.optBoolean("notify",false)){cancel(c,id);return;}
        removeAlarm(c,id,FIRE);
        c.getSystemService(NotificationManager.class).cancel(id,1);
        ZonedDateTime now=ZonedDateTime.now();
        long until=pauses(c).getLong(id,0);
        if(until>now.toInstant().toEpochMilli()){
            ZonedDateTime resume=Instant.ofEpochMilli(until).atZone(now.getZone());
            if(resume.toLocalDate().equals(now.toLocalDate()))alarm(c,id,AGAIN,resume);
        }else if(until!=0)pauses(c).edit().remove(id).apply();
        ZonedDateTime next=Logic.nextAlarm(h,now);
        if(next!=null)alarm(c,id,FIRE,next);
    }
    static void scheduleAll(Context c,Store s){
        channel(c);JSONArray a=s.arr("habits");
        for(int i=0;i<a.length();i++)schedule(c,a.optJSONObject(i));
    }
    static void handle(Context c,String action,String id,String day){
        Store s=new Store(c);JSONObject h=s.habit(id);
        if(h==null)return;
        if(FIRE.equals(action))schedule(c,h);
        ZonedDateTime now=ZonedDateTime.now();
        if(day==null||!Logic.validReminder(h,day,now.toLocalDate(),s.done(day,id)))return;
        if(MARK.equals(action)){
            s.done(day,id,true);dismiss(c,id);refresh(c);return;
        }
        if(SNOOZE.equals(action)){
            ZonedDateTime target=Logic.snoozeUntil(now);
            pauses(c).edit().putLong(id,Logic.popupPauseUntil(now)).apply();
            if(target!=null)alarm(c,id,AGAIN,target);
            c.getSystemService(NotificationManager.class).cancel(id,1);
            FocusService.pauseChanged();
            return;
        }
        if(!FIRE.equals(action)&&!AGAIN.equals(action))return;
        if(!Logic.dueForPopup(h,false,now,pauses(c).getLong(id,0)))return;
        pauses(c).edit().remove(id).apply();
        FocusService.trigger();
        channel(c);if(!canPost(c,CHANNEL))return;
        String text=(AGAIN.equals(action)?"Ditunda dari ":"Jadwal ")+h.optString("time")+" · "+h.optString("category");
        Notification.Builder n=base(c,CHANNEL).setContentTitle(h.optString("title")).setContentText(text)
            .setContentIntent(open(c,id,1)).setTimeoutAfter(remaining(now))
            .addAction(new Notification.Action.Builder(null,"Selesai",pending(c,id,MARK,day,false)).build());
        if(Logic.snoozeUntil(now)!=null)
            n.addAction(new Notification.Action.Builder(null,"Tunda 10 menit",pending(c,id,SNOOZE,day,false)).build());
        c.getSystemService(NotificationManager.class).notify(id,1,n.build());
    }
    static long remaining(ZonedDateTime now){
        return Math.max(1,Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.getZone())).toMillis());
    }
    static Notification.Builder base(Context c,String channel){
        Notification hidden=new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_notice)
            .setContentTitle("Bagus Life OS").setContentText("Ada pengingat baru").build();
        return new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_notice)
            .setCategory(Notification.CATEGORY_REMINDER).setLocalOnly(false).setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).setColor(0xff207664);
    }
    private static PendingIntent open(Context c,String id,int tab){
        Intent i=new Intent(c,MainActivity.class).setData(Uri.parse("lifeos://open/"+Uri.encode(id)))
            .putExtra("tab",tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c,0,i,FLAGS);
    }
    static void test(Context c){
        Notification n=base(c,CHANNEL).setContentTitle("Uji pengingat Life OS")
            .setContentText("Terlihat di jam? Penerusan notifikasi berfungsi.")
            .setTimeoutAfter(120000L).setContentIntent(open(c,"watch-test",4)).build();
        c.getSystemService(NotificationManager.class).notify("test",2,n);
    }
}
