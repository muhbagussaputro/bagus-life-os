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
    private static volatile boolean connected;
    private static long probeStart;
    private static String probeResult="";

    static void refresh(Context c){
        c.getSharedPreferences("lifeos",0).edit().putLong("financeEvent",System.nanoTime()).apply();
    }
    @Override public void onListenerConnected(){
        super.onListenerConnected();connected=true;refresh(this);
    }
    @Override public void onListenerDisconnected(){
        connected=false;refresh(this);super.onListenerDisconnected();
    }
    @Override public void onDestroy(){
        connected=false;refresh(this);super.onDestroy();
    }
    static String status(Context c){
        if(!FinanceInbox.capture(c))return "Deteksi mati";
        if(!FinanceInbox.listenerAllowed(c))return "Akses belum diizinkan";
        if(!connected)return "Layanan belum tersambung";
        if(FinanceInbox.enabledCount(c)==0)return "Pilih aplikasi sumber";
        if(FinanceInbox.drafts(c).length()>=200)return "Kotak usulan penuh";
        return "Deteksi aktif";
    }
    static String lastProbe(){return probeResult;}
    static void test(Context context){
        Context c=context.getApplicationContext();
        if(!FinanceInbox.capture(c)||!FinanceInbox.listenerAllowed(c)||!Reminders.canPost(c,FinanceInbox.CHANNEL))return;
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
        Notification n=sbn.getNotification();
        if(n==null||n.extras==null||(n.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return;
        boolean self=getPackageName().equals(sbn.getPackageName());
        if(self&&(sbn.getId()!=PROBE_ID||!PROBE.equals(sbn.getTag())||probeStart==0||n.when!=probeStart))return;
        JSONObject source=self?null:FinanceInbox.source(this,sbn.getPackageName());
        if(!self&&source==null)return;
        Bundle b=n.extras;
        String title=value(b,Notification.EXTRA_TITLE);
        String shortText=value(b,Notification.EXTRA_TEXT),bigText=value(b,Notification.EXTRA_BIG_TEXT);
        String sub=value(b,Notification.EXTRA_SUB_TEXT),bigTitle=value(b,Notification.EXTRA_TITLE_BIG);
        if(title.length()+shortText.length()+bigText.length()+sub.length()+bigTitle.length()>8000)return;
        String message=bigText.trim().isEmpty()?shortText:bigText;
        CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if(lines!=null){
            // Never combine separate transactions from a digest.
            if(lines.length>1)return;
            if(lines.length==1&&lines[0]!=null){
                String line=lines[0].toString();
                if(line.length()>4000||FinanceLogic.rejected(FinanceLogic.normalize(line)))return;
                if(message.trim().isEmpty())message=line;
            }
        }
        if(FinanceLogic.rejected(FinanceLogic.normalize(shortText+" "+sub+" "+bigTitle)))return;
        if(title.isEmpty())title=bigTitle;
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
            refresh(this);return;
        }
        if(draft==null)return;
        String fingerprint=FinanceInbox.hash(sbn.getPackageName()+"|"+sbn.getKey()+"|"
            +FinanceLogic.normalize(title)+"|"+FinanceLogic.normalize(message));
        if(FinanceInbox.add(this,draft,fingerprint,true)!=null)refresh(this);
    }
}
