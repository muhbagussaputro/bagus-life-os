package id.alexander.lifeos;
import android.app.*;
import android.content.*;
import android.net.Uri;
import java.time.*;

/** Optional summary notice. Its text is the same on the phone, the lock screen and a watch: never an amount. */
public class AssetReminder extends BroadcastReceiver {
    static final String ACTION="id.alexander.lifeos.ASSET_SUMMARY",CHANNEL="lifeos_assets_v1",TEXT="Ringkasan aset tersedia";
    static SharedPreferences prefs(Context c){return c.getApplicationContext().getSharedPreferences("asset_ui",Context.MODE_PRIVATE);}
    /** off, day or week. */
    static String every(Context c){return prefs(c).getString("every","off");}
    static String time(Context c){return prefs(c).getString("time","20:00");}
    static int weekday(Context c){return prefs(c).getInt("weekday",7);}
    static void set(Context c,String every,int weekday,String time){
        prefs(c).edit().putString("every",every).putInt("weekday",weekday).putString("time",time).commit();schedule(c);
    }
    static void channel(Context c){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Ringkasan aset",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Pengingat tanpa nominal untuk melihat aset dan tujuan");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    private static PendingIntent pending(Context c){
        return PendingIntent.getBroadcast(c,0,new Intent(c,AssetReminder.class).setAction(ACTION),Reminders.FLAGS);
    }
    static ZonedDateTime next(ZonedDateTime now,String every,int weekday,LocalTime at){
        ZonedDateTime t=now.toLocalDate().atTime(at).atZone(now.getZone());
        while(!t.isAfter(now)||("week".equals(every)&&t.getDayOfWeek().getValue()!=weekday))t=t.plusDays(1);
        return t;
    }
    static void schedule(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        if("off".equals(every(c))){am.cancel(pending(c));return;}
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next(ZonedDateTime.now(),every(c),weekday(c),LocalTime.parse(time(c))).toInstant().toEpochMilli(),pending(c));
    }
    static Notification notice(Context c){
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).setData(Uri.parse("lifeos://assets")).putExtra("tab",2).putExtra("assets",true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),Reminders.FLAGS);
        Notification locked=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("Bagus Life OS").setContentText(TEXT).build();
        return Reminders.base(c,CHANNEL).setContentTitle("Bagus Life OS").setContentText(TEXT).setPublicVersion(locked).setContentIntent(open).build();
    }
    static boolean post(Context c){
        channel(c);if(!Reminders.canPost(c,CHANNEL))return false;
        c.getSystemService(NotificationManager.class).notify("assets",5,notice(c));return true;
    }
    @Override public void onReceive(Context c,Intent i){
        if(!ACTION.equals(i.getAction())||"off".equals(every(c)))return;
        schedule(c);post(c);
    }
}
