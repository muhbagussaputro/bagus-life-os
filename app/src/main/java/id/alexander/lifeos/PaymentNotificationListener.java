package id.alexander.lifeos;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.time.*;

/** Local, allowlisted transaction proposals. No ledger write or raw message storage. */
public class PaymentNotificationListener extends NotificationListenerService {
    private static final String PROBE="lifeos.payment.probe";
    private static final int PROBE_ID=21;
    private static volatile PaymentNotificationListener current;
    private static final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static volatile String diagnostic="";
    private static boolean scanning;
    static String diagnostic(){return diagnostic;}
    // Android delivers listener callbacks on the main looper. Only remember
    // explicit actions, never notification content, while waiting for a binding.
    private static final int SCAN=1, PROBE_ACTION=2;
    private static int pending;
    private static Runnable timeout;
    private static long lastAttempt=-30000, deadline;
    private static final String HELP="Belum tersambung. Buka Akses Android, matikan lalu aktifkan lagi akses Bagus Life OS. Setelah tersambung, periksa notif aktif.";
    private static boolean allowed(Context c){
        return FinanceInbox.capture(c)&&FinanceInbox.listenerAllowed(c);
    }
    static boolean linked(){return current!=null;}
    private static void cancelWait(){
        if(timeout!=null)main.removeCallbacks(timeout);
        timeout=null;pending=0;deadline=0;
    }
    static void clearDiagnostic(){cancelWait();diagnostic="";probeResult="";probeStart=0;}
    static void reconnect(Context context){
        Context c=context.getApplicationContext();
        if(!allowed(c)){clearDiagnostic();return;}
        if(!linked())waitForListener(c,0);
    }
    private static void waitForListener(Context c,int action){
        long now=android.os.SystemClock.elapsedRealtime();
        if(timeout!=null&&now>=deadline)cancelWait();
        if(timeout!=null){pending|=action;return;}
        // Avoid repeated binds when Android or the device's power policy blocks us.
        if(action==0&&now-lastAttempt<30000)return;
        lastAttempt=now;deadline=now+12000;pending=action;probeResult="";probeStart=0;
        diagnostic="Menyambungkan ke Android…";
        timeout=()->{
            cancelWait();
            if(!linked()&&allowed(c)){diagnostic=HELP;refresh(c);}
        };
        try{
            requestRebind(new android.content.ComponentName(c,PaymentNotificationListener.class));
            main.postDelayed(timeout,12000);
        }catch(RuntimeException ignored){cancelWait();diagnostic=HELP;}
        refresh(c);
    }
    static void scan(Context context){
        Context c=context.getApplicationContext();
        if(scanning||!FinanceInbox.capture(c)||!FinanceInbox.listenerAllowed(c))return;
        PaymentNotificationListener live=current;
        if(live==null){waitForListener(c,SCAN);return;}
        scanning=true;diagnostic="Memeriksa notifikasi yang masih tampil…";refresh(c);
        worker.execute(()->{
            String result;
            try{
                int matches=0,added=0,duplicates=0,full=0;
                StatusBarNotification[] all=live.getActiveNotifications();
                if(all==null||current!=live)throw new IllegalStateException();
                long now=System.currentTimeMillis();
                for(StatusBarNotification item:all){
                    if(item==null||!FinanceLogic.recentNotification(item.getPostTime(),now))continue;
                    int outcome=live.process(item,true);
                    if(outcome==0)continue;
                    matches++;
                    if(outcome==2)added++;
                    if(outcome==3)duplicates++;
                    if(outcome==4)full++;
                }
                result=matches==0?"Tidak ada notifikasi aktif 24 jam terakhir dari aplikasi terpilih. Periksa pilihan Shopee dan ShopeePay.":
                    "Diperiksa "+matches+" • Usulan baru "+added+" • Sudah dibaca "+duplicates+
                    " • Dilewati "+(matches-added-duplicates-full)+(full>0?" • Gagal disimpan "+full:"")+
                    (added>0?" • Buka Uang → Tinjau.":"");
            }catch(RuntimeException e){result="Pemeriksaan terhenti. Cek akses notifikasi lalu coba lagi.";}
            final String summary=result;
            main.post(()->{scanning=false;if(current==live&&allowed(c)){diagnostic=summary;refresh(c);}});
        });
    }
    private static long probeStart;
    private static String probeResult="";

