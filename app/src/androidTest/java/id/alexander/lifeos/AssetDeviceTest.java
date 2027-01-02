package id.alexander.lifeos;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.*;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.json.*;

/**
 * Taps through Uang → Aset on an emulator with synthetic data. No test library is needed.
 * It overwrites app data, so it refuses to start on anything that is not an emulator.
 * adb shell am instrument -w -e step seed|ui|kept|live|midnight|offline|big|chart id.alexander.lifeos.test/id.alexander.lifeos.AssetDeviceTest
 */
public class AssetDeviceTest extends Instrumentation {
    private MainActivity a;private int passed;private String step;private final StringBuilder log=new StringBuilder();
    @Override public void onCreate(Bundle b){super.onCreate(b);step=b.getString("step","ui");start();}
    @Override public void onStart(){
        Bundle out=new Bundle();
        try{
            if(!Build.FINGERPRINT.contains("generic")&&!Build.HARDWARE.matches("ranchu|goldfish"))throw new AssertionError("Hanya untuk emulator.");
            if(step.equals("dashboard"))dashboard();else if(step.equals("payments"))payments();else if(step.equals("seed"))seed();else if(step.equals("ui"))ui();else if(step.equals("kept"))kept();else if(step.equals("live"))live();else if(step.equals("offline"))offline();else if(step.equals("midnight"))midnight();else if(step.equals("big"))big();else if(step.equals("chart"))chart();else throw new AssertionError(step);
            log.append("TOTAL ").append(passed).append(" passed\n");
        }catch(Throwable t){StringWriter w=new StringWriter();t.printStackTrace(new PrintWriter(w));log.append("GAGAL ").append(w);if(a!=null)try{log.append("Layar: ").append(words());shot("gagal");}catch(Throwable ignored){}}
        out.putString(REPORT_KEY_STREAMRESULT,"\n"+log);finish(log.indexOf("GAGAL")<0?Activity.RESULT_OK:Activity.RESULT_CANCELED,out);
    }
    private void ok(boolean v,String s){if(!v)throw new AssertionError(s);passed++;log.append("PASS ").append(s).append('\n');}
    private Context ctx(){return getTargetContext();}
    private interface Get<T>{T on()throws Exception;}
    private <T> T main(Get<T> g){
        Object[] r=new Object[2];runOnMainSync(()->{try{r[0]=g.on();}catch(Throwable t){r[1]=t;}});
        if(r[1]!=null)throw new RuntimeException((Throwable)r[1]);@SuppressWarnings("unchecked") T t=(T)r[0];return t;
    }
    private void open(){a=(MainActivity)startActivitySync(new Intent(ctx(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));waitForIdleSync();}

    // ----------------------------------------------------------- view driver
    private List<View> windows()throws Exception{
        Class<?> c=Class.forName("android.view.WindowManagerGlobal");Object g=c.getMethod("getInstance").invoke(null);Field f=c.getDeclaredField("mViews");f.setAccessible(true);
        List<View> out=new ArrayList<>();for(Object v:(List<?>)f.get(g))if(((View)v).isShown())out.add((View)v);return out;
    }
    private static void walk(View v,List<View> out){if(!v.isShown())return;out.add(v);if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)walk(((ViewGroup)v).getChildAt(i),out);}
    private List<View> top()throws Exception{
        List<View> w=windows(),out=new ArrayList<>();
        // Toasts are windows too; skip roots without anything to tap.
        for(int i=w.size()-1;i>=0;i--){out.clear();walk(w.get(i),out);for(View v:out)if(v.isClickable())return out;}
        return out;
    }
    private String words(){return main(()->{StringBuilder s=new StringBuilder();for(View v:top())if(v instanceof TextView&&((TextView)v).getText().length()>0)s.append(((TextView)v).getText()).append(" | ");return s.toString();});}
    private boolean has(String t){return words().contains(t);}
    private View find(String t)throws Exception{
        View part=null;
        for(View v:top()){
            String s=v instanceof TextView?((TextView)v).getText().toString():"",d=v.getContentDescription()==null?"":v.getContentDescription().toString();
            if(s.equals(t)||d.equals(t))return v;if(part==null&&(s.startsWith(t)||d.startsWith(t)))part=v;
        }
        return part;
    }
    private void tap(String t){
        for(int n=0;;n++){
            boolean done=main(()->{
                View v=find(t);if(v==null)return false;
                for(View p=v;p!=null;p=p.getParent() instanceof View?(View)p.getParent():null){
                    if(p.getParent() instanceof AdapterView&&!(p.getParent() instanceof Spinner)){AdapterView<?> l=(AdapterView<?>)p.getParent();int i=l.getPositionForView(p);l.performItemClick(p,i,l.getItemIdAtPosition(i));return true;}
                    if(p.isClickable()&&p.isEnabled()){p.performClick();return true;}
                }
                return false;
            });
            waitForIdleSync();if(done){SystemClock.sleep(250);return;}
            if(n==20)throw new AssertionError("Tidak ada: "+t);SystemClock.sleep(250);
        }
    }
    private void type(int index,String value){main(()->{int n=0;for(View v:top())if(v instanceof EditText&&n++==index){((EditText)v).setText(value);return null;}throw new AssertionError("Isian "+index);});waitForIdleSync();}
    /** Draws the windows directly. The system screenshot service hangs on emulators without hardware acceleration. */
    private void shot(String name)throws Exception{
        waitForIdleSync();SystemClock.sleep(400);
        Bitmap b=main(()->{
            android.util.DisplayMetrics m=ctx().getResources().getDisplayMetrics();List<View> w=windows();View base=w.get(0).getRootView();
            Bitmap x=Bitmap.createBitmap(Math.max(m.widthPixels,base.getWidth()),Math.max(m.heightPixels,base.getHeight()),Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c=new android.graphics.Canvas(x);
            for(int i=0;i<w.size();i++){
                View v=w.get(i);int[] at=new int[2];v.getLocationOnScreen(at);if(i>0&&v.getWidth()>m.widthPixels/2)c.drawColor(0x8f000000);
                c.save();c.translate(at[0],at[1]);v.draw(c);c.restore();
            }
            return x;
        });
        try(FileOutputStream o=new FileOutputStream(new File(ctx().getFilesDir(),"shot-"+name+".png"))){b.compress(Bitmap.CompressFormat.PNG,90,o);}
    }
    private JSONObject data(){return new Store(ctx()).data;}
    private long wallet(String w){return FinanceLogic.wallets(data()).get(w);}
    private int rows(){return data().optJSONArray("transactions").length();}
    /** Every control on screen must be at least 48 dp high, and no word may be cut off. */
    private void sizes(String where){
        String bad=main(()->{
            float d=ctx().getResources().getDisplayMetrics().density;StringBuilder s=new StringBuilder();
            for(View v:top()){
                boolean button=v.isClickable()&&(v.hasOnClickListeners()||v instanceof CompoundButton);
                if(button&&(v.getHeight()<48*d-1||v.getWidth()<48*d-1))s.append(v.getContentDescription()).append(v instanceof TextView?((TextView)v).getText():"").append(' ').append(v.getWidth()/d).append('x').append(v.getHeight()/d).append("; ");
                if(v instanceof TextView&&((TextView)v).getLayout()!=null){android.text.Layout l=((TextView)v).getLayout();for(int i=0;i<l.getLineCount();i++)if(l.getEllipsisCount(i)>0||l.getLineMax(i)>l.getWidth()+1)s.append("terpotong: ").append(((TextView)v).getText()).append("; ");}
            }
            return s.toString();
        });
        ok(bad.isEmpty(),where+": sentuhan 48 dp, teks utuh "+bad);
    }

    // ---------------------------------------------------------------- steps
    private static final String BRI="BRI / BRImo";
    // Use a disposable .uji emulator profile with listener access granted.
    private void dashboard()throws Exception{
        if(!ctx().getPackageName().endsWith(".uji"))throw new AssertionError("Paket uji saja");
        AssetReminder.prefs(ctx()).edit().putBoolean("hide",false).commit();
        JSONObject ledger=Store.defaults().put("opening",2400000);
        String day=Logic.today();
        ledger.getJSONArray("transactions").put(FinanceLogic.json("id","demo","date",day,"type","expense","amount",21500,"category","Umum","account","Cash","note","Contoh"));
        SharedPreferences data=ctx().getSharedPreferences("lifeos",0);
        data.edit().putString("data",ledger.toString()).commit();
        open();
        ok(has("Saldo tersedia")&&has("Rp2.378.500")&&has("Atur anggaran"),"saldo tanpa anggaran");
        ok(has("Belanja")&&has("Jurnal")&&has("Tidur")&&has("Tren"),"empat pintasan");
        JSONObject plan=FinanceLogic.json("fund",2000000,"fixed",0,"day",0,"cap",false,"start",day,"end",LocalDate.now().plusDays(24).toString(),"reserves",new JSONObject());
        ledger.put("dailyBudget",plan);
        main(()->{data.edit().putString("data",ledger.toString()).commit();a.store.reload();a.render();return null;});
        waitForIdleSync();
        ok(has("Sisa belanja hari ini")&&has("Rp58.500")&&has("Rp80.000"),"sisa dan batas harian");
        shot("dashboard");
        tap("Samarkan nominal");
        ok(!has("Rp58.500")&&!has("Rp80.000")&&!has("Rp2.378.500"),"nominal tersembunyi");
        tap("Uang");
        ok(has("Usulan transaksi")&&has("Masuk")&&has("Keluar")&&has("Tempel")&&!has("Rp58.500"),"pintasan uang dan privasi");
        tap("Tampilkan nominal");
        ok(has("Rp58.500")&&has("Rp2.378.500"),"nominal kembali");
        tap("Riwayat transaksi  ↓");
        SystemClock.sleep(600);
        ok(main(()->a.scrollPage.getScrollY()>0),"gulir ke riwayat");
        plan.put("fund",500000);
        main(()->{data.edit().putString("data",ledger.toString()).commit();a.store.reload();a.go(0);return null;});
        waitForIdleSync();
        ok(has("Melebihi batas hari ini")&&has("Rp1.500"),"nominal kelebihan belanja");
        shot("over");
    }
    private void payments()throws Exception{
        Context c=ctx();
        if(!c.getPackageName().endsWith(".uji"))throw new AssertionError("Paket uji saja");
        ok(FinanceInbox.listenerAllowed(c),"akses Android terdeteksi");
        FinanceInbox.channel(c);
        FinanceInbox.prefs(c).edit().clear().commit();
        String before=new Store(c).data.toString();
        FinanceInbox.setCapture(c,true);
        main(()->{PaymentNotificationListener.reconnect(c);return null;});
        long until=SystemClock.elapsedRealtime()+20000;
        while(!PaymentNotificationListener.linked()&&SystemClock.elapsedRealtime()<until)SystemClock.sleep(100);
        ok(PaymentNotificationListener.linked(),"Android menyambungkan layanan uji");
        main(()->{PaymentNotificationListener.test(c);return null;});
        until=SystemClock.elapsedRealtime()+12000;
        while(main(()->PaymentNotificationListener.lastProbe()).startsWith("Menunggu")&&SystemClock.elapsedRealtime()<until)SystemClock.sleep(100);
        ok(main(()->PaymentNotificationListener.lastProbe()).startsWith("Uji berhasil"),"notifikasi simulasi benar-benar diterima");
        ok(FinanceInbox.drafts(c).length()==0,"uji koneksi tanpa transaksi");
        Notification n=new Notification.Builder(c,FinanceInbox.CHANNEL).setSmallIcon(R.drawable.ic_notice)
            .setContentTitle("Successful Payment to Demo Store")
            .setContentText("A payment of Rp34.500 has been paid to your linked account.").build();
        StatusBarNotification row=new StatusBarNotification("com.shopeepay.id","com.shopeepay.id",31,"demo",10000,1,0,n,android.os.Process.myUserHandle(),System.currentTimeMillis());
        class Sample extends PaymentNotificationListener{
            int reads;
            Sample(){attachBaseContext(c);}
            public StatusBarNotification[] getActiveNotifications(){reads++;return new StatusBarNotification[]{row};}
        }
        Sample sample=main(()->{
            Sample t=new Sample();
            t.onListenerConnected();
            t.onListenerDisconnected();
            PaymentNotificationListener.scan(c);
            PaymentNotificationListener.scan(c);
            ok(!PaymentNotificationListener.linked(),"permintaan menunggu sambungan");
            t.onListenerConnected();
            return t;
        });
        until=SystemClock.elapsedRealtime()+10000;
        while(!main(()->PaymentNotificationListener.diagnostic()).contains("Usulan baru 1")&&SystemClock.elapsedRealtime()<until)SystemClock.sleep(100);
        JSONArray drafts=FinanceInbox.drafts(c);
        ok(sample.reads==1&&drafts.length()==1,"dua ketukan menunggu diproses sekali");
        ok(drafts.getJSONObject(0).getLong("amount")==34500&&drafts.getJSONObject(0).getString("type").equals("expense"),"nominal dan jenis benar");
        main(()->{PaymentNotificationListener.scan(c);return null;});
        until=SystemClock.elapsedRealtime()+10000;
        while(!main(()->PaymentNotificationListener.diagnostic()).contains("Sudah dibaca 1")&&SystemClock.elapsedRealtime()<until)SystemClock.sleep(100);
        ok(sample.reads==2&&FinanceInbox.drafts(c).length()==1,"pindai ulang tidak menggandakan");
        main(()->{
            sample.onListenerDisconnected();
            PaymentNotificationListener.scan(c);
            FinanceInbox.setCapture(c,false);
            PaymentNotificationListener.clearDiagnostic();
            sample.onListenerConnected();
            return null;
        });
        ok(sample.reads==2&&"Deteksi mati".equals(PaymentNotificationListener.status(c)),"menonaktifkan deteksi membatalkan permintaan");
        ok(before.equals(new Store(c).data.toString()),"saldo dan jurnal tidak berubah");
    }
    private void seed()throws Exception{
        String today=AssetLogic.wib(Instant.now()).toString();
        JSONObject d=Store.defaults().put("name","Contoh").put("opening",4302000).put("walletOpening",new JSONObject().put(BRI,4302000)).put("weddingTarget",12000000).put("weddingDate",LocalDate.parse(today).plusYears(1).toString());
        d.getJSONArray("transactions").put(FinanceLogic.json("id","bank","type","expense","amount",302000,"date",today,"note","Transfer terdeteksi","category","Umum","account",BRI,"dest",FinanceLogic.UNKNOWN,"channel","Notifikasi","source","BRImo","originId","n1","parser",2));
        d.getJSONObject("journal").put(today,"Jurnal sintetis");
        ok(ctx().getSharedPreferences("lifeos",0).edit().putString("data",d.toString()).commit()&&PriceStore.prefs(ctx()).edit().clear().commit()&&AssetReminder.prefs(ctx()).edit().clear().commit(),"data sintetis siap");
    }
    private void ui()throws Exception{
        open();ok(has("Uang bebas")&&has("Rp4.000.000"),"kartu ringkas di Beranda");main(()->{a.scrollPage.scrollTo(0,a.scrollPage.getChildAt(0).getHeight()/4);return null;});shot("beranda");
        tap("Uang");tap("Aset");sizes("Ringkasan");
        // Buy, link to the payment that already left the wallet, tap Save twice.
        tap("+ Tambah");shot("tambah");sizes("Tambah");tap("Beli. ");type(0,"0,0003");type(1,"300000");ok(has("Terbaca 0,0003 BTC"),"jumlah dibaca ulang");
        tap("Simpan");ok(has("Pilih dompet."),"dompet wajib dipilih");
        tap("Bayar dari");tap(BRI);tap("Biaya, tanggal, catatan");type(2,"2000");shot("beli");sizes("Form beli");
        tap("Simpan");ok(has("Hubungkan ke catatan"),"menawarkan pembayaran yang cocok");tap("Hubungkan ke catatan");ok(has("Rp4.000.000 → Rp4.000.000"),"pratinjau saldo tidak berubah");shot("hubungkan");tap("Hubungkan");
        ok(rows()==1&&wallet(BRI)==4000000&&AssetLogic.book(data()).get("btc|indodax").cost.longValue()==302000,"pembelian terhubung, kas berkurang sekali");
        // Opening gold without touching cash; double tap on Save.
        tap("+ Tambah");tap("Sudah punya. ");tap("Aset, Bitcoin");tap("Emas (g)");tap("Disimpan di");tap("Disimpan sendiri");type(0,"1.250");ok(has("bisa berarti"),"angka 1.250 ditanyakan");type(0,"1,25");
        main(()->{View v=find("Simpan");v.performClick();v.performClick();return null;});waitForIdleSync();
        ok(AssetLogic.root(data()).getJSONArray("tx").length()==2&&wallet(BRI)==4000000,"ketuk ganda hanya satu catatan, kas tetap");
        ok(has("Subtotal · 2 aset belum dinilai")&&has("Belum dinilai"),"tanpa harga bukan nol");shot("subtotal");
        // Manual prices from the watch list.
        tap("Pantauan");price("Bitcoin","5000000000");price("Emas","2000000");shot("pantauan");sizes("Pantauan");
        ok(!PriceStore.online(ctx()),"harga online mati sejak awal");
        tap("Ringkasan");basis("Bitcoin");basis("Emas");
        ok(has("Total aset tercatat")&&has("Rp8.000.000"),"total Rp8.000.000");shot("ringkasan");
        // Reserve Rp3.000.000 and all the gold.
        tap("Tujuan");tap("Cadangkan");type(0,"3000000");shot("cadangkan");tapLast("Cadangkan");ok(has("25% tunai"),"25% tunai");
        tap("Cadangkan");tap("Dari, ");tap("Emas · Disimpan sendiri");type(0,"1,25");tapLast("Cadangkan");
        ok(has("45,8%")&&has("Rp9.000.000")&&wallet(BRI)==4000000&&rows()==1,"45,8% dengan emas, tanpa pengeluaran");tap("Rincian");shot("tujuan");sizes("Tujuan");
        tap("Ringkasan");ok(has("Rp1.000.000")&&has("Rp3.000.000"),"uang bebas dan cadangan");
        // Selling reserved gold needs consent.
        tap("+ Tambah");tap("Jual. ");tap("Aset, Bitcoin");tap("Emas (g)");tap("Dari");tap("Disimpan sendiri");type(0,"0,25");type(1,"500000");tap("Masuk ke");tap(BRI);tap("Simpan");
        ok(has("Lepas cadangan?")||main(()->{for(View v:top())if(v instanceof TextView&&((TextView)v).getText().toString().contains("Yang perlu dilepas"))return true;return false;}),"jual emas cadangan meminta persetujuan");shot("lepas");tap("Lepas, cadangkan hasilnya");
        ok(wallet(BRI)==4500000&&AssetLogic.reserved(data(),"wedding").get("kas|"+BRI).longValue()==3500000,"hasil jual tetap untuk nikah");
        tap("Emas · ");shot("detail");sizes("Detail");ok(has("Belum diketahui")&&has("Belum lengkap"),"modal tidak diketahui ditandai");tap("Tutup");
        // The bank-side row opens the same transaction.
        tap("Catatan uang");ok(has("Pembelian aset")&&has("Penjualan aset"),"jenis baru di riwayat uang");shot("riwayat");
        // Eye button.
        tap("Aset");tap("Samarkan nominal");for(String s:new String[]{"Ringkasan","Tujuan","Catatan uang","Beranda"}){tap(s);ok(!words().matches("(?s).*Rp[0-9].*"),"nominal tersamar di "+s);if(s.equals("Catatan uang"))tap("Aset");}
        shot("samar");tap("Uang");tap("Aset");tap("Ringkasan");tap("Emas · ");ok(words().contains("Rp•••••")&&words().contains("••• g")&&!words().contains("| 1 g |"),"detail ikut tersamar");tap("Tutup");tap("Beranda");tap("Tampilkan nominal");
        // Private notice.
        AssetReminder.set(ctx(),"day",7,"20:00");ok(AssetReminder.post(ctx()),"pengingat terkirim");SystemClock.sleep(700);
        Notification n=null;for(StatusBarNotification s:ctx().getSystemService(NotificationManager.class).getActiveNotifications())if("assets".equals(s.getTag()))n=s.getNotification();
        ok(n!=null&&n.extras.getCharSequence(Notification.EXTRA_TEXT).toString().equals(AssetReminder.TEXT)&&!(n.extras.toString()+n.publicVersion.extras.toString()).contains("Rp")&&n.visibility==Notification.VISIBILITY_PRIVATE,"teks notifikasi tanpa nominal");
        // Offline mode asks nobody.
        String before=PriceStore.read(ctx()).toString();long rx=TrafficStats(ctx());refresh();ok(PriceStore.read(ctx()).toString().equals(before)&&TrafficStats(ctx())==rx,"harga mati tidak membuka koneksi");
        // Full backup and restore on the phone's own storage.
        Store s=new Store(ctx());JSONObject doc=BackupStore.snapshot(ctx(),s);String was=s.data.toString();
        BackupLogic.Data in=BackupLogic.parse(new JSONObject(new String(BackupStore.bytes(doc),"UTF-8")));ok(doc.getInt("version")==3&&in.summary().contains("Transaksi aset: 3"),"pratinjau cadangan");
        Store.put(s.data,"assets",AssetLogic.empty());Store.put(s.data,"transactions",new JSONArray());s.save();PriceStore.write(ctx(),new JSONObject());BackupStore.apply(ctx(),s,in);
        ok(data().getJSONArray("transactions").length()==2&&AssetLogic.summary(data(),PriceStore.read(ctx())).total().compareTo(AssetLogic.summary(new JSONObject(was),new JSONObject(before)).total())==0&&data().getJSONObject("journal").length()==1,"pulih penuh, jurnal tetap");
        main(()->{a.recreate();return null;});SystemClock.sleep(1500);waitForIdleSync();ok(!data().optString("name").isEmpty(),"aplikasi bertahan setelah layar dibuat ulang");
    }
    private void price(String name,String value){tap(name+". Buka pilihan harga");tap("Catat harga");type(0,value);tap("Simpan harga");}
    private void basis(String name){tap(name+" · ");tap("Pakai harga manual");tap("Tutup");}
    private void tapLast(String t){main(()->{View last=null;for(View v:top())if(v instanceof Button&&((Button)v).getText().toString().equals(t))last=v;if(last==null)throw new AssertionError(t);last.performClick();return null;});waitForIdleSync();SystemClock.sleep(300);}
    private static long TrafficStats(Context c){return Math.max(0,android.net.TrafficStats.getUidTxBytes(c.getApplicationInfo().uid));}
    private void refresh()throws Exception{java.util.concurrent.CountDownLatch l=new java.util.concurrent.CountDownLatch(1);PriceClient.refresh(ctx(),l::countDown);if(!l.await(120,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("waktu habis");}
    /** After a force stop: everything saved once, nothing half done. */
    private void kept()throws Exception{
        JSONObject d=data();BackupLogic.validateLedger(d);
        ok(d.getJSONArray("transactions").length()==2&&AssetLogic.root(d).getJSONArray("tx").length()==3&&wallet(BRI)==4500000,"data utuh setelah aplikasi dihentikan paksa");
        ok(!AssetReminder.every(ctx()).equals("off"),"pengaturan pengingat tetap");
        // Replay the last save with the same id.
        JSONObject t=AssetLogic.root(d).getJSONArray("tx").getJSONObject(2);ok(AssetLogic.record(d,t,false,new AssetLogic.Options(),Instant.now())==d,"mengulang simpan tidak menggandakan");
    }
    private void live()throws Exception{
        PriceStore.prefs(ctx()).edit().putBoolean("online",true).commit();JSONObject ledger=data();String rowsBefore=ledger.toString();refresh();JSONObject p=PriceStore.read(ctx());
        for(String k:PriceLogic.SOURCES)ok(PriceLogic.last(p,k)!=null&&!PriceLogic.status(p,k).has("error"),"harga nyata "+k);
        ok(PriceLogic.latest(p,AssetLogic.BTC,"auto").kind.equals("Acuan harian"),"Bitcoin adalah acuan harian");
        ok(data().toString().equals(rowsBefore),"penyegaran tidak mengubah buku kas");
        ok(ctx().getSystemService(android.app.job.JobScheduler.class)!=null,"penjadwal tersedia");PriceClient.schedule(ctx(),true);
        android.app.job.JobInfo j=ctx().getSystemService(android.app.job.JobScheduler.class).getPendingJob(PriceClient.JOB);ok(j!=null&&j.isPersisted()&&j.getMinLatencyMillis()<=86400000L,"pekerjaan harian terjadwal");
        open();tap("Uang");tap("Aset");tap("Pantauan");shot("pantauan-online");sizes("Pantauan online");ok(has("Diperiksa hari ini"),"waktu pemeriksaan terlihat");
        PriceStore.prefs(ctx()).edit().remove("lastManual").commit();int n=asked();
        tap("Perbarui");for(int i=0;i<60&&(asked()==n||PriceClient.busy());i++)SystemClock.sleep(500);tap("Perbarui");SystemClock.sleep(4000);ok(asked()==n+1,"dua ketukan Perbarui hanya satu putaran");
    }
    private int asked(){return PriceLogic.status(PriceStore.read(ctx()),PriceLogic.X).optInt("count");}
    /** Run after moving the emulator clock past midnight in Jakarta. */
    private void midnight()throws Exception{
        String source=PriceLogic.X;
        JSONObject b=PriceStore.read(ctx());String day=AssetLogic.wib(Instant.now()).toString();ok(!b.getJSONObject("series").getJSONObject(source).has(day),"hari WIB berganti");
        ok(PriceClient.due(ctx(),data()),"pemeriksaan hari baru dikejar");refresh();JSONObject p=PriceStore.read(ctx()),s=p.getJSONObject("series").getJSONObject(source);
        String old=PriceLogic.last(b,source).getString("v");ok(s.length()==b.getJSONObject("series").getJSONObject(source).length()+1&&s.has(day)&&s.toString().contains(old),"titik kemarin tetap, titik baru bertambah");
    }
    private void offline()throws Exception{
        PriceStore.prefs(ctx()).edit().putBoolean("online",true).commit();JSONObject b=PriceStore.read(ctx());refresh();JSONObject p=PriceStore.read(ctx());
        for(String k:PriceLogic.SOURCES)ok(PriceLogic.status(p,k).has("error")&&String.valueOf(PriceLogic.last(p,k)).equals(String.valueOf(PriceLogic.last(b,k))),"luring: harga dan tanggal lama tetap untuk "+k);
        open();tap("Uang");tap("Aset");tap("Pantauan");ok(has("Terakhir gagal"),"kegagalan terlihat per sumber");shot("luring");
    }
    /** Twenty days of BTC with manual prices and stretches estimated from earlier values. */
    private void chart()throws Exception{
        seed();Instant now=Instant.now();LocalDate today=AssetLogic.wib(now),first=today.minusDays(19);JSONObject d=data(),p=new JSONObject();
        JSONObject buy=new JSONObject().put("id","c1").put("kind","buy").put("inst","btc").put("loc","wallet").put("qty","0.001").put("gross",880000).put("fee",2000).put("day",first.toString()).put("at",first.atTime(12,0).atZone(AssetLogic.WIB).toInstant().toString()).put("note","").put("account",BRI);
        d=AssetLogic.setBasis(AssetLogic.record(d,buy,false,new AssetLogic.Options(),now),"btc|wallet","manual");ctx().getSharedPreferences("lifeos",0).edit().putString("data",d.toString()).commit();
        for(int i=2;i<20;i++){if(i==9||i==10)continue;Instant t=i==19?now:first.plusDays(i).atTime(8,0).atZone(AssetLogic.WIB).toInstant();p=PriceLogic.manual(p,"btc",BigDecimal.valueOf(880000000L+(long)(Math.sin(i/3.0)*30000000)+i*1500000L),"Harga manual",first.plusDays(i),t);}
        PriceStore.write(ctx(),p);open();tap("Uang");tap("Aset");ok(has("Nilai investasi")||has("Belum bisa dipisahkan"),"ringkasan hasil");main(()->{a.scrollPage.scrollTo(0,a.dp(430));return null;});shot("hasil");
        tap("Bitcoin · ");main(()->{for(View v:top())if(v instanceof ScrollView)((ScrollView)v).scrollTo(0,a.dp(330));return null;});shot("grafik");
        ok(has("Titik pertama "+first.plusDays(2).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy",new Locale("id","ID"))))&&has("Dasar harga: manual"),"tanggal titik pertama dan harga manual");
        List<AssetLogic.Point> points=AssetLogic.history(data(),p,"btc|wallet",null,today);
        ok(points.size()==18&&points.stream().filter(x->x.estimated).count()==2,"hari tanpa input ditandai sebagai perkiraan");
    }
    private void big()throws Exception{
        open();shot("besar-beranda");tap("Uang");tap("Aset");shot("besar-ringkasan");sizes("Ringkasan huruf besar");tap("Tujuan");shot("besar-tujuan");sizes("Tujuan huruf besar");tap("Pantauan");sizes("Pantauan huruf besar");tap("Ringkasan");tap("+ Tambah");tap("Beli. ");shot("besar-beli");sizes("Form huruf besar");tap("Tutup");
    }
}
