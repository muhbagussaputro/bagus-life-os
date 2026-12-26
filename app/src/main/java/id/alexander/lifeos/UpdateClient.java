package id.alexander.lifeos;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

final class UpdateClient {
    static final String PREF="update_only",CHANNEL="app_updates",KEY="bagus_life_os_update_token_v1";
    static final int JOB=61020,NOTICE=61021;
    static final int MAX_METADATA=1024*1024;
    static final Object DOWNLOAD_LOCK=new Object();
    static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    static boolean auto(Context c){return prefs(c).getBoolean("auto",true);}
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(!auto(c)){js.cancel(JOB);return;}
        if(js.getPendingJob(JOB)==null)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(24*60*60*1000L).build());
    }
    static void setAuto(Context c,boolean on){prefs(c).edit().putBoolean("auto",on).apply();schedule(c);if(!on)c.getSystemService(NotificationManager.class).cancel(NOTICE);}
    static String installed(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){throw new IllegalStateException("Versi aplikasi tidak dapat diperiksa.");}}
    static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;}
    static Signature[] signers(PackageInfo p){return Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;}
    static SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(KEY))return (SecretKey)ks.getKey(KEY,null);
        if(!create)throw new Exception("Kunci token hilang.");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return g.generateKey();
    }
    static boolean hasToken(Context c){return prefs(c).contains("token_enc");}
    static void setToken(Context c,String token)throws Exception{
        if(token==null||token.isEmpty()){prefs(c).edit().remove("token_enc").remove("token_iv").remove("last_check").apply();return;}
        if(!token.matches("github_pat_[A-Za-z0-9_]{20,255}"))throw new Exception("Gunakan fine-grained personal access token GitHub (github_pat_...).");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        prefs(c).edit().putString("token_enc",Base64.encodeToString(cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP)).putString("token_iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).remove("last_check").apply();
    }
    static String token(Context c)throws Exception{
        if(!hasToken(c))return "";
        try{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(prefs(c).getString("token_iv",""),Base64.NO_WRAP)));return new String(cipher.doFinal(Base64.decode(prefs(c).getString("token_enc",""),Base64.NO_WRAP)),StandardCharsets.UTF_8);}
        catch(Exception e){throw new Exception("Token tidak bisa dibuka. Hapus token lalu masukkan kembali.");}
    }
    static HttpURLConnection request(String start,String token,String accept)throws Exception{
        String url=start;
        for(int n=0;n<6;n++){
            if(!UpdateLogic.allowed(url))throw new Exception("Alamat unduhan bukan HTTPS GitHub yang diizinkan.");
            HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();
            h.setInstanceFollowRedirects(false);h.setConnectTimeout(12000);h.setReadTimeout(20000);
            h.setRequestProperty("User-Agent","Bagus-Life-OS-Updater");h.setRequestProperty("Accept",accept);
            if(UpdateLogic.sendToken(url)){
                h.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
                if(!token.isEmpty())h.setRequestProperty("Authorization","Bearer "+token);
            }
            int status;
            try{status=h.getResponseCode();}catch(IOException e){h.disconnect();throw new Exception("Tidak dapat terhubung ke GitHub.");}
            if(status==301||status==302||status==303||status==307||status==308){
                String next=h.getHeaderField("Location");h.disconnect();if(next==null)throw new Exception("Redirect GitHub tidak valid.");url=new URL(new URL(url),next).toString();continue;
            }
            if(status==200)return h;
            h.disconnect();
            if(status==404)throw new Exception("Repo atau rilis publik belum tersedia.");
            if(status==401||status==403)throw new Exception("Akses GitHub ditolak atau batas permintaan tercapai. Coba lagi nanti.");
            throw new Exception("GitHub mengembalikan status "+status+".");
        }
        throw new Exception("Terlalu banyak redirect unduhan.");
    }
    static UpdateLogic.Release check(Context c)throws Exception{
        HttpURLConnection h=request(UpdateLogic.API+"/releases/latest","","application/vnd.github+json");
        try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;long total=0;
            while((n=in.read(buf))!=-1){total+=n;if(total>MAX_METADATA)throw new Exception("Metadata terlalu besar.");out.write(buf,0,n);}
            return UpdateLogic.parse(new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)),installed(c));
        }finally{h.disconnect();}
    }
    static File readyFile(Context c){return new File(c.getCacheDir(),"update-ready.apk");}
    static PackageInfo verify(Context c,File file,String expected)throws Exception{
        if(!file.isFile()||file.length()<=0||file.length()>UpdateLogic.MAX_APK)throw new Exception("File APK tidak tersedia.");
        PackageManager pm=c.getPackageManager();
        PackageInfo current=pm.getPackageInfo(c.getPackageName(),flags()),next=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags());
        if(next==null||!c.getPackageName().equals(next.packageName))throw new Exception("Identitas paket APK berbeda.");
        if(code(next)<=code(current)||UpdateLogic.compare(next.versionName,current.versionName)<=0)throw new Exception("Versi APK tidak lebih baru.");
        if(expected!=null&&!expected.equals(next.versionName))throw new Exception("Versi APK tidak cocok dengan rilis.");
        Signature[] a=signers(current),b=signers(next);
        if(a==null||b==null||a.length!=1||b.length!=1||!Arrays.equals(a[0].toByteArray(),b[0].toByteArray()))throw new Exception("Tanda tangan APK tidak cocok. Instalasi diblokir.");
        return next;
    }
    interface Progress{void update(int percent);}
    static void download(Context c,UpdateLogic.Release release,Progress progress)throws Exception{
        synchronized(DOWNLOAD_LOCK){
            File partial=new File(c.getCacheDir(),"update-partial.apk");partial.delete();
            HttpURLConnection h=request("https://github.com/"+UpdateLogic.REPO+"/releases/download/v"+release.version+"/Bagus-Life-OS-v"+release.version+".apk","","application/octet-stream");
            try{
                if(h.getContentType()!=null&&h.getContentType().contains("json"))throw new Exception("Server tidak mengirim file APK. Periksa izin rilis.");
                MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;int prev=-1;
                try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(partial)){
                    byte[] buf=new byte[32768];int n;
                    while((n=in.read(buf))!=-1){total+=n;if(total>release.size||total>UpdateLogic.MAX_APK)throw new Exception("Ukuran APK melebihi metadata.");out.write(buf,0,n);md.update(buf,0,n);int p=(int)(100*total/release.size);if(p!=prev){progress.update(p);prev=p;}}
                    out.getFD().sync();
                }
                if(total!=release.size)throw new Exception("Unduhan belum utuh.");
                StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                if(!UpdateLogic.shaMatches(release.digest,hex.toString()))throw new Exception("Checksum APK tidak cocok.");
                verify(c,partial,release.version);
                File f=readyFile(c);if(f.exists()&&!f.delete())throw new Exception("Unduhan lama tidak dapat diganti.");
                if(!partial.renameTo(f))throw new Exception("Tidak bisa menyimpan APK.");
            }finally{h.disconnect();partial.delete();}
        }
    }
    static void install(Activity a)throws Exception{
        verify(a,readyFile(a),null);
        if(!a.getPackageManager().canRequestPackageInstalls()){
            a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
            return;
        }
        Intent i=new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.parse("content://id.alexander.lifeos.updates/update.apk"),"application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(i);
    }
    static void notifyAvailable(Context c,UpdateLogic.Release r){
        if(!auto(c)||r==null||!c.getSystemService(NotificationManager.class).areNotificationsEnabled())return;
        if(r.version.equals(prefs(c).getString("notified","")))return;
        NotificationManager m=c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(CHANNEL,"Pembaruan aplikasi",NotificationManager.IMPORTANCE_DEFAULT));
        Intent i=new Intent(c,MainActivity.class).putExtra("tab",4).putExtra("updateCheck",true);
        PendingIntent pi=PendingIntent.getActivity(c,NOTICE,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try{m.notify(NOTICE,new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notice).setContentTitle("Pembaruan Bagus Life OS").setContentText("Versi "+r.version+" tersedia. Ketuk untuk memeriksa dan memasang.").setContentIntent(pi).setAutoCancel(true).build());prefs(c).edit().putString("notified",r.version).apply();}catch(SecurityException ignored){}
    }
}