    static void refresh(Context c){
        c.getSharedPreferences("lifeos",0).edit().putLong("financeEvent",System.nanoTime()).apply();
    }
    @Override public void onListenerConnected(){
        super.onListenerConnected();
        current=this;
        int actions=android.os.SystemClock.elapsedRealtime()<deadline?pending:0;
        clearDiagnostic();
        if(allowed(this)){
            diagnostic="Tersambung. Ketuk Periksa notif aktif untuk memeriksa pembayaran sebelumnya.";
            if((actions&SCAN)!=0)scan(this);
            if((actions&PROBE_ACTION)!=0)test(this);
        }
        refresh(this);
    }
    @Override public void onListenerDisconnected(){
        super.onListenerDisconnected();
        disconnected();
    }
    @Override public void onDestroy(){
        disconnected();super.onDestroy();
    }
    private void disconnected(){
        if(current!=this)return;
        current=null;
        probeStart=0;probeResult="";
        diagnostic=HELP;
        Context c=getApplicationContext();
        refresh(c);
        main.post(()->reconnect(c));
    }
    static String status(Context c){
        if(!FinanceInbox.capture(c))return "Deteksi mati";
        if(!FinanceInbox.listenerAllowed(c))return "Akses belum diizinkan";
        if(!linked())return timeout!=null?"Menyambungkan layanan…":"Layanan belum tersambung";
        if(FinanceInbox.enabledCount(c)==0)return "Pilih aplikasi sumber";
        if(FinanceInbox.drafts(c).length()>=200)return "Kotak usulan penuh";
        return "Deteksi aktif";
    }
    static String lastProbe(){return probeResult;}
    static void test(Context context){
        Context c=context.getApplicationContext();
        if(!FinanceInbox.capture(c)||!FinanceInbox.listenerAllowed(c)||!Reminders.canPost(c,FinanceInbox.CHANNEL))return;
        if(!linked()){waitForListener(c,PROBE_ACTION);return;}
        final long start=System.currentTimeMillis();
        probeStart=start;probeResult="Menunggu notifikasi uji…";
        Notification n=new Notification.Builder(c,FinanceInbox.CHANNEL)
            .setSmallIcon(R.drawable.ic_notice).setLocalOnly(true).setTimeoutAfter(8000)
            .setContentTitle("Simulasi Life OS • QRIS berhasil")
            .setContentText("Rp12.500 ke warung • Hanya uji, tanpa perubahan saldo")
            .setWhen(start).setShowWhen(false).build();
        c.getSystemService(NotificationManager.class).notify(PROBE,PROBE_ID,n);
        refresh(c);
        new Handler(Looper.getMainLooper()).postDelayed(()->{
            if(probeStart!=start)return;
            probeStart=0;probeResult="Uji belum diterima. Periksa akses notifikasi dan izin latar belakang.";
            refresh(c);
        },9000);
    }
    private static String value(Bundle b,String key){
        CharSequence s=b.getCharSequence(key);return s==null?"":s.toString();
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null||!FinanceInbox.capture(this))return;
        if(getPackageName().equals(sbn.getPackageName())){
            if(sbn.getId()==PROBE_ID&&PROBE.equals(sbn.getTag()))process(sbn,false);
            return;
        }
        if(FinanceInbox.source(this,sbn.getPackageName())==null)return;
        worker.execute(()->{
            int result=process(sbn,false);
            if(result==0)return;
            main.post(()->{
                if(current!=this||!FinanceInbox.capture(this))return;
                diagnostic=result==2?"Usulan baru tersedia di Uang → Tinjau.":result==3?"Notifikasi ini sudah diperiksa.":
                    result==4?"Usulan gagal disimpan. Cek kapasitas kotak usulan.":"Notifikasi dilewati. Format belum dikenali, ringkasan, atau disaring demi keamanan.";
                if(result==2||result==4)refresh(this);
            });
        });
    }
    // 0 unrelated, 1 filtered, 2 added, 3 duplicate, 4 storage failure.
    private int process(StatusBarNotification sbn,boolean replay){
        if(current!=this||!FinanceInbox.capture(this))return 0;
        boolean self=getPackageName().equals(sbn.getPackageName());
        if(self&&replay)return 0;
        JSONObject source=self?null:FinanceInbox.source(this,sbn.getPackageName());
        if(!self&&source==null)return 0;
        try{return parse(sbn,replay,self,source);}catch(RuntimeException ex){return 1;}
    }
    private int parse(StatusBarNotification sbn,boolean replay,boolean self,JSONObject source){
        Notification n=sbn.getNotification();
        if(n==null||n.extras==null||(n.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return 1;
        if(self&&(sbn.getId()!=PROBE_ID||!PROBE.equals(sbn.getTag())||probeStart==0||n.when!=probeStart))return 1;
        if(!self&&source==null)return 1;
        Bundle b=n.extras;
        String title=value(b,Notification.EXTRA_TITLE);
        String shortText=value(b,Notification.EXTRA_TEXT),bigText=value(b,Notification.EXTRA_BIG_TEXT);
        String sub=value(b,Notification.EXTRA_SUB_TEXT),bigTitle=value(b,Notification.EXTRA_TITLE_BIG);
        if(title.length()+shortText.length()+bigText.length()+sub.length()+bigTitle.length()>8000)return 1;
        String message=bigText.trim().isEmpty()?shortText:bigText;
        CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if(lines!=null){
            // Never combine separate transactions from a digest.
            if(lines.length>1){
                if(lines.length>6||!message.trim().isEmpty())return 1;
                StringBuilder body=new StringBuilder();
                for(CharSequence line:lines){
                    if(line==null||body.length()+line.length()>4000)return 1;
                    body.append(line).append(' ');
                }
                message=body.toString();
                if(FinanceLogic.currencyAmounts(message).size()!=1)return 1;
            }
            if(lines.length==1&&lines[0]!=null){
                String line=lines[0].toString();
                if(line.length()>4000||FinanceLogic.rejected(FinanceLogic.normalize(line)))return 1;
                if(message.trim().isEmpty())message=line;
            }
        }
        if(FinanceLogic.rejected(FinanceLogic.normalize(shortText+" "+sub+" "+bigTitle)))return 1;
        if(title.isEmpty())title=bigTitle;
        if(!bigTitle.isEmpty()&&!title.equals(bigTitle))title=title+" "+bigTitle;
        if(!shortText.trim().isEmpty()&&!bigText.trim().isEmpty()&&!bigText.contains(shortText)&&
            FinanceLogic.currencyAmounts(bigText).isEmpty())message=shortText+" "+bigText;
        String day=Instant.ofEpochMilli(sbn.getPostTime()).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        JSONObject draft=FinanceLogic.notification(self?"Simulasi":source.optString("label"),
            self?FinanceLogic.UNKNOWN:source.optString("account"),title,message,day);
        if(self){
            probeStart=0;
            probeResult=draft!=null&&draft.optLong("amount")==12500&&"expense".equals(draft.optString("type"))
                &&"QRIS".equals(draft.optString("channel"))
                ?"Uji berhasil • QRIS Rp12.500 terbaca. Saldo tetap."
                :"Notifikasi uji masuk, tetapi formatnya tidak terbaca.";
            getSystemService(NotificationManager.class).cancel(PROBE,PROBE_ID);
            refresh(this);return 1;
        }
        if(draft==null&&replay)draft=FinanceLogic.replayCandidate(source.optString("label"),source.optString("account"),title,message,day);
        if(draft==null)return 1;
        String fingerprint=FinanceInbox.hash(sbn.getPackageName()+"|"+sbn.getKey()+"|"
            +FinanceLogic.normalize(title)+"|"+FinanceLogic.normalize(message));
        String event=FinanceInbox.hash(fingerprint+"|"+sbn.getPostTime());
        synchronized(FinanceInbox.class){
            JSONObject active=FinanceInbox.source(this,sbn.getPackageName());
            if(current!=this||!FinanceInbox.capture(this)||active==null||!source.optString("account").equals(active.optString("account")))return 0;
            JSONObject seen=FinanceInbox.object(this,"seen");
            if(seen.has(event)||FinanceLogic.repeat(seen,fingerprint,System.currentTimeMillis())||
                (replay&&FinanceLogic.recentNotification(seen.optLong(fingerprint),System.currentTimeMillis())))return 3;
            if(FinanceInbox.drafts(this).length()>=200)return 4;
            return FinanceInbox.add(this,draft,fingerprint,!replay,event,replay)!=null?2:4;
        }
    }
}
