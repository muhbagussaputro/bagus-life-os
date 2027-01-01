package id.alexander.lifeos;

import android.app.*;
import android.accounts.AccountManager;
import android.content.*;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import com.google.android.gms.auth.api.identity.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static id.alexander.lifeos.DriveLogic.*;

final class DriveScreen {
    static final int PICK=821,CONSENT=822;
    private final MainActivity a;
    private boolean busy;
    String selected;
    DriveScreen(MainActivity a){this.a=a;}
    private SharedPreferences state(){return DriveSync.prefs(a);}
    private boolean alive(){return !a.isFinishing()&&!a.isDestroyed();}
    private void done(String message){
        busy=false;
        if(!alive())return;
        a.store.reload();a.render();
        if(message!=null)a.show(message);
    }
    private static String date(Instant t){
        return DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm",new Locale("id","ID"))
            .withZone(ZoneId.systemDefault()).format(t);
    }
    void welcome(){
        new AlertDialog.Builder(a).setTitle("Punya cadangan di Google Drive?")
            .setMessage("Temukan catatan dari HP lama atau aktifkan cadangan terenkripsi. Kamu juga bisa mulai tanpa akun dan mengaturnya nanti di Data & privasi.")
            .setNegativeButton("Tanpa akun",null).setPositiveButton("Hubungkan Drive",(d,w)->connect()).show();
    }
    void render(LinearLayout c){
        SharedPreferences p=state();
        boolean active=p.getBoolean("active",false);
        a.add(c,a.txt("Google Drive",17,MainActivity.MINT,true));
        String email=p.getString("email","");
        if(!email.isEmpty())a.notice(c,email);
        a.notice(c,p.getString("status","Opsional • simpan salinan terenkripsi di Drive milikmu."));
        long last=p.getLong("last",0);
        if(last>0)a.notice(c,"Terakhir berhasil "+date(Instant.ofEpochMilli(last)));
        if(active){
            a.button(c,"Cadangkan sekarang",true,()->work(()->{
                DriveSync.sync(a);return ()->done(state().getString("status",""));
            }));
            CheckBox box=new CheckBox(a);box.setText("Cadangkan hanya lewat Wi-Fi");
            box.setTextColor(MainActivity.WHITE);box.setChecked(p.getBoolean("wifi",false));
            box.setOnCheckedChangeListener((b,v)->{p.edit().putBoolean("wifi",v).apply();DriveSync.schedule(a,false);DriveSync.schedule(a,true);});
            a.add(c,box);
            a.button(c,"Riwayat / sambungkan ulang",false,this::connect);
            a.button(c,"Putuskan",false,()->a.confirm("Hentikan cadangan otomatis?",
                "Data tetap di HP dan Drive. Sambungkan kembali dengan akun asal dan kode pemulihan.",
                ()->work(()->{DriveSync.pause(a);return ()->done("Cadangan otomatis mati.");})));
        }else a.button(c,"Hubungkan Google Drive",true,this::connect);
        a.gap(c,12);a.add(c,a.txt("Berkas lokal",16,MainActivity.WHITE,true));
    }
    private void connect(){
        if(busy)return;
        try{
            if(com.google.android.gms.common.GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(a)!=0){
                done("Google Play Services belum tersedia. Gunakan cadangan lokal.");return;
            }
            Intent chooser=AccountManager.newChooseAccountIntent(null,null,new String[]{"com.google"},
                "Pilih akun untuk cadangan Bagus Life OS",null,null,null);
            a.startActivityForResult(chooser,PICK);
        }catch(Exception e){done("Layanan Google tidak tersedia. Kamu tetap bisa memakai cadangan lokal.");}
    }
    boolean result(int req,int status,Intent data){
        if(req!=PICK&&req!=CONSENT)return false;
        if(status!=Activity.RESULT_OK||data==null){done("Dibatalkan. Data HP tetap tersimpan.");return true;}
        try{
            AuthorizationClient client=Identity.getAuthorizationClient(a);
            if(req==PICK){
                selected=data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
                if(selected==null||selected.isEmpty())throw new IllegalArgumentException();
                busy=true;
                client.authorize(DriveSync.request(selected)).addOnSuccessListener(a,r->{
                    if(r.hasResolution()){
                        try{a.startIntentSenderForResult(r.getPendingIntent().getIntentSender(),CONSENT,null,0,0,0);}
                        catch(Exception e){done("Izin Drive belum tersedia.");}
                    }else authorized(r);
                }).addOnFailureListener(a,e->done("Google belum memberi akses. Periksa koneksi dan konfigurasi aplikasi."));
            }else authorized(client.getAuthorizationResultFromIntent(data));
        }catch(Exception e){done("Akses Drive belum diberikan. Data tetap di HP.");}
        return true;
    }
    interface Task {Runnable run()throws Exception;}
    private void work(Task task){
        if(busy){a.show("Masih memeriksa Drive…");return;}
        busy=true;a.show("Memeriksa cadangan…");
        DriveSync.QUEUE.execute(()->{
            try{
                Runnable next=task.run();
                a.runOnUiThread(()->{busy=false;if(alive())next.run();});
            }catch(Exception e){
                String error=e instanceof Problem?e.getMessage():"Proses belum selesai. Periksa koneksi atau cadangan di HP.";
                a.runOnUiThread(()->done(error));
            }
        });
    }
    private void authorized(AuthorizationResult result){
        busy=false;
        final String email=selected;
        work(()->{
            DriveApi api=new DriveApi(result.getAccessToken());
            if(!api.email.equalsIgnoreCase(email))throw new Problem("Pilih akun yang sama saat memberi izin.");
            DriveSync.checkOwner(a,api);
            List<Revision> all=api.list();
            if(all.isEmpty()){
                if(state().contains("owner")&&!ROOT.equals(state().getString("parent","")))
                    throw new Problem("Salinan lama tidak ditemukan. Unggahan baru ditahan.");
                return ()->setup(api);
            }
            List<Revision> sorted;
            try{sorted=chain(all);}catch(Problem conflict){
                return ()->history(api,all,null);
            }
            String current=head(sorted);
            return ()->history(api,sorted,current);
        });
    }
    private void secure(AlertDialog dialog){
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }
    private void setup(DriveApi api){
        String code=encode(random(32));
        TextView text=new TextView(a);text.setTextIsSelectable(true);text.setText(code);
        text.setTypeface(android.graphics.Typeface.MONOSPACE);text.setTextSize(17);
        text.setPadding(a.dp(24),a.dp(12),a.dp(24),a.dp(12));
        secure(new AlertDialog.Builder(a).setTitle("Simpan kode pemulihan")
            .setMessage(api.email+"\n\nCadangan berisi keuangan, aset, jurnal, rutinitas, tidur dan pengaturan makan. Draf notifikasi tidak ikut. Tujuh versi terakhir disimpan.\n\nSimpan kode di pengelola sandi. Tanpa kode ini, data Drive tidak bisa dibuka di HP baru. Tekan lama untuk menyalin.")
            .setView(text).setNegativeButton("Batal",null)
            .setPositiveButton("Sudah disimpan",(d,w)->input("Konfirmasi kode",value->{
                if(!code.equals(value)){done("Kode berbeda. Cadangan belum diaktifkan.");return;}
                work(()->{
                    guard(api.owner,api.owner,ROOT,chain(api.list()));
                    DriveSync.bind(a,api,ROOT,code(value));
                    DriveSync.sync(a);
                    return ()->done(state().getString("status",""));
                });
            },"Aktifkan cadangan")).create());
    }
    interface CodeEntry {void enter(String value);}
    private void input(String title,CodeEntry callback,String label){
        EditText field=new EditText(a);
        field.setHint("Kode pemulihan 43 karakter");
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        secure(new AlertDialog.Builder(a).setTitle(title).setView(field)
            .setPositiveButton(label,(d,w)->callback.enter(field.getText().toString().trim()))
            .setNegativeButton("Batal",null).create());
    }
    private void history(DriveApi api,List<Revision> all,String current){
        String[] rows=new String[all.size()];
        for(int j=0;j<rows.length;j++)rows[j]=date(Instant.parse(all.get(j).date))+
            (j==0&&current!=null?"  •  Terbaru":"")+"  ·  "+all.get(j).id.substring(0,5);
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(api.email+
            (current==null?"\nKonflik • pulihkan lokal saja":"\nPilih cadangan"))
            .setNegativeButton("Nanti",null).setItems(rows,(d,i)->input("Buka salinan",value->work(()->{
                Revision rev=all.get(i);byte[] key=code(value);
                BackupLogic.Data incoming=decrypt(key,api.owner,rev.name,api.download(rev));
                String initial=localRevision();
                return ()->preview(api,current,key,incoming,initial);
            }),"Pratinjau"));
        if(current!=null&&current.equals(state().getString("parent","")))
            b.setNeutralButton("Lanjutkan dari HP",(d,w)->input("Pertahankan data HP",value->work(()->{
                byte[] key=code(value);Revision rev=all.get(0);
                decrypt(key,api.owner,rev.name,api.download(rev));
                guard(api.owner,api.owner,current,chain(api.list()));
                DriveSync.bind(a,api,current,key);
                return ()->done("Cadangan otomatis aktif.");
            }),"Aktifkan"));
        b.show();
    }
    private String localRevision()throws Exception{
        synchronized(FinanceInbox.class){
            return hash(DriveSync.snapshot(a))+"."+hash(FinanceInbox.drafts(a).toString().getBytes("UTF-8"));
        }
    }
    private void preview(DriveApi api,String current,byte[] key,BackupLogic.Data data,String initial){
        org.json.JSONObject budget=data.ledger.optJSONObject("dailyBudget");
        String plan=budget==null?"Tanpa anggaran.":budget.optInt("day")==0?
            "Anggaran "+budget.optString("start")+" – "+budget.optString("end"):
            "Anggaran bulanan mulai tanggal "+budget.optInt("day");
        String local="Di HP ada "+a.store.arr("transactions").length()+" transaksi dan "+a.store.map("journal").length()+" entri jurnal.";
        secure(new AlertDialog.Builder(a).setTitle("Pulihkan data dari Drive?")
            .setMessage(api.email+"\n"+data.summary()+"\n"+plan+"\n\n"+local+
                "\n\nData HP dan draf transaksi akan diganti. Salinan sebelum impor disimpan di HP. Aktifkan ulang izin bila perlu."+
                (current==null?"\nKonflik di Drive. Cadangan otomatis tetap mati.":"\nJadikan HP ini perangkat utama dan cadangkan hasil pemulihan."))
            .setNegativeButton("Batal",null).setPositiveButton("Pulihkan",(d,w)->work(()->{
                DriveSync.checkOwner(a,api);
                if(current!=null)guard(api.owner,api.owner,current,chain(api.list()));
                return ()->{
                    try{
                        synchronized(FinanceInbox.class){
                            if(!initial.equals(localRevision()))throw new Problem("Data HP berubah. Ulangi pratinjau.");
                            DriveSync.pause(a);
                            if(!state().edit().putString("owner",api.owner).putString("email",api.email).remove("last")
                                .remove("hash").remove("parent").commit())throw new Problem("Akun tidak dapat disimpan.");
                            BackupStore.apply(a,a.store,data,true);
                        }
                        if(current!=null)work(()->{
                            DriveSync.bind(a,api,current,key);DriveSync.sync(a);
                            return ()->done("Dipulihkan. "+state().getString("status",""));
                        });
                        else done("Dipulihkan di HP. Pencadangan dijeda.");
                    }catch(Exception e){done(e instanceof Problem?e.getMessage():"Periksa status data di HP dan salinan sebelum impor.");}
                };
            })).create());
    }
}
