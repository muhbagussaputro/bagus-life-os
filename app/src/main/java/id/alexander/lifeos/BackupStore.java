package id.alexander.lifeos;
import android.app.NotificationManager;
import android.content.*;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Coordinates ledger and isolated finance prefs; checkpoints before import. */
final class BackupStore {
    static JSONObject finance(Context c)throws Exception{
        JSONObject f=new JSONObject().put("sources",FinanceInbox.sources(c)).put("drafts",FinanceInbox.drafts(c)).put("mealNoCost",FinanceInbox.object(c,"mealNoCost"));
        for(int i=0;i<2;i++){f.put("mealTime"+i,MealReminders.time(c,i));f.put("mealEnabled"+i,MealReminders.enabled(c,i));}
        return f;
    }
    static JSONObject snapshot(Context c,Store s)throws Exception{
        synchronized(FinanceInbox.class){s.reload();return BackupLogic.archive(s.data,finance(c),PriceStore.read(c));}
    }
    static byte[] bytes(JSONObject doc)throws Exception{
        byte[] b=doc.toString(2).getBytes(StandardCharsets.UTF_8);
        if(b.length>BackupLogic.LIMIT)throw new IOException("Cadangan melebihi batas 8 MB.");
        return b;
    }
    static BackupLogic.Data read(InputStream in)throws Exception{
        if(in==null)throw new IOException("File tidak terbaca.");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>BackupLogic.LIMIT)throw new IOException("File cadangan terlalu besar.");out.write(buf,0,n);}
        return BackupLogic.parse(new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)));
    }
    static AtomicFile checkpoint(Context c){return new AtomicFile(new File(c.getFilesDir(),"before_import.json"));}
    static boolean hasCheckpoint(Context c){return checkpoint(c).getBaseFile().isFile();}
    static void saveCheckpoint(Context c,JSONObject doc)throws Exception{
        byte[] b=bytes(doc);AtomicFile f=checkpoint(c);FileOutputStream out=null;
        try{out=f.startWrite();out.write(b);f.finishWrite(out);}catch(Exception e){if(out!=null)f.failWrite(out);throw new IOException("Cadangan pemulihan sebelum impor gagal dibuat.");}
    }
    static BackupLogic.Data readCheckpoint(Context c)throws Exception{try(InputStream in=checkpoint(c).openRead()){return read(in);}}
    static boolean writeFinance(Context c,JSONObject f,boolean capture,String seen)throws Exception{
        SharedPreferences.Editor e=FinanceInbox.prefs(c).edit().putString("sources",f.getJSONArray("sources").toString()).putString("drafts",f.getJSONArray("drafts").toString()).putString("mealNoCost",f.getJSONObject("mealNoCost").toString()).putString("seen",seen).putBoolean("capture",capture);
        for(int i=0;i<2;i++){e.putString("mealTime"+i,f.getString("mealTime"+i));e.putBoolean("mealEnabled"+i,f.getBoolean("mealEnabled"+i));}
        return e.commit();
    }
    static void apply(Context c,Store s,BackupLogic.Data incoming)throws Exception{
        apply(c,s,incoming,false);
    }
    static void rollback(Context c)throws Exception{
        BackupLogic.Data before=readCheckpoint(c);
        Store store=new Store(c);
        store.data=before.ledger;
        if(!store.save()||!writeFinance(c,before.finance,false,"{}")||!PriceStore.replace(c,before.prices))
            throw new IOException();
        Reminders.scheduleAll(c,store);
        MealReminders.scheduleAll(c);
    }
    static void apply(Context c,Store s,BackupLogic.Data incoming,boolean cloud)throws Exception{
        if(DriveSync.prefs(c).getBoolean("restoring",false))throw new IOException("Buka ulang aplikasi untuk menyelesaikan pemulihan.");
        JSONArray oldHabits, oldDrafts;
        synchronized(FinanceInbox.class){
            s.reload();JSONObject old=BackupLogic.archive(s.data,finance(c),PriceStore.read(c));BackupLogic.Data before=BackupLogic.parse(old);
            // A legacy import keeps the existing notification sources and inbox.
            // Keep their custom wallet definitions without carrying over balances.
            if(incoming.legacy){
                JSONObject catalog=before.ledger.optJSONObject("catalog");
                if(catalog!=null&&!incoming.ledger.has("catalog"))incoming.ledger.put("catalog",catalog);
                BackupLogic.archive(incoming.ledger,before.finance);
            }
            oldHabits=before.ledger.getJSONArray("habits");oldDrafts=before.finance.getJSONArray("drafts");
            boolean capture=FinanceInbox.capture(c);String seen=FinanceInbox.prefs(c).getString("seen","{}");
            saveCheckpoint(c,old);
            if(cloud&&!DriveSync.prefs(c).edit().putBoolean("restoring",true).commit())throw new IOException();
            try{
                s.data=incoming.ledger;
                if(!s.save())throw new IOException("Data gagal disimpan.");
                if(!incoming.legacy&&!writeFinance(c,incoming.finance,false,"{}"))throw new IOException("Pengaturan gagal disimpan.");
                if(!PriceStore.replace(c,incoming.prices))throw new IOException("Riwayat harga gagal disimpan.");
            }catch(Exception e){
                s.data=before.ledger;boolean restored=s.save();
                if(!incoming.legacy)restored=writeFinance(c,before.finance,capture,seen)&&restored;
                restored=PriceStore.replace(c,before.prices)&&restored;
                if(cloud&&restored)DriveSync.prefs(c).edit().remove("restoring").commit();
                throw new IOException(restored?"Impor gagal; data sebelumnya dipulihkan.":"Impor gagal. Gunakan pemulihan sebelum impor.",e);
            }
        }
        if(cloud&&!DriveSync.prefs(c).edit().remove("restoring").commit())throw new IOException();
        for(int i=0;i<oldHabits.length();i++)Reminders.cancel(c,oldHabits.optJSONObject(i).optString("id"));
        if(!incoming.legacy){NotificationManager nm=c.getSystemService(NotificationManager.class);for(int i=0;i<oldDrafts.length();i++)nm.cancel("finance:"+oldDrafts.optJSONObject(i).optString("id"),3);}
        Reminders.scheduleAll(c,s);MealReminders.scheduleAll(c);
    }
}
