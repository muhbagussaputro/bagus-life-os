package id.alexander.lifeos;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.*;
import id.alexander.lifeos.AssetLogic.*;

/** Uang → Aset. Reads the ledger and stored prices; every write goes through AssetLogic. */
final class AssetScreen {
    static final int SUMMARY=0,GOALS=1,WATCH=2;
    private static final Locale ID=new Locale("id","ID");
    private static final DateTimeFormatter SHORT_DAY=DateTimeFormatter.ofPattern("d MMM yyyy",ID),CLOCK=DateTimeFormatter.ofPattern("d MMM HH.mm",ID),WEEKDAY=DateTimeFormatter.ofPattern("EEEE",ID);
    private final MainActivity a;
    private String expandedGoal="";
    AssetScreen(MainActivity activity){a=activity;}

    // --------------------------------------------------------------- helpers
    static boolean hidden(Context c){return AssetReminder.prefs(c).getBoolean("hide",false);}
    private boolean hidden(){return hidden(a);}
    private String m(BigDecimal v){return hidden()?MASK:AssetLogic.money(v);}
    private String m(long v){return m(BigDecimal.valueOf(v));}
    private String u(BigDecimal v,Inst i){return (hidden()?"•••":AssetLogic.units(v))+" "+i.unit;}
    private String pct(BigDecimal part,long whole){return hidden()?"••%":AssetLogic.percent(part,whole);}
    static final String MASK="Rp•••••";
    private JSONObject data(){return a.store.data;}
    private JSONObject prices(){return PriceStore.read(a);}
    private static LocalDate today(){return AssetLogic.wib(Instant.now());}
    private static String day(String d){return LocalDate.parse(d).format(SHORT_DAY);}
    void eye(LinearLayout row){
        boolean h=hidden();
        row.addView(a.iconButton(h?LifeVisuals.EYE_OFF:LifeVisuals.EYE,h?"Tampilkan nominal":"Samarkan nominal",()->{
            AssetReminder.prefs(a).edit().putBoolean("hide",!h).apply();a.render();
        }));
    }
    private void commit(JSONObject next)throws Exception{
        a.store.data=next;
        if(!a.store.save()){a.store.reload();throw new Exception("Belum tersimpan. Periksa ruang penyimpanan.");}
    }
    /** Small label left, value right. Falls to two lines on narrow screens or large text. */
    private void line(LinearLayout parent,String label,String value,int tint,Runnable tap){
        LinearLayout l;
        if(a.compact()){l=a.vertical();a.add(l,a.txt(label,13,MainActivity.MUTED,false));a.add(l,a.txt(value,15,tint,true));}
        else{
            l=a.row();a.weight(l,a.txt(label,14,MainActivity.MUTED,false));a.hgap(l,10);
            TextView t=a.txt(value,14,tint,true);t.setGravity(Gravity.END);a.weight(l,t);
        }
        l.setPadding(0,a.dp(5),0,a.dp(5));
        if(tap!=null){
            l.setMinimumHeight(a.dp(48));l.setGravity(Gravity.CENTER_VERTICAL);
            a.tappable(l,MainActivity.CARD,10,label+", "+value+". Buka rincian",tap);
        }
        a.add(parent,l);
    }
    private void tabs(LinearLayout parent,String[] names,int selected,java.util.function.IntConsumer pick){
        LinearLayout r=a.row();r.setBackground(a.bg(MainActivity.CARD2,17));r.setPadding(a.dp(3),0,a.dp(3),0);
        for(int i=0;i<names.length;i++){
            final int n=i;boolean on=i==selected;Button b=a.action(names[i],false,()->pick.accept(n));
            a.tintAction(b,on?0xff20403f:MainActivity.CARD2,on?MainActivity.MINT:MainActivity.MUTED,false);
            b.setSelected(on);b.setPadding(a.dp(2),a.dp(8),a.dp(2),a.dp(8));a.weight(r,b);
        }
        a.add(parent,r);a.gap(parent,10);
    }
    private void openLink(String url){
        if(!PriceLogic.link(url))return;
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){a.show("Browser tidak tersedia.");}
    }

    // ------------------------------------------------------------ price text
    private String price(PriceLogic.Quote q,Inst i){
        if(q==null)return "Belum dinilai";
        Instant now=Instant.now();String value=q.kind+" "+AssetLogic.money(q.idr)+"/"+i.unit;
        if(q.manual)return value+" · berlaku "+day(q.eff)+(q.was==null?"":" · dikoreksi dari "+AssetLogic.money(new BigDecimal(q.was)));
        String t=value+" · "+q.source+" · "+Instant.parse(q.eff).atZone(AssetLogic.WIB).format(CLOCK)+" WIB";
        if(q.fxDay!=null)t+=" · kurs "+day(q.fxDay);
        return (q.stale(now)?"Harga lama · ":"")+t;
    }
    /** "Diperiksa hari ini · kurs Jumat" */
    private String checked(JSONObject p){
        if(!PriceStore.online(a))return "Harga online mati. Harga manual tetap dipakai.";
        long last=0;for(String k:PriceLogic.SOURCES)last=Math.max(last,PriceLogic.status(p,k).optLong("ok"));
        if(last==0)return PriceClient.busy()?"Memeriksa harga…":"Harga online belum pernah berhasil diperiksa.";
        ZonedDateTime t=Instant.ofEpochMilli(last).atZone(AssetLogic.WIB);LocalDate d=t.toLocalDate();
        String s="Diperiksa "+(d.equals(today())?"hari ini "+t.format(DateTimeFormatter.ofPattern("HH.mm")):d.format(SHORT_DAY));
        JSONObject f=PriceLogic.last(p,PriceLogic.F);
        if(f!=null){LocalDate e=PriceLogic.effDay(f.optString("eff"));if(!e.equals(today()))s+=" · kurs "+(today().toEpochDay()-e.toEpochDay()<7?e.format(WEEKDAY):e.format(SHORT_DAY));}
        return s;
    }

    // ------------------------------------------------------------- home card
    void home(LinearLayout parent){
        JSONObject d=data(),p=prices();Summary s=AssetLogic.summary(d,p);JSONObject g=AssetLogic.mainGoal(d);Plan plan=plan(g,p);
        LinearLayout c=a.card(parent),head=a.row();
        a.weight(head,a.txt("Uang bebas",13,MainActivity.MUTED,true));eye(head);a.add(c,head);
        LinearLayout body=a.vertical();
        a.add(body,a.txt(m(s.free),a.compact()?22:26,s.free>=0?MainActivity.MINT:MainActivity.RED,true));a.gap(body,6);
        String progress=plan.target>0?pct(BigDecimal.valueOf(plan.cash),plan.target)+" tunai":m(plan.cash)+" tunai · target belum diisi";
        a.add(body,a.txt(g.optString("name")+" · "+progress,14,MainActivity.WHITE,true));
        if(plan.target>0){a.gap(body,3);a.progress(body,hidden()?0:bar(BigDecimal.valueOf(plan.cash),plan.target));}
        a.gap(body,3);a.add(body,a.txt(checked(p),12,MainActivity.MUTED,false));a.gap(body,6);
        body.setMinimumHeight(a.dp(48));
        a.tappable(body,MainActivity.CARD,12,"Uang bebas "+m(s.free)+". "+g.optString("name")+" "+progress+". Buka aset",()->a.openAssets(SUMMARY));
        a.add(c,body);
    }
    private static int bar(BigDecimal part,long whole){return whole<=0?0:part.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(whole),0,java.math.RoundingMode.DOWN).max(BigDecimal.ZERO).min(BigDecimal.valueOf(100)).intValue();}
    private Plan plan(JSONObject g,JSONObject p){return AssetLogic.plan(data(),p,g,LocalDate.parse(g.optString("date")),today());}

    // ----------------------------------------------------------- Uang → Aset
    void render(LinearLayout content){
        tabs(content,new String[]{"Ringkasan","Tujuan","Pantauan"},a.assetTab,n->{a.assetTab=n;a.resetScroll=true;a.render();});
        if(a.assetTab==GOALS)goals(content);else if(a.assetTab==WATCH)watch(content);else summary(content);
    }
    private void summary(LinearLayout content){
        JSONObject d=data(),p=prices();Summary s=AssetLogic.summary(d,p);
        LinearLayout c=a.card(content),head=a.row();
        a.weight(head,a.txt(s.label(),14,MainActivity.MUTED,true));eye(head);a.add(c,head);
        a.add(c,a.txt(m(s.total()),a.compact()?24:30,MainActivity.WHITE,true));
        a.notice(c,"Sebelum utang dan biaya pencairan.");
        line(c,"Uang bebas",m(s.free),s.free>=0?MainActivity.MINT:MainActivity.RED,this::freeMoney);a.divider(c);
        line(c,"Tunai untuk tujuan",m(s.reservedCash),MainActivity.WHITE,()->a.openAssets(GOALS));
        for(Pos x:s.positions){
            a.divider(c);BigDecimal v=s.values.get(x.key);
            line(c,x.inst.name+" · "+u(x.qty,x.inst)+"\n"+AssetLogic.locName(d,x.loc),v==null?"Belum dinilai":m(v),v==null?MainActivity.MUTED:MainActivity.WHITE,()->detail(x.key,30));
        }
        a.gap(c,8);a.add(c,a.txt(checked(p),12,MainActivity.MUTED,false));a.gap(c,8);
        a.button(c,"+ Tambah",true,this::add);
        if(PriceStore.online(a))a.button(c,"Perbarui",false,this::refresh);else a.button(c,"Aktifkan harga online",false,()->a.openAssets(WATCH));
        shortages(content);
        JSONObject g=AssetLogic.mainGoal(d);Plan plan=plan(g,p);
        c=a.card(content);a.add(c,a.txt(g.optString("name"),16,MainActivity.WHITE,true));a.gap(c,4);a.add(c,a.txt(sentence(g,plan),14,MainActivity.WHITE,false));
        a.gap(c,6);a.button(c,"Buka tujuan",false,()->a.openAssets(GOALS));
        Result r=AssetLogic.recent(d,p,today(),30);
        c=a.card(content);a.add(c,a.txt("Menabung dan pergerakan harga",16,MainActivity.WHITE,true));a.gap(c,4);
        if(r==null)a.notice(c,s.positions.isEmpty()?"Muncul setelah ada aset dan harga dari dua hari berbeda.":"Belum bisa dipisahkan. Butuh harga di awal dan akhir periode, tanpa saldo awal di tengahnya.");
        else{
            a.add(c,a.txt("Nilai investasi "+(r.change.signum()<0?"turun ":"naik ")+m(r.change.abs())+".",15,MainActivity.WHITE,true));a.gap(c,3);
            a.notice(c,m(r.deposits.abs())+(r.deposits.signum()<0?" keluar sebagai penjualan bersih":" berasal dari setoran baru")+" dan "+m(r.gain)+" dari hasil investasi setelah biaya "+m(r.fees)+".");
            a.notice(c,"Sejak akhir "+day(r.start)+" sampai "+day(r.end)+(PriceStore.online(a)?" (sementara).":"."));
        }
        transactions(content,null);
        c=a.card(content);String every=AssetReminder.every(a);
        a.add(c,a.txt("Pengingat privat",16,MainActivity.WHITE,true));
        a.notice(c,(every.equals("off")?"Mati":every.equals("day")?"Setiap hari "+AssetReminder.time(a):"Mingguan, "+DayOfWeek.of(AssetReminder.weekday(a)).getDisplayName(java.time.format.TextStyle.FULL,ID)+" "+AssetReminder.time(a))+". Isi notifikasi hanya “"+AssetReminder.TEXT+"”.");
        a.button(c,"Atur",false,this::reminder);
    }
    private String sentence(JSONObject g,Plan p){
        String name=g.optString("name").toLowerCase(ID);
        if(p.target==0)return "Dana tunai untuk "+name+" "+m(p.cash)+". Isi target untuk melihat setoran yang dibutuhkan.";
        StringBuilder s=new StringBuilder("Dana tunai untuk "+name+" sudah "+m(p.cash)+". ");
        if(p.shortCash()==0)return s+"Target sudah tercapai dalam bentuk tunai.";
        s.append("Masih perlu ").append(m(p.shortCash())).append(". ");
        if(p.overdue)s.append("Tenggat ").append(p.date.format(SHORT_DAY)).append(" sudah lewat. Ubah tanggal atau target.");
        else if(p.left==0)s.append("Tidak ada jadwal setoran tersisa sebelum ").append(p.date.format(SHORT_DAY)).append(".");
        else s.append("Dengan ").append(p.left).append(" setoran tersisa, targetnya ").append(m(p.each(p.shortCash()))).append(" per setoran.");
        return s.toString();
    }
    private String estimate(Plan p){
        String s="Termasuk aset yang dicadangkan "+m(p.withUnits())+(p.target>0?" · "+pct(p.withUnits(),p.target):"")+". ";
        if(p.unpriced>0)s+=p.unpriced+" aset belum dinilai. ";
        if(p.target>0&&p.shortAll()>0&&p.left>0)s+="Dengan harga sekarang perlu "+m(p.each(p.shortAll()))+" per setoran, sebelum biaya jual. ";
        return s+"Nilainya bisa turun.";
    }
    private void shortages(LinearLayout content){
        Map<String,BigDecimal> all=AssetLogic.shortages(data());if(all.isEmpty())return;
        LinearLayout c=a.card(content);a.add(c,a.txt("Cadangan lebih besar dari saldo",16,MainActivity.RED,true));
        for(Map.Entry<String,BigDecimal> e:all.entrySet())a.notice(c,AssetLogic.srcName(data(),e.getKey())+" kurang "+(hidden()?"•••":AssetLogic.amount(data(),e.getKey(),e.getValue()))+". Pengeluaran sudah memakai uang yang dicadangkan.");
        a.button(c,"Sesuaikan cadangan",true,()->move(null,1,all.keySet().iterator().next()));
    }
    private void freeMoney(){
        MainActivity.Sheet s=a.new Sheet("Uang bebas");JSONObject d=data();Summary sum=AssetLogic.summary(d,prices());long[] t=Logic.totals(d.optLong("opening"),d.optJSONArray("transactions"),"");
        LinearLayout b=a.tile(s.body);
        line(b,"Seluruh kas tercatat",m(sum.cash),MainActivity.WHITE,null);line(b,"Dana nikah yang sudah ditabung","−"+m(t[1]),MainActivity.WHITE,null);
        line(b,"Cadangan tujuan di dompet","−"+m(sum.reservedCash-t[1]),MainActivity.WHITE,null);line(b,"Tagihan diblokir","−"+m(AssetLogic.root(d).optLong("blocked")),MainActivity.WHITE,null);
        a.divider(b);line(b,"Bisa dipakai",m(sum.free),sum.free>=0?MainActivity.MINT:MainActivity.RED,null);
        a.fieldLabel(s.body,"Tagihan diblokir yang belum masuk cadangan");
        long now=AssetLogic.root(d).optLong("blocked");EditText e=a.moneyInput(s.body,now==0?"":""+now);
        a.notice(s.body,"Isi hanya uang yang benar-benar sudah disisihkan untuk tagihan. Ini bukan pengeluaran.");
        s.submit("Simpan",()->{long n=a.amount(e,true);a.store.reload();commit(AssetLogic.setBlocked(data(),n));return true;},null);
    }
    void refresh(){
        long wait=PriceLogic.manualWait(PriceStore.lastManual(a),Instant.now());
        if(!PriceStore.online(a)){a.show("Aktifkan harga online di Pantauan.");return;}
        if(wait>0){a.show("Coba lagi dalam "+(wait/1000+1)+" detik.");return;}
        PriceStore.prefs(a).edit().putLong("lastManual",System.currentTimeMillis()).apply();
        a.show("Memeriksa harga…");run(true);
    }
    /** Local data is already on screen. This only fills in a missed check. */
    void catchUp(){if(PriceClient.due(a,data())&&!PriceClient.busy())run(false);}
    private void run(boolean tell){
        PriceClient.refresh(a,()->a.runOnUiThread(()->{
            if(!a.liveUpdateUi())return;
            if(tell){
                JSONObject p=prices();String failed="";
                for(String k:PriceLogic.wanted(data(),PriceStore.off(a)))if(PriceLogic.status(p,k).has("error"))failed+=(failed.isEmpty()?"":", ")+PriceLogic.SHORT[PriceLogic.index(k)];
                a.show(failed.isEmpty()?"Harga diperbarui.":failed+" belum berhasil. Harga valid terakhir dipakai.");
            }
            if(a.ready&&a.scrollPage!=null&&(a.tab==0||a.tab==2))a.render();
        }));
    }

    // ----------------------------------------------------------- transactions
    static final String[] KINDS={"open","buy","sell","move"},KIND_NAMES={"Saldo awal","Beli","Jual","Pindah"};
    private static int kind(String k){return Arrays.asList(KINDS).indexOf(k);}
    private void transactions(LinearLayout parent,String key){
        JSONArray all=AssetLogic.root(data()).optJSONArray("tx");List<JSONObject> rows=new ArrayList<>();
        for(int i=0;all!=null&&i<all.length();i++){
            JSONObject t=all.optJSONObject(i);
            if(key==null||key.equals(AssetLogic.key(t.optString("inst"),t.optString("loc")))||key.equals(AssetLogic.key(t.optString("inst"),t.optString("toLoc"))))rows.add(t);
        }
        Collections.reverse(rows);rows.sort((x,y)->y.optString("day").compareTo(x.optString("day")));
        LinearLayout c=a.card(parent);a.add(c,a.txt("Riwayat aset",16,MainActivity.WHITE,true));
        if(rows.isEmpty())a.notice(c,"Belum ada. Mulai dari Tambah → Sudah punya.");
        for(int i=0;i<Math.min(rows.size(),key==null?8:200);i++){
            JSONObject t=rows.get(i);Inst x=AssetLogic.inst(data(),t.optString("inst"));if(i>0)a.divider(c);
            boolean gone=t.optBoolean("void");long cash=AssetLogic.cashAmount(t);
            line(c,KIND_NAMES[kind(t.optString("kind"))]+" "+x.name+(gone?" · dibatalkan":"")+"\n"+day(t.optString("day")),u(AssetLogic.dec(t,"qty"),x)+(cash>0?"\n"+m(cash):""),gone?MainActivity.MUTED:MainActivity.WHITE,()->{if(gone)a.show("Transaksi ini sudah dibatalkan.");else form(t.optString("kind"),t,null);});
        }
    }
    void open(String assetId){
        JSONObject t=AssetLogic.byId(AssetLogic.root(data()).optJSONArray("tx"),assetId);if(t!=null)form(t.optString("kind"),t,null);
    }
    void add(){
        MainActivity.Sheet s=a.new Sheet("Tambah aset");
        String[][] items={{"Sudah punya","Isi saldo awal. Kas tidak berubah."},{"Beli","Kurangi dompet, tambah unit."},{"Jual","Tambah dompet, kurangi unit."},{"Pindah","Antar tempat penyimpanan milikmu."}};
        for(int i=0;i<4;i++){
            final int n=i;LinearLayout r=a.vertical();r.setPadding(a.dp(14),a.dp(10),a.dp(14),a.dp(10));r.setMinimumHeight(a.dp(56));
            a.add(r,a.txt(items[i][0],16,MainActivity.WHITE,true));a.add(r,a.txt(items[i][1],13,MainActivity.MUTED,false));
            a.tappable(r,MainActivity.CARD,16,items[i][0]+". "+items[i][1],()->{s.dialog.dismiss();form(KINDS[n],null,null);});a.add(s.body,r);a.gap(s.body,8);
        }
        a.add(s.body,a.action("Tempel bukti transaksi",false,()->{s.dialog.dismiss();paste();}));s.showSheet();
    }
    private void paste(){
        MainActivity.Sheet s=a.new Sheet("Tempel bukti");s.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        a.notice(s.body,"Tempel teks satu transaksi yang sudah dieksekusi. Teks asli tidak disimpan. Jangan sertakan PIN atau OTP.");
        EditText e=a.input(s.body,"Teks bukti","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,true);
        e.setHint("Pembelian berhasil\nJumlah 0,00031 BTC\nNilai transaksi Rp300.000\nBiaya Rp2.000");e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        s.submit("Pratinjau",()->{
            JSONObject p=AssetLogic.proof(a.text(e));if(p==null)throw new Exception("Belum ada jumlah atau nilai yang jelas. Isi manual lewat Tambah.");
            s.dialog.dismiss();form(p.optString("kind"),null,p);return false;
        },null);
    }
    private interface Pick{void on(String id);}
    /** Tappable field with a value that can change. */
    private final class Field{
        final LinearLayout line=a.row();final TextView value=a.txt("",15,MainActivity.WHITE,true);String key;final String title;
        Field(LinearLayout parent,String title,String initial){
            this.title=title;key=initial;line.setMinimumHeight(a.dp(50));line.setPadding(a.dp(2),a.dp(5),a.dp(2),a.dp(5));
            TextView l=a.txt(title,13,MainActivity.MUTED,false);l.setMaxWidth(a.dp(a.compact()?94:120));line.addView(l);a.hgap(line,8);
            value.setGravity(Gravity.END);a.weight(line,value);a.hgap(line,6);a.icon(line,LifeVisuals.DOWN,MainActivity.MUTED,16);a.add(parent,line);
        }
        void show(String text,Runnable tap){value.setText(text);value.setTextColor(text.equals("Pilih")?MainActivity.MINT:MainActivity.WHITE);a.tappable(line,MainActivity.CARD,10,title+", "+text,tap);}
    }
    private void choose(String title,List<String> ids,List<String> names,String extra,Runnable other,Pick pick){
        List<String> all=new ArrayList<>(names);if(extra!=null)all.add(extra);
        new AlertDialog.Builder(a).setTitle(title).setItems(all.toArray(new String[0]),(d,i)->{if(i<ids.size())pick.on(ids.get(i));else other.run();}).show();
    }
    private void pickInst(Pick p){
        List<String> ids=new ArrayList<>(),names=new ArrayList<>();for(Inst i:AssetLogic.insts(data())){ids.add(i.id);names.add(i.name+" ("+i.unit+")");}
        choose("Pilih aset",ids,names,"+ Aset lain",()->newInst(p),p);
    }
    private void pickLoc(String title,Pick p){
        List<String> ids=AssetLogic.locs(data()),names=new ArrayList<>();for(String l:ids)names.add(AssetLogic.locName(data(),l));
        choose(title,ids,names,"+ Tempat lain",()->{
            MainActivity.Sheet s=a.new Sheet("Tempat penyimpanan");String id=AssetLogic.newId("loc");
            EditText e=a.input(s.body,"Nama","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS,false);e.setHint("Contoh: Bursa lain, brankas");
            s.submit("Tambahkan",()->{a.store.reload();commit(AssetLogic.addLoc(data(),id,a.text(e)));p.on(id);return true;},null);
        },p);
    }
    private static final String[] CLASSES={"gold","crypto","stock","fund","other"},CLASS_NAMES={"Emas (produk tertentu)","Kripto lain","Saham","Reksa dana","Lainnya"};
    private void newInst(Pick p){
        MainActivity.Sheet s=a.new Sheet("Aset lain");String id=AssetLogic.newId("inst");
        EditText name=a.input(s.body,"Nama aset atau produk","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS,false);name.setHint("Contoh: Emas ANTAM, Emas digital A");
        Spinner cls=a.spinner(s.body,"Jenis",CLASS_NAMES,0);
        EditText unit=a.input(s.body,"Satuan (kecuali emas, selalu gram)","unit",InputType.TYPE_CLASS_TEXT,false);
        a.notice(s.body,"Harga dicatat manual. Saham memakai lembar, 1 lot = 100 lembar. Reksa dana memakai NAB per unit.");
        s.submit("Tambahkan",()->{
            String c=CLASSES[cls.getSelectedItemPosition()];a.store.reload();
            commit(AssetLogic.addInst(data(),id,a.text(name),c,c.equals("stock")?"lembar":a.text(unit),c.equals("stock")?0:c.equals("fund")?4:8));p.on(id);return true;
        },null);
    }
    private EditText units(LinearLayout parent,String label,String initial,Inst[] inst){
        EditText e=a.input(parent,label,initial,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,false);
        e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));e.setHint("0,001");
        TextView read=a.txt("",12,MainActivity.MUTED,false);a.add(parent,read);a.gap(parent,8);
        Runnable r=()->{
            String t=a.text(e);if(t.isEmpty()){read.setText("Gunakan koma untuk desimal.");return;}
            try{read.setTextColor(MainActivity.MUTED);read.setText("Terbaca "+AssetLogic.units(AssetLogic.quantity(t,inst[0].scale))+" "+inst[0].unit);}
            catch(Exception x){read.setTextColor(MainActivity.RED);read.setText(x.getMessage());}
        };
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int x,int y,int z){}
            public void onTextChanged(CharSequence s,int x,int y,int z){}
            public void afterTextChanged(Editable s){r.run();}
        });
        e.setTag(r);r.run();return e;
    }
    private EditText money(LinearLayout parent,String label,long initial){a.fieldLabel(parent,label);return a.moneyInput(parent,initial==0?"":""+initial);}

    /** One form for the four kinds. Rare fields start folded. */
    private void form(String kind,JSONObject old,JSONObject seed){
        int k=kind(kind);boolean edit=old!=null,open=k==0,buy=k==1,sell=k==2,move=k==3;
        String id=edit?old.optString("id"):Store.id(); // Fixed now, so a double tap or a replay saves once.
        MainActivity.Sheet s=a.new Sheet((edit?"Edit · ":"")+(open?"Sudah punya":KIND_NAMES[k]));LinearLayout f=s.body;
        if(seed!=null)a.notice(f,"Hasil baca bukti. Cocokkan semua angka dan tanda desimal sebelum menyimpan.");
        Inst[] inst={AssetLogic.inst(data(),edit?old.optString("inst"):seed!=null&&seed.has("inst")?seed.optString("inst"):"btc")};
        LinearLayout top=a.tile(f);
        Field asset=new Field(top,"Aset",inst[0].id),loc=new Field(top,move||sell?"Dari":"Disimpan di",edit?old.optString("loc"):inst[0].id.equals("btc")?"indodax":"home"),to=move?new Field(top,"Ke",edit?old.optString("toLoc"):""):null;
        EditText qty=units(f,move?"Unit dikirim":buy?"Unit bersih diterima":"Jumlah unit",edit?AssetLogic.units(AssetLogic.dec(old,"qty")):seed==null?"":seed.optString("qtyText"),inst);
        EditText recv=move?units(f,"Unit bersih diterima (kosong = sama)",edit?AssetLogic.units(AssetLogic.dec(old,"recv")):"",inst):null;
        EditText gross=buy||sell?money(f,"Nilai transaksi, tanpa biaya",edit?old.optLong("gross"):seed==null?0:seed.optLong("gross")):null;
        MainActivity.MoneyField wallet=null;
        if(!open){LinearLayout w=a.tile(f);wallet=a.new MoneyField(w,sell?"Masuk ke":move?"Biaya dari":"Bayar dari","account",edit&&!old.optString("account").isEmpty()?old.optString("account"):FinanceLogic.UNKNOWN);}
        LinearLayout more=a.vertical();
        Button fold=a.action("Biaya, tanggal, catatan ▾",false,()->more.setVisibility(more.getVisibility()==View.GONE?View.VISIBLE:View.GONE));a.add(f,fold);a.add(f,more);
        more.setVisibility(edit||move||(seed!=null&&seed.has("fee"))?View.VISIBLE:View.GONE);
        EditText cost=null;
        if(open){
            // The cost decides whether profit can be shown, so it stays visible.
            LinearLayout box=a.vertical();f.addView(box,f.indexOfChild(fold));
            cost=money(box,"Modal total (kosongkan jika tidak tahu)",edit?old.optLong("cost"):0);
        }
        EditText fee=open?null:money(more,move?"Biaya pindah (Rp)":"Biaya (Rp)",edit?old.optLong("fee"):seed==null?0:seed.optLong("fee"));
        CheckBox other=null;
        if(!open){other=new CheckBox(a);other.setText("Biaya dibayar dengan aset lain");other.setTextColor(MainActivity.WHITE);other.setMinHeight(a.dp(48));a.add(more,other);}
        LinearLayout dates=a.tile(more);MainActivity.MoneyField date=a.new MoneyField(dates,"Tanggal","date",edit?old.optString("day"):today().toString());
        EditText note=a.input(more,"Catatan (opsional)",edit?old.optString("note"):"",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,false);
        TextView preview=a.txt("",13,MainActivity.MINT,false);a.add(f,preview);
        Runnable[] sync=new Runnable[1];
        sync[0]=()->{
            asset.show(inst[0].name+" ("+inst[0].unit+")",()->pickInst(x->{inst[0]=AssetLogic.inst(data(),x);asset.key=x;((Runnable)qty.getTag()).run();if(recv!=null)((Runnable)recv.getTag()).run();sync[0].run();}));
            loc.show(AssetLogic.locName(data(),loc.key),()->pickLoc("Tempat penyimpanan",x->{loc.key=x;sync[0].run();}));
            if(to!=null)to.show(to.key.isEmpty()?"Pilih":AssetLogic.locName(data(),to.key),()->pickLoc("Pindah ke",x->{to.key=x;sync[0].run();}));
            Pos p=AssetLogic.book(data()).get(AssetLogic.key(asset.key,loc.key));BigDecimal have=p==null?BigDecimal.ZERO:p.qty;
            preview.setText(sell||move?"Tersedia "+u(have,inst[0])+(sell?". Modal dihitung rata-rata.":""):open?"Kas tidak berubah.":"Pembelian tidak dihitung sebagai pengeluaran konsumsi.");
        };
        sync[0].run();
        if(edit){
            Button remove=a.action("Batalkan transaksi",false,()->a.confirm("Batalkan transaksi ini?","Unit, modal dan saldo dompet dihitung ulang. Jejaknya tetap ada di riwayat aset.",()->{
                s.error.setVisibility(View.GONE);
                attempt(s,o->{a.store.reload();return AssetLogic.cancel(data(),id,o,Instant.now());},new Options(),false,"Transaksi dibatalkan");
            }));remove.setTextColor(MainActivity.RED);a.add(f,remove);
        }
        MainActivity.MoneyField pay=wallet;EditText modal=cost;CheckBox foreign=other;
        s.submit(edit?"Simpan perubahan":"Simpan",()->{
            if(foreign!=null&&foreign.isChecked())throw new Exception("Catat dulu penjualan aset yang dipakai membayar biaya, lalu isi biayanya di sini dalam rupiah.");
            BigDecimal q=AssetLogic.quantity(a.text(qty),inst[0].scale);
            boolean now=date.key.equals(today().toString())&&!(edit&&old.optString("day").equals(date.key));
            Instant at=edit&&old.optString("day").equals(date.key)?Instant.parse(old.optString("at")):now?Instant.now():LocalDate.parse(date.key).atTime(12,0).atZone(AssetLogic.WIB).toInstant();
            JSONObject t=Store.obj("id",id,"kind",kind,"inst",asset.key,"loc",loc.key,"qty",AssetLogic.plain(q),"gross",gross==null?0L:a.amount(gross,false),"fee",fee==null?0L:a.amount(fee,true),"day",date.key,"at",at.toString(),"note",a.text(note));
            if(open&&!a.text(modal).isEmpty())Store.put(t,"cost",a.amount(modal,true));
            if(move){
                if(to.key.isEmpty())throw new Exception("Pilih tempat tujuan.");
                Store.put(t,"toLoc",to.key);Store.put(t,"recv",a.text(recv).isEmpty()?AssetLogic.plain(q):AssetLogic.plain(AssetLogic.quantity(a.text(recv),inst[0].scale)));
            }
            long cash=AssetLogic.cashAmount(t);String account=open||(move&&cash==0)?"":pay.key;
            if((buy||sell||cash>0)&&(account.isEmpty()||FinanceLogic.UNKNOWN.equals(account)))throw new Exception("Pilih dompet.");
            if(!account.isEmpty()&&FinanceLogic.Catalog.hidden(data(),"account",account)&&!(edit&&account.equals(old.optString("account"))))throw new Exception("Pilih dompet yang aktif.");
            Store.put(t,"account",account);
            if(edit&&old.has("proof"))Store.put(t,"proof",old.optString("proof"));else if(seed!=null&&seed.has("proof"))Store.put(t,"proof",seed.optString("proof"));
            AssetLogic.checkRow(data(),t);
            if(buy&&!edit)settle(s,t,cash);else save(s,t,edit,new Options());
            return false;
        },null);
    }
    private interface Change{JSONObject make(Options o)throws Exception;}
    private void save(MainActivity.Sheet s,JSONObject t,boolean edit,Options o){
        attempt(s,x->{a.store.reload();return AssetLogic.record(data(),t,edit,x,Instant.now());},o,!edit&&!t.optString("kind").equals("move"),edit?"Perubahan tersimpan":"Transaksi aset tersimpan");
    }
    private void attempt(MainActivity.Sheet s,Change change,Options o,boolean keepable,String done){
        try{
            commit(change.make(o));if(!o.draft.isEmpty())FinanceInbox.remove(a,o.draft);
            s.dialog.dismiss();a.render();a.show(done);
        }catch(NeedRelease need){
            AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Lepas cadangan?").setMessage(need.getMessage()).setNegativeButton("Batal",null)
                .setPositiveButton("Lepas",(d,w)->{o.release=true;attempt(s,change,o,keepable,done);});
            if(keepable)b.setNeutralButton("Lepas, cadangkan hasilnya",(d,w)->{o.release=true;o.keep=true;attempt(s,change,o,true,done);});
            b.show();
        }catch(Exception e){a.store.reload();s.fail(e);}
    }
    /** Offer payments that already left the wallet, then show the effect before saving. */
    private void settle(MainActivity.Sheet s,JSONObject t,long cash){
        String account=t.optString("account");List<String> ids=new ArrayList<>(),names=new ArrayList<>();
        for(JSONObject o:AssetLogic.matches(data(),account,cash,t.optString("day"))){ids.add("tx:"+o.optString("id"));names.add("Hubungkan ke catatan "+day(o.optString("date"))+" · "+(o.optString("note").isEmpty()?a.labelOf("category",o.optString("category")):o.optString("note")));}
        JSONArray drafts=FinanceInbox.drafts(a);
        for(int i=0;i<drafts.length();i++){
            JSONObject o=drafts.optJSONObject(i);String from=o.optString("account",FinanceLogic.UNKNOWN);
            if(o.optLong("amount")!=cash||o.optString("type").equals("income")||!(from.equals(account)||from.equals(FinanceLogic.UNKNOWN)))continue;
            if(Math.abs(LocalDate.parse(o.optString("date")).toEpochDay()-LocalDate.parse(t.optString("day")).toEpochDay())>1)continue;
            ids.add("draft:"+o.optString("id"));names.add("Hubungkan ke usulan "+o.optString("source")+" · "+day(o.optString("date")));
        }
        if(ids.isEmpty()){save(s,t,false,new Options());return;}
        choose(Logic.money(cash)+" sudah pernah tercatat?",ids,names,"Bukan, ini pembayaran lain",()->save(s,t,false,new Options()),pick->{
            Options o=new Options();boolean row=pick.startsWith("tx:");if(row)o.link=pick.substring(3);else o.draft=pick.substring(6);
            Inst i=AssetLogic.inst(data(),t.optString("inst"));long now=FinanceLogic.wallets(data()).getOrDefault(account,0L);
            new AlertDialog.Builder(a).setTitle("Hubungkan ke pembelian ini?").setMessage("+"+AssetLogic.units(AssetLogic.dec(t,"qty"))+" "+i.unit+" · modal "+Logic.money(cash)+"\n"+a.labelOf("account",account)+": "+Logic.money(now)+" → "+Logic.money(row?now:now-cash)
                +(row?"\n\nSaldo sudah berkurang oleh catatan ini, jadi tidak dipotong lagi. Catatannya pindah dari pengeluaran menjadi pembelian aset.":"\n\nUsulan notifikasi dianggap selesai dan tidak perlu dicatat lagi."))
                .setNegativeButton("Batal",null).setPositiveButton("Hubungkan",(d,w)->save(s,t,false,o)).show();
        });
    }

    // ---------------------------------------------------------- asset detail
    private void detail(String key,int days){
        JSONObject d=data(),p=prices();Pos x=AssetLogic.book(d).get(key);if(x==null)return;Inst i=x.inst;String basis=AssetLogic.basis(d,key);
        PriceLogic.Quote q=PriceLogic.latest(p,i,basis);BigDecimal value=q==null?null:q.idr.multiply(x.qty);
        MainActivity.Sheet s=a.new Sheet(i.name);LinearLayout c=a.tile(s.body);a.gap(c,8);
        a.add(c,a.txt(value==null?"Belum dinilai":m(value),26,MainActivity.WHITE,true));a.add(c,a.txt("Perkiraan nilai · sebelum biaya jual",12,MainActivity.MUTED,false));a.gap(c,8);
        line(c,"Jumlah",u(x.qty,i),MainActivity.WHITE,null);line(c,"Disimpan di",AssetLogic.locName(d,x.loc),MainActivity.WHITE,null);
        line(c,"Modal tersisa",x.known?m(x.cost):"Belum diketahui",MainActivity.WHITE,null);
        BigDecimal gain=value==null||!x.known?null:value.subtract(x.cost);
        line(c,"Laba/rugi belum terealisasi",gain==null?"Belum diketahui":m(gain),tint(gain),null);
        line(c,"Laba/rugi sudah terealisasi",!x.realizedKnown?"Belum lengkap":m(x.realized),x.realizedKnown?tint(x.realized):MainActivity.MUTED,null);
        BigDecimal kept=AssetLogic.reservedAt(d,AssetLogic.unit(key));if(kept.signum()>0)line(c,"Dicadangkan untuk tujuan",u(kept,i),MainActivity.WHITE,null);
        LinearLayout g=a.tile(s.body);a.gap(g,8);
        tabs(g,new String[]{"7 hari","30 hari","1 tahun","Semua"},days==7?0:days==30?1:days==365?2:3,n->{s.dialog.dismiss();detail(key,new int[]{7,30,365,0}[n]);});
        List<Point> points=AssetLogic.history(d,p,key,days==0?null:today().minusDays(days-1),today());
        if(points.isEmpty())a.notice(g,"Belum ada harga pada rentang ini.");
        else{
            AssetChart chart=new AssetChart(a,points);Point first=points.get(0),last=points.get(points.size()-1);
            chart.setContentDescription("Grafik nilai "+i.name+" sejak "+day(first.day)+", "+m(first.value)+" menjadi "+m(last.value));
            g.addView(chart,new LinearLayout.LayoutParams(-1,a.dp(130)));
            BigDecimal lo=first.value,hi=first.value;boolean copied=false;for(Point pt:points){lo=lo.min(pt.value);hi=hi.max(pt.value);copied|=pt.estimated;}
            a.notice(g,"Titik pertama "+day(first.day)+" · terendah "+m(lo)+" · tertinggi "+m(hi)+(last.temporary?" · hari ini sementara":"")+(copied?" · abu-abu memakai harga hari lain":""));
        }
        LinearLayout b=a.tile(s.body);a.gap(b,8);
        a.add(b,a.txt("Dasar harga: "+(basis.equals("auto")?"acuan online":"manual"),15,MainActivity.WHITE,true));a.gap(b,3);a.notice(b,price(q,i));

        if(i.auto.equals("gold")&&basis.equals("auto"))a.notice(b,"Spot emas murni, bukan harga jual kembali batangan, perhiasan atau tabungan emas.");
        if(!i.auto.isEmpty()){
            PriceLogic.Quote cmp=PriceLogic.latest(p,i,basis.equals("auto")?"manual":"auto");
            if(cmp!=null&&(q==null||cmp.manual!=q.manual))a.notice(b,"Pembanding, tidak dijumlahkan: "+price(cmp,i));
            a.button(b,basis.equals("auto")?"Pakai harga manual":"Pakai acuan online",false,()->{
                try{a.store.reload();commit(AssetLogic.setBasis(data(),key,basis.equals("auto")?"manual":"auto"));s.dialog.dismiss();a.render();detail(key,days);}catch(Exception e){a.store.reload();s.fail(e);}
            });
        }
        a.button(b,"Catat harga",false,()->{s.dialog.dismiss();manual(i,key);});links(b,i);
        transactions(s.body,key);
        a.weight(s.footer,a.action("+ Transaksi",true,()->{s.dialog.dismiss();add();}));s.showSheet();
    }
    private int tint(BigDecimal v){return v==null?MainActivity.MUTED:v.signum()<0?MainActivity.RED:MainActivity.MINT;}
    private void links(LinearLayout parent,Inst i){
        if(i==AssetLogic.BTC)a.button(parent,"Lihat grafik BTC/USD ↗",false,()->openLink(PriceLogic.LINK_BTC));
        if(i.auto.equals("gold")){a.button(parent,"Lihat grafik ↗",false,()->openLink(PriceLogic.LINK_GOLD));a.button(parent,"Buyback ANTAM ↗",false,()->openLink(PriceLogic.LINK_BUYBACK));}
    }
    private void manual(Inst i,String key){
        MainActivity.Sheet s=a.new Sheet("Harga "+i.name);
        a.notice(s.body,i.cls.equals("gold")?"Isi harga yang kamu terima saat menjual, per gram. Penyedia bisa menyebutnya harga jual atau buyback.":"Isi harga rupiah per "+i.unit+".");
        EditText v=money(s.body,"Harga per "+i.unit,0);
        Spinner kind=a.spinner(s.body,"Jenis harga",PriceLogic.MANUAL,i.cls.equals("gold")?0:i.cls.equals("fund")?2:i.cls.equals("stock")?3:4);
        LinearLayout b=a.tile(s.body);MainActivity.MoneyField date=a.new MoneyField(b,"Tanggal berlaku","date",today().toString());
        if(i.auto.equals("gold"))a.button(s.body,"Buka buyback ANTAM ↗",false,()->openLink(PriceLogic.LINK_BUYBACK));
        s.submit("Simpan harga",()->{
            BigDecimal n=BigDecimal.valueOf(a.amount(v,false));
            synchronized(PriceStore.class){if(!PriceStore.write(a,PriceLogic.manual(prices(),i.id,n,PriceLogic.MANUAL[kind.getSelectedItemPosition()],LocalDate.parse(date.key),Instant.now())))throw new Exception("Harga belum tersimpan.");}
            if(key!=null&&AssetLogic.basis(data(),key).equals("auto"))a.show("Tersimpan sebagai pembanding. Pilih “Pakai harga manual” untuk memakainya.");else a.show("Harga tersimpan");
            return true;
        },null);
    }

    // ----------------------------------------------------------------- goals
    private void goals(LinearLayout content){
        JSONObject d=data(),p=prices();shortages(content);
        String main=AssetLogic.mainGoal(d).optString("id");boolean emergency=false;
        for(JSONObject g:AssetLogic.goals(d)){
            if(g.optString("name").equalsIgnoreCase("Dana darurat"))emergency=true;
            if(g.optBoolean("closed"))continue;
            String id=g.optString("id");Plan x=plan(g,p);LinearLayout c=a.card(content),head=a.row();
            a.weight(head,a.txt(g.optString("name")+(x.target>0?" · "+m(x.target):""),17,MainActivity.WHITE,true));
            if(id.equals(main))eye(head);else head.addView(a.action("Jadikan utama",false,()->{try{a.store.reload();commit(AssetLogic.setMain(data(),id));a.render();}catch(Exception e){a.show(e.getMessage());}}));
            a.add(c,head);
            a.add(c,a.txt(x.target>0?pct(BigDecimal.valueOf(x.cash),x.target)+" tunai":m(x.cash)+" tunai",20,MainActivity.MINT,true));
            if(x.target>0){a.gap(c,3);a.progress(c,hidden()?0:bar(BigDecimal.valueOf(x.cash),x.target));}
            a.gap(c,5);a.add(c,a.txt(sentence(g,x),14,MainActivity.WHITE,false));a.gap(c,4);
            if(x.estimate.signum()>0||x.unpriced>0)a.notice(c,estimate(x));
            a.notice(c,"Tenggat "+x.date.format(SHORT_DAY)+" · setoran "+("week".equals(g.optString("every"))?"mingguan":"bulanan, tanggal "+g.optInt("day"))+(x.deposited?" · periode ini sudah disetor":" · periode ini belum disetor"));
            if(AssetLogic.WEDDING.equals(id)){long fund=Logic.totals(0,d.optJSONArray("transactions"),"")[1];if(fund>0)a.notice(c,m(fund)+" di antaranya dari Tabung nikah yang sudah ada.");}
            boolean open=expandedGoal.equals(id);
            a.button(c,"Cadangkan",id.equals(main),()->reserve(id));a.button(c,open?"Tutup rincian":"Rincian",false,()->{expandedGoal=open?"":id;a.render();});a.button(c,"Edit",false,()->editGoal(g));
            if(open)goalDetail(c,g,x,p);
        }
        LinearLayout c=a.card(content);a.add(c,a.txt("Tujuan lain",16,MainActivity.WHITE,true));a.notice(c,"Cadangan hanya menandai uang atau unit. Saldo dompet tidak berkurang.");
        a.button(c,"+ Tujuan",false,()->editGoal(null));
        if(!emergency)a.button(c,"Contoh: Dana darurat",false,()->editGoal(Store.obj("name","Dana darurat","target",0L,"date",today().plusYears(1).toString(),"every","month","day",1)));
    }
    private void goalDetail(LinearLayout c,JSONObject g,Plan now,JSONObject p){
        String id=g.optString("id");a.gap(c,8);a.divider(c);a.gap(c,8);
        LocalDate alt=g.has("alt")?LocalDate.parse(g.optString("alt")):now.date.plusYears(1);Plan b=AssetLogic.plan(data(),p,g,alt,today());
        a.add(c,a.txt("Bandingkan tenggat",15,MainActivity.WHITE,true));
        for(Plan x:new Plan[]{now,b})line(c,x.date.format(SHORT_DAY),x.target==0?"Isi target dahulu":x.shortCash()==0?"Sudah tercapai":x.overdue?"Sudah lewat · kurang "+m(x.shortCash()):x.left==0?"Tidak ada jadwal":m(x.each(x.shortCash()))+" × "+x.left+" setoran",MainActivity.WHITE,null);
        a.gap(c,6);a.add(c,a.txt("Cadangan",15,MainActivity.WHITE,true));Map<String,BigDecimal> all=AssetLogic.reserved(data(),id);
        if(all.isEmpty())a.notice(c,"Belum ada cadangan dari dompet atau aset.");
        for(Map.Entry<String,BigDecimal> e:all.entrySet())line(c,AssetLogic.srcName(data(),e.getKey()),hidden()?"•••":AssetLogic.amount(data(),e.getKey(),e.getValue()),MainActivity.WHITE,()->move(id,0,e.getKey()));
        JSONArray h=AssetLogic.root(data()).optJSONArray("allocs");int n=0;
        for(int i=h==null?-1:h.length()-1;i>=0&&n<12;i--){
            JSONObject o=h.optJSONObject(i);if(!id.equals(o.optString("goal")))continue;
            if(n++==0){a.gap(c,6);a.add(c,a.txt("Riwayat alokasi",15,MainActivity.WHITE,true));}
            BigDecimal v=AssetLogic.dec(o,"delta");a.notice(c,day(o.optString("day"))+" · "+(v.signum()>0?"+":"−")+(hidden()?"•••":AssetLogic.amount(data(),o.optString("src"),v.abs()))+" · "+AssetLogic.srcName(data(),o.optString("src"))+" · "+o.optString("why"));
        }
    }
    private void editGoal(JSONObject g){
        boolean create=g==null||!g.has("id"),wedding=!create&&AssetLogic.WEDDING.equals(g.optString("id"));String id=create?AssetLogic.newId("goal"):g.optString("id");
        MainActivity.Sheet s=a.new Sheet(create?"Tujuan baru":"Edit tujuan");
        EditText name=a.input(s.body,"Nama",g==null?"":g.optString("name"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,false);
        EditText target=money(s.body,"Target (kosongkan jika belum tahu)",g==null?0:g.optLong("target"));
        LocalDate date=g==null?today().plusYears(1):LocalDate.parse(g.optString("date"));LinearLayout t=a.tile(s.body);
        MainActivity.MoneyField first=a.new MoneyField(t,"Tenggat","date",date.toString()),second=a.new MoneyField(t,"Pembanding","date",g!=null&&g.has("alt")?g.optString("alt"):date.plusYears(1).toString());
        a.notice(s.body,"Satu tujuan bisa membandingkan dua tenggat, misalnya 2027 dan 2028, tanpa menggandakan dana.");
        Spinner every=a.spinner(s.body,"Jadwal setoran",new String[]{"Bulanan","Mingguan"},g!=null&&"week".equals(g.optString("every"))?1:0);
        EditText day=a.input(s.body,"Tanggal setoran (1–31), atau hari (1 = Senin)",""+(g==null?1:g.optInt("day",1)),InputType.TYPE_CLASS_NUMBER,false);
        if(!create&&!wedding)a.button(s.body,"Tutup tujuan",false,()->a.confirm("Tutup tujuan?","Tujuan disembunyikan. Riwayat alokasinya tetap tersimpan.",()->{
            try{a.store.reload();JSONObject x=AssetLogic.goal(data(),id);Store.put(x,"closed",true);commit(AssetLogic.saveGoal(data(),x));s.dialog.dismiss();a.render();}catch(Exception e){a.store.reload();s.fail(e);}
        }));
        s.submit("Simpan",()->{
            int n;try{n=Integer.parseInt(a.text(day));}catch(NumberFormatException e){throw new Exception("Isi tanggal atau hari setoran.");}
            JSONObject x=Store.obj("id",id,"name",a.text(name),"target",a.amount(target,true),"date",first.key,"alt",second.key,"every",every.getSelectedItemPosition()==1?"week":"month","day",n);
            a.store.reload();commit(AssetLogic.saveGoal(data(),x));return true;
        },null);
    }
    private List<String> sources(){
        List<String> out=new ArrayList<>();JSONObject d=data();
        for(String w:FinanceLogic.Catalog.ids(d,"account",true))if(AssetLogic.free(d,AssetLogic.cash(w)).signum()>0)out.add(AssetLogic.cash(w));
        for(Pos p:AssetLogic.book(d).values())if(AssetLogic.free(d,AssetLogic.unit(p.key)).signum()>0)out.add(AssetLogic.unit(p.key));
        return out;
    }
    private void reserve(String goal){
        List<String> from=sources();if(from.isEmpty()){a.show("Belum ada kas atau unit yang bebas.");return;}
        JSONObject g=AssetLogic.goal(data(),goal);MainActivity.Sheet s=a.new Sheet("Cadangkan · "+g.optString("name"));String id=Store.id();
        amountForm(s,from.get(0),()->sources(),src->"Bebas "+AssetLogic.amount(data(),src,AssetLogic.free(data(),src)),"Uang tetap di dompet yang sama dan tidak dicatat sebagai pengeluaran.","Cadangkan",(src,n)->AssetLogic.reserve(data(),id,goal,src,n,Instant.now()));
    }
    /** mode 0: choose release or move for one goal. mode 1: fix a shortage, any goal. */
    private void move(String goal,int mode,String src){
        List<JSONObject> holders=new ArrayList<>(),others=new ArrayList<>();
        for(JSONObject g:AssetLogic.goals(data())){if(AssetLogic.reserved(data(),g.optString("id")).containsKey(src))holders.add(g);if(!g.optBoolean("closed"))others.add(g);}
        if(goal==null){
            if(holders.isEmpty())return;
            List<String> ids=new ArrayList<>(),names=new ArrayList<>();for(JSONObject g:holders){ids.add(g.optString("id"));names.add(g.optString("name")+" · "+AssetLogic.amount(data(),src,AssetLogic.reserved(data(),g.optString("id")).get(src)));}
            choose("Kurangi cadangan dari",ids,names,null,null,x->move(x,mode,src));return;
        }
        List<String> ids=new ArrayList<>(Collections.singletonList("")),names=new ArrayList<>(Collections.singletonList("Lepas menjadi bebas"));
        for(JSONObject g:others)if(!g.optString("id").equals(goal)){ids.add(g.optString("id"));names.add("Pindah ke "+g.optString("name"));}
        choose(AssetLogic.srcName(data(),src),ids,names,null,null,to->{
            MainActivity.Sheet s=a.new Sheet(to.isEmpty()?"Lepas cadangan":"Pindah cadangan");String id=Store.id();
            amountForm(s,src,()->Collections.singletonList(src),x->"Cadangan "+AssetLogic.amount(data(),x,AssetLogic.reserved(data(),goal).getOrDefault(x,BigDecimal.ZERO)),"Saldo dompet dan jumlah unit tidak berubah.","Simpan",
                (x,n)->to.isEmpty()?AssetLogic.reserve(data(),id,goal,x,n.negate(),Instant.now()):AssetLogic.reallocate(data(),id,goal,to,x,n,Instant.now()));
        });
    }
    private interface Act{JSONObject on(String src,BigDecimal n)throws Exception;}
    private void amountForm(MainActivity.Sheet s,String initial,java.util.function.Supplier<List<String>> options,java.util.function.Function<String,String> room,String hint,String label,Act act){
        LinearLayout t=a.tile(s.body),box=a.vertical();Field f=new Field(t,"Dari",initial);TextView left=a.txt("",13,MainActivity.MINT,false);a.add(s.body,left);a.gap(s.body,8);a.add(s.body,box);a.notice(s.body,hint);
        EditText[] input=new EditText[1];Runnable[] sync=new Runnable[1];
        sync[0]=()->{
            f.show(AssetLogic.srcName(data(),f.key),()->{
                List<String> ids=options.get(),names=new ArrayList<>();for(String x:ids)names.add(AssetLogic.srcName(data(),x));
                choose("Ambil dari",ids,names,null,null,x->{f.key=x;sync[0].run();});
            });
            left.setText(room.apply(f.key));box.removeAllViews();
            if(f.key.startsWith("kas|"))input[0]=money(box,"Nominal",0);
            else input[0]=units(box,"Jumlah unit","",new Inst[]{AssetLogic.inst(data(),f.key.split("\\|")[1])});
        };
        sync[0].run();
        s.submit(label,()->{
            a.store.reload();BigDecimal n=f.key.startsWith("kas|")?BigDecimal.valueOf(a.amount(input[0],false)):AssetLogic.quantity(a.text(input[0]),AssetLogic.inst(data(),f.key.split("\\|")[1]).scale);
            commit(act.on(f.key,n));return true;
        },null);
    }

    // ----------------------------------------------------------------- watch
    private void watch(LinearLayout content){
        JSONObject d=data(),p=prices();boolean on=PriceStore.online(a);Set<String> off=PriceStore.off(a);
        LinearLayout c=a.card(content);a.add(c,a.txt("Pantauan harga",17,MainActivity.WHITE,true));a.notice(c,"Harga di sini tidak mengubah saldo.");
        boolean any=false;
        for(Inst i:AssetLogic.insts(d)){
            if(!AssetLogic.watched(d,i.id))continue;
            if(any)a.divider(c);any=true;PriceLogic.Quote q=PriceLogic.latest(p,i,"auto"),hand=PriceLogic.latest(p,i,"manual");
            LinearLayout r=a.vertical();r.setPadding(0,a.dp(8),0,a.dp(8));r.setMinimumHeight(a.dp(48));
            a.add(r,a.txt(i.name,15,MainActivity.WHITE,true));a.add(r,a.txt(q==null&&hand==null?"Belum ada harga":price(q==null?hand:q,i),13,MainActivity.MUTED,false));
            if(q!=null&&!q.manual&&hand!=null)a.add(r,a.txt(price(hand,i),13,MainActivity.MUTED,false));
            a.tappable(r,MainActivity.CARD,10,i.name+". Buka pilihan harga",()->watchItem(i));a.add(c,r);
        }
        if(!any)a.notice(c,"Belum ada yang dipantau.");
        a.gap(c,6);a.add(c,a.txt(checked(p),12,MainActivity.MUTED,false));a.gap(c,6);
        if(on)a.button(c,"Perbarui",true,this::refresh);
        a.button(c,"Pilih pantauan",false,this::pickWatch);
        c=a.card(content);a.add(c,a.txt("Harga online",16,MainActivity.WHITE,true));
        a.notice(c,on?"Diperiksa sekitar pukul 08.00 WIB. Android bisa menundanya, dan jadwal yang terlewat dikejar saat aplikasi dibuka.":"Mati. Tidak ada permintaan harga ke internet.");
        a.button(c,on?"Matikan":"Aktifkan harga online",!on,()->{
            if(on){PriceStore.online(a,false);a.render();a.show("Harga online mati.");return;}
            a.confirm("Aktifkan harga online?","Aplikasi meminta acuan harian Bitcoin dari Currency API, harga emas dari Gold API dan kurs dari Frankfurter lewat HTTPS. Penyedia bisa melihat alamat IP dan simbol yang diminta. Saldo, jumlah aset, tujuan dan catatan tidak dikirim.",()->{PriceStore.online(a,true);a.render();run(true);});
        });
        a.notice(c,"Harga Bitcoin adalah acuan harian dalam rupiah, bukan harga real-time. Harga manual tetap tersedia.");
        for(int i=0;i<PriceLogic.SOURCES.length;i++){
            String k=PriceLogic.SOURCES[i];
            JSONObject s=PriceLogic.status(p,k);CheckBox b=new CheckBox(a);b.setText(PriceLogic.NAMES[i]);b.setTextColor(MainActivity.WHITE);b.setMinHeight(a.dp(48));
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(MainActivity.MINT));b.setChecked(!off.contains(k));b.setEnabled(on);
            b.setOnCheckedChangeListener((v,x)->{PriceStore.source(a,k,x);a.render();if(x)catchUp();});a.add(c,b);
            if(on&&s.has("error")){
                String next=s.optLong("next")>System.currentTimeMillis()?" Dicoba lagi setelah "+Instant.ofEpochMilli(s.optLong("next")).atZone(AssetLogic.WIB).format(CLOCK)+" WIB.":"";
                a.notice(c,"Terakhir gagal: "+s.optString("error")+next+" Harga valid terakhir tetap dipakai.");
            }
        }
        a.notice(c,"Sumber bisa dimatikan satu per satu tanpa menghapus harga yang sudah tersimpan. Kurs referensi berbeda dari kurs bank.");
    }
    private void watchItem(Inst i){
        MainActivity.Sheet s=a.new Sheet(i.name);JSONObject p=prices();PriceLogic.Quote q=PriceLogic.latest(p,i,"auto"),hand=PriceLogic.latest(p,i,"manual");
        if(q!=null&&!q.manual)a.notice(s.body,price(q,i));a.notice(s.body,hand==null?"Belum ada harga manual.":price(hand,i));
        links(s.body,i);a.weight(s.footer,a.action("Catat harga",true,()->{s.dialog.dismiss();manual(i,null);}));s.showSheet();
    }
    private void pickWatch(){
        MainActivity.Sheet s=a.new Sheet("Pilih pantauan");List<Inst> all=AssetLogic.insts(data());CheckBox[] boxes=new CheckBox[all.size()];
        for(int i=0;i<boxes.length;i++){CheckBox b=new CheckBox(a);b.setText(all.get(i).name);b.setTextColor(MainActivity.WHITE);b.setMinHeight(a.dp(48));b.setChecked(AssetLogic.watched(data(),all.get(i).id));boxes[i]=b;a.add(s.body,b);}
        a.add(s.body,a.action("+ Aset lain",false,()->{s.dialog.dismiss();newInst(x->{});}));
        s.submit("Simpan",()->{a.store.reload();JSONObject d=data();for(int i=0;i<boxes.length;i++)d=AssetLogic.setWatch(d,all.get(i).id,boxes[i].isChecked());commit(d);catchUp();return true;},null);
    }
    private void reminder(){
        MainActivity.Sheet s=a.new Sheet("Pengingat ringkasan");String every=AssetReminder.every(a);
        Spinner mode=a.spinner(s.body,"Frekuensi",new String[]{"Mati","Setiap hari","Mingguan"},every.equals("off")?0:every.equals("day")?1:2);
        String[] names=new String[7];for(int i=0;i<7;i++)names[i]=DayOfWeek.of(i+1).getDisplayName(java.time.format.TextStyle.FULL,ID);
        Spinner week=a.spinner(s.body,"Hari (untuk mingguan)",names,AssetReminder.weekday(a)-1);Button time=a.clock(s.body,"Jam",AssetReminder.time(a));
        a.notice(s.body,"Teks di HP, layar kunci dan jam selalu “"+AssetReminder.TEXT+"”, tanpa nominal. Android bisa menggeser waktunya beberapa menit.");
        s.submit("Simpan",()->{
            AssetReminder.set(a,new String[]{"off","day","week"}[mode.getSelectedItemPosition()],week.getSelectedItemPosition()+1,time.getText().toString());
            if(mode.getSelectedItemPosition()>0)a.requestNotifications();return true;
        },null);
    }
}
