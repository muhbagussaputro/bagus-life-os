package id.alexander.lifeos;

import android.app.*;
import android.content.*;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.Toast;
import java.time.*;
import org.json.*;

/** Optional, visible service. Only clock, screen events and the user's local checklist are needed. */
public final class FocusService extends Service {
    private static final String CHANNEL="routine_card_status",STOP="id.alexander.lifeos.STOP_CARDS";
    private static final int STATUS=1801;
    private static FocusService current;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ReminderCard card;
    private String shownId,shownDay,shownTime,shownTitle;
    private boolean listening;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("routine_card",MODE_PRIVATE);}
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
    static boolean running(){return current!=null;}
    static void disable(Context c){
        prefs(c).edit().putBoolean("enabled",false).apply();
        if(current!=null)current.hide();
        c.stopService(new Intent(c,FocusService.class));
    }
    static void enable(Context c){
        if(!Settings.canDrawOverlays(c))return;
        prefs(c).edit().putBoolean("enabled",true).apply();
        try{c.startForegroundService(new Intent(c,FocusService.class));}
        catch(RuntimeException ex){
            prefs(c).edit().putBoolean("enabled",false).apply();
            Toast.makeText(c,"Pop-up belum dapat dimulai. Coba lagi dari Pengaturan.",Toast.LENGTH_LONG).show();
        }
    }
    static void pauseChanged(){if(current!=null)current.inspect(false);}
    static void trigger(){
        if(current!=null)current.requestCheck();
    }
    private void requestCheck(){
        main.removeCallbacks(check);
        main.postDelayed(check,350);
    }
    private final Runnable check=()->inspect(true);
    private final Runnable validate=()->inspect(false);
    private final SharedPreferences.OnSharedPreferenceChangeListener changes=(p,k)->{
        if("data".equals(k)&&card!=null)main.post(validate);
    };
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                main.removeCallbacks(check);hide();
            }else if(Intent.ACTION_DATE_CHANGED.equals(i.getAction())||Intent.ACTION_TIME_CHANGED.equals(i.getAction())||
                     Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())){
                hide();requestCheck();
            }else requestCheck();
        }
    };
    private Notification status(){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Status pop-up rutinitas",NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);getSystemService(NotificationManager.class).createNotificationChannel(ch);
        Intent i=new Intent(this,MainActivity.class).putExtra("tab",4).putExtra("routinePanel",true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open=PendingIntent.getActivity(this,STATUS,i,Reminders.FLAGS);
        PendingIntent stop=PendingIntent.getService(this,STATUS,new Intent(this,FocusService.class).setAction(STOP),Reminders.FLAGS);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_notice)
            .setContentTitle("Pop-up rutinitas aktif").setContentText("Pengingat saat waktunya tiba atau HP dibuka")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setLocalOnly(true).setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null,"Matikan pop-up",stop).build()).build();
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if((i!=null&&STOP.equals(i.getAction()))||!enabled(this)||!Settings.canDrawOverlays(this)){
            shutdown();return START_NOT_STICKY;
        }
        try{
            startForeground(STATUS,status());
            if(!listening){
                IntentFilter f=new IntentFilter(Intent.ACTION_USER_PRESENT);
                f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_DATE_CHANGED);f.addAction(Intent.ACTION_TIME_CHANGED);
                f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
                if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,f,RECEIVER_NOT_EXPORTED);
                else registerReceiver(screen,f);
                listening=true;
                getSharedPreferences("lifeos",0).registerOnSharedPreferenceChangeListener(changes);
            }
            current=this;
            requestCheck();
            return START_STICKY;
        }catch(RuntimeException ex){
            Toast.makeText(this,"Android belum mengizinkan pop-up. Pengingat biasa tetap tersedia.",Toast.LENGTH_LONG).show();
            shutdown();return START_NOT_STICKY;
        }
    }
    private void shutdown(){
        prefs(this).edit().putBoolean("enabled",false).apply();
        hide();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    private boolean available(){
        if(!getSystemService(PowerManager.class).isInteractive()||getSystemService(KeyguardManager.class).isKeyguardLocked())return false;
        int mode=getSystemService(AudioManager.class).getMode();
        return mode==AudioManager.MODE_NORMAL;
    }
    private Context windowContext(){
        if(Build.VERSION.SDK_INT<30)return this;
        Display display=getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        return createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
    }
    private boolean valid(Store s,ZonedDateTime now){
        if(shownId==null||!now.toLocalDate().toString().equals(shownDay))return false;
        JSONObject h=s.habit(shownId);
        return Logic.dueForPopup(h,s.done(shownDay,shownId),now,Reminders.pauses(this).getLong(shownId,0))&&
            shownTime.equals(h.optString("time"))&&shownTitle.equals(h.optString("title"));
    }
    private void inspect(boolean allowNew){
        if(!enabled(this)||!Settings.canDrawOverlays(this)){shutdown();return;}
        if(!available()){hide();return;}
        if(card==null&&!allowNew)return;
        Store s=new Store(this);ZonedDateTime now=ZonedDateTime.now();
        if(card!=null){
            if(valid(s,now))return;
            hide();
        }
        if(!allowNew)return;
        JSONObject done=s.map("dayDone").optJSONObject(now.toLocalDate().toString());
        JSONObject task=Logic.nextPopup(s.arr("habits"),done,Reminders.pauses(this).getAll(),now);
        if(task==null)return;
        shownId=task.optString("id");shownDay=now.toLocalDate().toString();
        shownTime=task.optString("time");shownTitle=task.optString("title");
        try{
            final String id=shownId,day=shownDay;
            card=new ReminderCard(windowContext(),task,false,()->act(id,day,false),()->act(id,day,true));
            card.show();
            main.postDelayed(validate,Reminders.remaining(now));
        }catch(RuntimeException blocked){
            Toast.makeText(this,"Pop-up tidak dapat tampil. Periksa izin tampil di atas aplikasi lain.",Toast.LENGTH_LONG).show();
            shutdown();
        }
    }
    private void act(String id,String day,boolean done){
        if(!id.equals(shownId)||!day.equals(shownDay))return;
        boolean accepted=enabled(this)&&valid(new Store(this),ZonedDateTime.now());
        hide();
        if(accepted){
            Reminders.handle(this,done?Reminders.MARK:Reminders.SNOOZE,id,day);
            if(!done)Toast.makeText(this,Logic.snoozeUntil(ZonedDateTime.now())==null?
                "Dijeda sampai akhir hari":"Dijeda 10 menit",Toast.LENGTH_SHORT).show();
        }
    }
    private void hide(){
        main.removeCallbacks(validate);
        if(card!=null)card.close();
        card=null;shownId=null;shownDay=null;
    }
    @Override public void onDestroy(){
        if(current==this)current=null;
        if(listening)unregisterReceiver(screen);
        getSharedPreferences("lifeos",0).unregisterOnSharedPreferenceChangeListener(changes);
        main.removeCallbacksAndMessages(null);hide();super.onDestroy();
    }
}
