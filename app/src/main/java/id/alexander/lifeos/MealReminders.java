package id.alexander.lifeos;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import java.time.*;
import org.json.*;
class MealReminders {
    static final String ACTION="id.alexander.lifeos.MEAL", SKIP="id.alexander.lifeos.MEAL_NO_COST";
    static final String[] NAMES={"Makan siang","Makan malam"};
    static SharedPreferences p(Context c){return FinanceInbox.prefs(c);}
    static boolean enabled(Context c,int slot){return p(c).getBoolean("mealEnabled"+slot,true);}
    static String time(Context c,int slot){return p(c).getString("mealTime"+slot,slot==0?"13:00":"19:00");}
    static void set(Context c,int slot,boolean enabled,String time){p(c).edit().putBoolean("mealEnabled"+slot,enabled).putString("mealTime"+slot,time).commit();}
    static boolean marked(Context c,String day,int slot){return FinanceInbox.object(c,"mealNoCost").optBoolean(day+":"+slot);}
    static void setMarked(Context c,String day,int slot,boolean yes){
        JSONObject m=FinanceInbox.object(c,"mealNoCost");String key=day+":"+slot;
        if(yes)Store.put(m,key,true);else m.remove(key);
        java.util.Iterator<String> it=m.keys();java.util.ArrayList<String> remove=new java.util.ArrayList<>();String cutoff=LocalDate.now().minusDays(180).toString();while(it.hasNext()){String k=it.next();if(k.compareTo(cutoff)<0)remove.add(k);}for(String k:remove)m.remove(k);
        p(c).edit().putString("mealNoCost",m.toString()).commit();
        if(yes)c.getSystemService(NotificationManager.class).cancel("meal:"+day+":"+slot,4);
    }
    static PendingIntent pending(Context c,int slot,String day){
        Intent i=new Intent(c,MealReceiver.class).setAction(ACTION).setData(Uri.parse("lifeos://meal/"+slot)).putExtra("slot",slot).putExtra("day",day);
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void scheduleAll(Context c){FinanceInbox.channel(c);for(int i=0;i<2;i++)schedule(c,i);}
    static void schedule(Context c,int slot){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        if(!enabled(c,slot)){am.cancel(pending(c,slot,""));return;}
        ZonedDateTime now=ZonedDateTime.now();ZonedDateTime next=ZonedDateTime.of(now.toLocalDate(),LocalTime.parse(time(c,slot)),now.getZone());
        if(!next.isAfter(now))next=next.plusDays(1);
        PendingIntent pi=pending(c,slot,next.toLocalDate().toString());
        try{if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toInstant().toEpochMilli(),pi);else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toInstant().toEpochMilli(),pi);}
        catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toInstant().toEpochMilli(),pi);}
    }
    static void fire(Context c,int slot,String day){
        if(slot<0||slot>=2)return;schedule(c,slot);
        if(!enabled(c,slot)||!Logic.today().equals(day)||marked(c,day,slot))return;
        Store s=new Store(c);if(FinanceLogic.hasMeal(s.arr("transactions"),day,NAMES[slot])||!FinanceInbox.canNotify(c))return;
        FinanceInbox.channel(c);
        Intent open=new Intent(c,MainActivity.class).setData(Uri.parse("lifeos://meal-entry/"+day+"/"+slot)).putExtra("tab",2).putExtra("mealSlot",slot).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent no=new Intent(c,MealReceiver.class).setAction(SKIP).setData(Uri.parse("lifeos://meal-no-cost/"+day+"/"+slot)).putExtra("slot",slot).putExtra("day",day);
        PendingIntent skip=PendingIntent.getBroadcast(c,0,no,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,FinanceInbox.CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle(NAMES[slot]+" belum dicatat").setContentText("Catat biaya makan dan jajan lain: pakai cash, bank, atau e-wallet?").setStyle(new Notification.BigTextStyle().bigText("Catat biaya "+NAMES[slot].toLowerCase()+" jika ada. Jangan lupa jajan, parkir, atau belanja kecil hari ini; pilih sumber uangnya.")).setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Catat makan",pi).build()).addAction(new Notification.Action.Builder(null,"Tidak ada biaya",skip).build()).build();
        c.getSystemService(NotificationManager.class).notify("meal:"+day+":"+slot,4,n);
    }
}
