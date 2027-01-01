package id.alexander.lifeos;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.json.JSONObject;

/** Fixed public addresses, no key, no account and no holdings in any request. */
final class PriceClient {
    private PriceClient(){}
    static final int JOB=61030,MAX_BODY=2*1024*1024;
    private static final Object LOCK=new Object();
    private static boolean busy;
    private static final List<Runnable> waiting=new ArrayList<>();

    static void schedule(Context c,boolean reset){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(!PriceStore.online(c)){js.cancel(JOB);return;}
        if(!reset&&js.getPendingJob(JOB)!=null)return;
        // Around 08.00 WIB. Android may delay it until a network and battery window is available.
        js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,PriceJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setMinimumLatency(PriceLogic.untilMorning(Instant.now())).setPersisted(true).build());
    }
    private static boolean permitted(Context c,String url){
        if(!PriceStore.online(c)||!PriceLogic.allowed(url))return false;
        Set<String> off=PriceStore.off(c);
        for(int i=0;i<PriceLogic.URLS.length;i++)if(PriceLogic.URLS[i].equals(url))return !off.contains(PriceLogic.SOURCES[i]);
        return PriceLogic.BTC_MIRROR.equals(url)&&!off.contains(PriceLogic.B);
    }
    private static PriceLogic.Resp get(Context c,String url)throws IOException{
        // Checked again for every request, so switching off also stops a running round.
        if(!permitted(c,url))throw new IOException("off");
        HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();
        try{
            h.setInstanceFollowRedirects(false);h.setConnectTimeout(10000);h.setReadTimeout(15000);
            h.setRequestProperty("User-Agent","Bagus-Life-OS");h.setRequestProperty("Accept","application/json");
            int status=h.getResponseCode();String retry=h.getHeaderField("Retry-After");
            if(status!=200)return new PriceLogic.Resp(status,"",retry);
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
            try(InputStream in=h.getInputStream()){
                while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BODY)throw new IOException("large");out.write(buf,0,n);}
            }
            return new PriceLogic.Resp(200,new String(out.toByteArray(),StandardCharsets.UTF_8),retry);
        }finally{h.disconnect();}
    }
    /** Runs one round. Callers that arrive while it runs share its result. */
    static void refresh(Context context,Runnable done){
        Context c=context.getApplicationContext();
        synchronized(LOCK){
            if(done!=null)waiting.add(done);
            if(busy)return;
            busy=true;
        }
        new Thread(()->{
            try{
                JSONObject ledger=new Store(c).data;Set<String> wanted=PriceStore.online(c)?PriceLogic.wanted(ledger,PriceStore.off(c)):new HashSet<>();
                if(!wanted.isEmpty())PriceStore.finish(c,PriceLogic.refresh(PriceStore.read(c),wanted,url->get(c,url),Thread::sleep,Instant::now));
            }catch(InterruptedException e){Thread.currentThread().interrupt();}
            catch(RuntimeException ignored){/* The last valid prices stay in place. */}
            finally{
                List<Runnable> all;synchronized(LOCK){busy=false;all=new ArrayList<>(waiting);waiting.clear();}
                for(Runnable r:all)r.run();
            }
        },"lifeos-prices").start();
    }
    static boolean busy(){synchronized(LOCK){return busy;}}
    static boolean due(Context c,JSONObject ledger){
        return PriceStore.online(c)&&PriceLogic.due(PriceStore.read(c),PriceLogic.wanted(ledger,PriceStore.off(c)),Instant.now());
    }
}
