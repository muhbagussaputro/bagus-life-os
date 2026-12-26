package id.alexander.lifeos;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import org.json.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Isolated inbox/settings prevents a background notification from overwriting the main ledger. */
final class FinanceInbox {
    static final String CHANNEL="lifeos_finance_suggestions_v1";
    static SharedPreferences prefs(Context c){return c.getApplicationContext().getSharedPreferences("finance_v2",0);}
    static JSONArray array(Context c,String key){try{return new JSONArray(prefs(c).getString(key,"[]"));}catch(Exception e){return new JSONArray();}}
    static JSONObject object(Context c,String key){try{return new JSONObject(prefs(c).getString(key,"{}"));}catch(Exception e){return new JSONObject();}}
    static boolean capture(Context c){return prefs(c).getBoolean("capture",false);}
    static synchronized void setCapture(Context c,boolean v){prefs(c).edit().putBoolean("capture",v).commit();}
    static JSONArray sources(Context c){
        JSONArray existing=array(c,"sources");if(existing.length()>0)return existing;JSONArray a=new JSONArray();
        for(int i=0;i<FinanceLogic.PKGS.length;i++)a.put(Store.obj("package",FinanceLogic.PKGS[i],"label",FinanceLogic.APP_LABELS[i],"account",FinanceLogic.APP_ACCOUNTS[i],"enabled",true));
        return a;
    }
    static int enabledCount(Context c){
        int count=0;JSONArray sources=sources(c);
        for(int i=0;i<sources.length();i++)if(sources.optJSONObject(i).optBoolean("enabled"))count++;
        return count;
    }
    static JSONObject source(Context c,String packageName){JSONArray s=sources(c);for(int i=0;i<s.length();i++){JSONObject o=s.optJSONObject(i);if(o!=null&&packageName.equals(o.optString("package"))&&o.optBoolean("enabled"))return o;}return null;}
    static synchronized void saveSources(Context c,JSONArray a){prefs(c).edit().putString("sources",a.toString()).commit();}
    static JSONArray drafts(Context c){return array(c,"drafts");}
    static JSONObject draft(Context c,String id){JSONArray a=drafts(c);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&o.optString("id").equals(id))return o;}return null;}
    static String hash(String s){try{byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format(Locale.ROOT,"%02x",x&255));return out.toString();}catch(Exception e){return UUID.randomUUID().toString();}}
    static synchronized String add(Context c,JSONObject d,String fingerprint,boolean notify){
        return add(c,d,fingerprint,notify,null,false);
    }
    static synchronized String add(Context c,JSONObject d,String fingerprint,boolean notify,String event,boolean replay){
        JSONObject seen=object(c,"seen");long now=System.currentTimeMillis();Iterator<String> it=seen.keys();ArrayList<String> old=new ArrayList<>();
        while(it.hasNext()){String k=it.next();if(now-seen.optLong(k)>86400000L)old.add(k);}for(String k:old)seen.remove(k);
        if(FinanceLogic.repeat(seen,fingerprint,now)||(event!=null&&seen.has(event))||
            (replay&&fingerprint!=null&&seen.has(fingerprint)))return null;
        JSONArray a=drafts(c);
        if(a.length()>=200)return null;
        String id=Store.id();Store.put(d,"id",id);Store.put(d,"received",now);a.put(d);
        if(fingerprint!=null)Store.put(seen,fingerprint,now);if(event!=null)Store.put(seen,event,now);
        if(!prefs(c).edit().putString("drafts",a.toString()).putString("seen",seen.toString()).commit())return null;
        if(notify)announce(c,d);
        return id;
    }
    static synchronized void remove(Context c,String id){
        JSONArray a=drafts(c),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&!id.equals(o.optString("id")))out.put(o);}
        prefs(c).edit().putString("drafts",out.toString()).commit();
        c.getSystemService(NotificationManager.class).cancel("finance:"+id,3);
    }
    static boolean listenerAllowed(Context c){
        ComponentName comp=new ComponentName(c,PaymentNotificationListener.class);
        if(Build.VERSION.SDK_INT>=27)return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(comp);
        String v=Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");
        if(v!=null)for(String s:v.split(":"))if(comp.equals(ComponentName.unflattenFromString(s)))return true;return false;
    }
    static void channel(Context c){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Catatan transaksi & makan",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Usulan pencatatan finansial dan pengingat makan");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    static boolean canNotify(Context c){return Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;}
    static void announce(Context c,JSONObject d){
        channel(c);if(!Reminders.canPost(c,CHANNEL))return;
        String id=d.optString("id");Intent i=new Intent(c,MainActivity.class).setData(Uri.parse("lifeos://finance/"+id)).putExtra("tab",2).putExtra("draftId",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        long a=d.optLong("amount");String text=(a>0?Logic.money(a)+" • ":"")+"Buka untuk cek dan catat";
        Notification publicNotice=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("Bagus Life OS").setContentText("Ada usulan transaksi").build();
        Notification n=new Notification.Builder(c,CHANNEL).setLocalOnly(true).setPublicVersion(publicNotice).setSmallIcon(R.drawable.ic_notice).setContentTitle("Usulan transaksi · "+d.optString("source")).setContentText(text).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(pi).addAction(new Notification.Action.Builder(null,"Tinjau",pi).build()).build();
        c.getSystemService(NotificationManager.class).notify("finance:"+id,3,n);
    }
}
