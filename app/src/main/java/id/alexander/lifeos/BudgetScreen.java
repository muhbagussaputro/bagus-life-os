package id.alexander.lifeos;

import android.app.AlertDialog;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;

final class BudgetScreen {
    private final MainActivity a;
    private final JSONObject config;
    BudgetScreen(MainActivity activity){
        a=activity;
        config=a.store.data.optJSONObject("dailyBudget");
    }
    private Logic.Budget read(JSONObject cfg,long simulation)throws Exception{
        long cash=cfg.optBoolean("cap")?AssetLogic.summary(a.store.data,PriceStore.read(a)).free:0;
        return new Logic.Budget(cfg,a.store.arr("transactions"),LocalDate.now(),cash,simulation);
    }
    private String next(Logic.Budget b){
        return b.tomorrow==null?"Hari terakhir":"Besok "+a.cash(b.tomorrow)+" per hari";
    }
    private Button control(String label,boolean primary,Runnable action){
        Button button=a.action(label,primary,action);
        a.tintAction(button,primary?MainActivity.INK:0x60ffffff,primary?MainActivity.WHITE:MainActivity.INK,!primary);
        return button;
    }
    private void figure(LinearLayout parent,String label,long value){
        LinearLayout cell=a.vertical();
        a.add(cell,a.txt(label,12,MainActivity.INK,false));
        a.add(cell,a.amountLabel(a.cash(value),17,MainActivity.INK));
        if(parent.getOrientation()==LinearLayout.VERTICAL)a.add(parent,cell);else a.weight(parent,cell);
    }
    void render(LinearLayout parent,long[] totals){
        Logic.Budget budget=null;
        boolean hidden=AssetScreen.hidden(a);
        if(config!=null)try{budget=read(config,0);}catch(Exception ignored){}
        final Logic.Budget b=budget;
        long value=b==null?totals[0]:Math.min(b.remaining,b.todayLeft);
        boolean over=!hidden&&value<0;
        LinearLayout c=a.card(parent),head=a.row();
        c.setBackground(new LifeVisuals.BalanceSurface(a,over));
        c.setPadding(a.dp(18),a.dp(5),a.dp(12),a.dp(10));
        int ink=MainActivity.INK;
        String label=b==null?"Saldo tersedia":hidden?"Anggaran harian":b.remaining<0?"Kekurangan periode ini":over?"Melebihi batas hari ini":"Sisa belanja hari ini";
        a.icon(head,b==null?LifeVisuals.WALLET:LifeVisuals.TARGET,ink,18);a.hgap(head,7);
        a.weight(head,a.txt(label,14,ink,true));
        a.assets.eye(head,ink);
        a.add(c,head);
        a.add(c,a.amountLabel(a.cash(b==null?value:Math.abs(value)),34,ink));
        a.gap(c,8);
        if(b==null){
            boolean stack=a.size()<330||a.getResources().getConfiguration().fontScale>1.25f;
            LinearLayout metrics=stack?a.vertical():a.row();
            figure(metrics,"Masuk hari ini",totals[2]);
            if(stack)a.gap(metrics,5);else a.hgap(metrics,6);
            figure(metrics,"Keluar hari ini",totals[3]);
            a.add(c,metrics);a.gap(c,5);
            if(config!=null)a.add(c,a.txt("Periksa periode dan nominal anggaran.",13,ink,true));
            LinearLayout setup=a.row();
            setup.addView(control("Atur anggaran",true,this::edit));
            a.add(c,setup);
            return;
        }
        if(!hidden){
            int used=b.limit>0?(int)Math.min(100,100.0*b.spent/b.limit):b.spent>0?100:0;
            ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);bar.setProgress(used);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(over?0xffa73530:ink));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x33102b36));
            c.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(12)));
            a.add(c,a.txt("Terpakai "+a.cash(b.spent)+" dari "+a.cash(b.limit),13,ink,true));
            if(!over&&b.limit>0&&b.spent>=b.limit*0.8)a.add(c,a.txt("Sudah memakai setidaknya 80% jatah hari ini.",13,ink,true));
            if(over)a.add(c,a.txt("Tetap catat pengeluaran seperlunya.",13,ink,true));
        }
        a.gap(c,4);
        a.add(c,a.txt(next(b)+"  ·  "+b.days+" hari tersisa",13,ink,false));
        a.gap(c,5);
        ActionStrip actions=new ActionStrip(a);
        actions.addView(control("Coba beli",true,this::simulate));
        actions.addView(control("Rincian",false,()->details(b)));
        actions.addView(control("Atur",false,this::edit));
        a.add(c,actions);
    }
    private void details(Logic.Budget b){
        StringBuilder s=new StringBuilder(b.start+" — "+b.end+
            "\nSisa periode "+a.cash(b.remaining)+"\n"+(config.optBoolean("cap")?"Dibatasi kas bebas":"Sesuai rencana · saldo belum diperiksa")+"\nDana "+a.cash(config.optLong("fund"))+
            "\nDi luar belanja "+a.cash(config.optLong("fixed"))+"\nSisa pos khusus "+a.cash(b.held));
        for(Map.Entry<String,Long> p:b.reserves.entrySet())
            s.append("\n").append(a.labelOf("category",p.getKey())).append(" · ").append(a.cash(p.getValue()));
        s.append("\n\nSisa pos khusus dipisahkan. Kelebihan tiap pos masuk belanja harian. Sisa dana fleksibel dibagi ulang setiap pagi.");
        new AlertDialog.Builder(a).setTitle("Rincian anggaran").setMessage(s).setPositiveButton("Tutup",null).show();
    }
    private void simulate(){
        LinearLayout f=a.dialogBody();
        a.notice(f,"Coba belanja dari uang harian. Saldo tidak berubah.");
        EditText amount=a.moneyInput(f,"");
        a.openDialog("Coba beli",f,"Hitung",()->{
            Logic.Budget b=read(config,a.amount(amount,false));
            new AlertDialog.Builder(a).setTitle("Jika dibeli").setMessage(
                (b.todayLeft<0?"Lewat ":"Sisa hari ini ")+a.cash(Math.abs(b.todayLeft))+
                "\nSisa periode "+a.cash(b.remaining)+"\n"+next(b)).setPositiveButton("Tutup",null).show();
            return false;
        },null);
    }
    private void persist(JSONObject cfg)throws Exception{
        a.store.reload();
        if(cfg==null)a.store.data.remove("dailyBudget");else a.store.data.put("dailyBudget",cfg);
        if(!a.store.save()){a.store.reload();throw new Exception("Gagal menyimpan anggaran.");}
    }
    private void edit(){
        JSONObject old=config==null?new JSONObject():config;
        LinearLayout f=a.dialogBody();
        a.notice(f,"Isi dana satu periode sebelum belanja. Termasuk transaksi yang sudah dicatat sejak tanggal mulai. Ini tidak menambah saldo.");
        EditText fund=a.moneyInput(f,old.optString("fund",""));
        String[] options=new String[32];options[0]="Rentang tanggal sekali";
        for(int k=1;k<=31;k++)options[k]="Bulanan · tanggal "+k;
        Spinner mode=a.spinner(f,"Periode",options,old.optInt("day",1));
        LocalDate now=LocalDate.now();
        LinearLayout dates=a.vertical();a.add(f,dates);
        Button start=a.calendar(dates,"Mulai",old.optString("start",now.toString()));
        Button end=a.calendar(dates,"Sampai",old.optString("end",now.withDayOfMonth(now.lengthOfMonth()).toString()));
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,android.view.View v,int pos,long id){
                dates.setVisibility(pos==0?android.view.View.VISIBLE:android.view.View.GONE);
            }
            public void onNothingSelected(AdapterView<?> p){}
        });
        a.notice(f,"Bulanan dimulai ulang pada tanggal pilihan. Tanggal yang tidak ada mengikuti akhir bulan. Perubahan berlaku ke seluruh periode.");
        a.fieldLabel(f,"Dana di luar belanja (opsional)");
        EditText fixed=a.moneyInput(f,old.optString("fixed",""));
        a.notice(f,"Contoh tabungan dalam dana di atas. Untuk tagihan yang dicatat sebagai pengeluaran, pilih pos kategori di bawah agar tidak terpotong dua kali.");
        CheckBox cap=new CheckBox(a);cap.setText("Batasi juga dengan kas bebas semua dompet");
        cap.setTextColor(MainActivity.WHITE);cap.setChecked(old.optBoolean("cap"));a.add(f,cap);
        a.notice(f,"Kas bebas sudah mengurangi tujuan dan tagihan diblokir. Hindari pos yang sama di dua tempat. Pemasukan baru tidak menaikkan plafon. Ubah dana bila ingin membaginya ulang.");
        a.fieldLabel(f,"Pos khusus per kategori");
        a.notice(f,"Pilih hanya kategori yang perlu disisihkan. Buat kategori sendiri lewat Uang → Kelola pilihan.");
        JSONObject map=old.optJSONObject("reserves");
        Map<String,EditText> inputs=new LinkedHashMap<>();
        LinearLayout rows=a.vertical();a.add(f,rows);
        java.util.List<String> ids=FinanceLogic.Catalog.ids(a.store.data,"category",true);
        Runnable add=()->{
            ArrayList<String> keys=new ArrayList<>(),names=new ArrayList<>();
            for(String k:ids)if(!inputs.containsKey(k)&&!FinanceLogic.Catalog.hidden(a.store.data,"category",k)){
                keys.add(k);names.add(a.labelOf("category",k));
            }
            if(keys.isEmpty()){a.show("Tidak ada kategori lain.");return;}
            new AlertDialog.Builder(a).setTitle("Pilih pos").setItems(names.toArray(new String[0]),
                (dialog,i)->row(rows,inputs,keys.get(i),"")).show();
        };
        if(map!=null)for(String k:ids)if(map.has(k))row(rows,inputs,k,map.optString(k));
        a.button(f,"+ Pos khusus",false,add);
        a.notice(f,"Kosongkan nominal pos untuk melepasnya. Menghapus rencana tidak menghapus transaksi.");
        a.openDialog("Atur anggaran",f,"Simpan",()->{
            JSONObject positions=new JSONObject();
            for(Map.Entry<String,EditText> item:inputs.entrySet()){
                long n=a.amount(item.getValue(),true);if(n>0)positions.put(item.getKey(),n);
            }
            JSONObject cfg=Store.obj("day",mode.getSelectedItemPosition(),"start",start.getText().toString(),"end",end.getText().toString(),
                "fixed",a.amount(fixed,true),"fund",a.amount(fund,false),"cap",cap.isChecked(),"reserves",positions);
            Logic.Budget.validate(cfg);
            persist(cfg);return true;
        },config==null?null:()->{try{persist(null);}catch(Exception e){a.show(e.getMessage());}});
    }
    private void row(LinearLayout f,Map<String,EditText> inputs,String k,String value){
        a.fieldLabel(f,a.labelOf("category",k));inputs.put(k,a.moneyInput(f,value));
    }
}
