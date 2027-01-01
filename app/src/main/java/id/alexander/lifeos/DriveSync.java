package id.alexander.lifeos;

import android.accounts.Account;
import android.app.job.*;
import android.content.*;
import android.security.keystore.*;
import android.net.*;
import com.google.android.gms.auth.api.identity.*;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.tasks.Tasks;
import java.io.*;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import static id.alexander.lifeos.DriveLogic.*;

/** All account transitions and transfers run on one worker, UI never waits for network I/O. */
final class DriveSync {
    static final ExecutorService QUEUE=Executors.newSingleThreadExecutor();
    static final int NOW=8611,DAILY=8612;
    static final String ALIAS="lifeos.drive.wrap.1";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("drive_state",0);}
    static AuthorizationRequest request(String email){
        return AuthorizationRequest.builder().setAccount(new Account(email,"com.google"))
            .setRequestedScopes(Collections.singletonList(new Scope(DriveApi.SCOPE))).build();
    }
    static SecretKey localKey(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new Problem("Kunci lokal hilang. Pulihkan dengan kode.");
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static void checkOwner(Context c,DriveApi api)throws Problem{
        String owner=prefs(c).getString("owner","");
        if(!owner.isEmpty()&&!api.owner.equals(owner))throw new Problem("Data HP ini terikat ke akun lain. Pilih akun asal.");
    }
    static void bind(Context c,DriveApi api,String parent,byte[] key)throws Exception{
        checkOwner(c,api);
        if(prefs(c).getBoolean("restoring",false))throw new Problem("Pemulihan belum selesai.");
        String wrapped=encode(seal(localKey(true),api.owner,key));
        if(!prefs(c).edit().putString("owner",api.owner).putString("email",api.email)
            .putString("parent",parent).putString("key",wrapped).putBoolean("active",true)
            .remove("hash").putString("status","Menunggu pencadangan").commit())
            throw new Problem("Pengaturan akun gagal disimpan.");
        schedule(c,false);schedule(c,true);
    }
    static void pause(Context c){
        prefs(c).edit().putBoolean("active",false).remove("key").putString("status","Pencadangan mati").commit();
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        jobs.cancel(NOW);jobs.cancel(DAILY);
    }
    static byte[] snapshot(Context c)throws Exception{
        synchronized(FinanceInbox.class){
            return payload(new Store(c).data,BackupStore.finance(c),PriceStore.read(c));
        }
    }
    static boolean networkAllowed(Context c){
        ConnectivityManager net=c.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n=net.getNetworkCapabilities(net.getActiveNetwork());
        return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&
            (!prefs(c).getBoolean("wifi",false)||n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI));
    }
    static void schedule(Context c,boolean daily){
        SharedPreferences p=prefs(c);if(!p.getBoolean("active",false))return;
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        JobInfo.Builder b=new JobInfo.Builder(daily?DAILY:NOW,new ComponentName(c,DriveJob.class))
                .setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        if(android.os.Build.VERSION.SDK_INT>=28&&p.getBoolean("wifi",false)){
            b.setRequiredNetwork(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build());
        }
        if(daily)b.setPeriodic(TimeUnit.DAYS.toMillis(1));
        else b.setMinimumLatency(300000).setBackoffCriteria(300000,JobInfo.BACKOFF_POLICY_EXPONENTIAL);
        try{jobs.schedule(b.build());}catch(RuntimeException e){
            p.edit().putString("status","Jadwal tertunda. Gunakan Cadangkan sekarang.").apply();
        }
    }
    static void changed(Context c){
        if(!prefs(c).getBoolean("active",false))return;
        prefs(c).edit().putString("status","Perubahan lokal menunggu pencadangan").apply();
        schedule(c,false);
    }
    static boolean sync(Context c){
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("active",false))return false;
        boolean retry=false;String result;
        try{
            if(p.getBoolean("restoring",false))throw new Problem("Pemulihan belum selesai.");
            if(!networkAllowed(c))throw new Problem(p.getBoolean("wifi",false)?"Menunggu Wi-Fi":"Menunggu internet",true);
            AuthorizationResult auth=Tasks.await(Identity.getAuthorizationClient(c)
                .authorize(request(p.getString("email",""))),40,TimeUnit.SECONDS);
            if(auth.hasResolution())throw new Problem("Sambungkan kembali akun Google.");
            DriveApi api=new DriveApi(auth.getAccessToken());
            checkOwner(c,api);
            String parent=p.getString("parent","");
            guard(p.getString("owner",""),api.owner,parent,chain(api.list()));
            byte[] data=snapshot(c);
            String digest=hash(data);
            if(!digest.equals(p.getString("hash",""))){
                if(!networkAllowed(c))throw new Problem("Menunggu jaringan yang dipilih.",true);
                byte[] key=open(localKey(false),api.owner,Base64.getUrlDecoder().decode(p.getString("key","")));
                String id=publish(api,api.owner,parent,key,data);
                if(!p.edit().putString("parent",id).putString("hash",digest)
                    .putLong("last",System.currentTimeMillis()).commit())throw new Problem("Periksa salinan Drive.");
            }
            result="Tercadangkan";
            if(!hash(snapshot(c)).equals(digest)){result="Ada perubahan baru. Menunggu pencadangan.";retry=true;}
        }catch(Problem e){result=e.getMessage();retry=e.retry;}
        catch(IOException|TimeoutException e){result="Koneksi terputus. Akan dicoba lagi.";retry=true;}
        catch(ExecutionException e){result="Periksa layanan Google dan sambungkan kembali.";}
        catch(Exception e){result="Cadangan tertunda. Periksa data atau pulihkan dengan kode.";}
        p.edit().putString("status",result).apply();
        return retry;
    }
}
