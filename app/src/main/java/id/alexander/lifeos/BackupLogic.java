package id.alexander.lifeos;
import org.json.*;
import java.time.*;
import java.util.*;

/** Versioned, local-only backup format. No permission, login or updater credentials are exported. */
final class BackupLogic {
    static final String FORMAT="bagus-life-os-backup";
    static final int LIMIT=8_000_000;
    static final String[] CORE={"schema","name","nameMigration","opening","walletOpening","weddingTarget","weddingDate","wake","bed","incomeGoal","dayDone","transactions","sleep",Logic.SESSION,"journal","habits","readiness","interests","catalog",AssetLogic.ROOT,"dailyBudget"};
    static JSONObject copyFields(JSONObject source,String... keys)throws JSONException{
        JSONObject out=new JSONObject();for(String k:keys)if(source.has(k))out.put(k,source.get(k));return out;
    }
    static final class Data {
        final JSONObject ledger,finance,prices;final boolean legacy;
        Data(JSONObject l,JSONObject f,JSONObject p,boolean old){ledger=l;finance=f;prices=p;legacy=old;}
        /** Says what replaces the current data, so nothing disappears by surprise. */
        String assets(){
            if(!AssetLogic.used(ledger))return "\nAset & tujuan: tidak ada dalam cadangan ini. Jika HP ini sudah punya data aset, isinya diganti menjadi kosong.";
            JSONObject r=AssetLogic.root(ledger);
            return "\nTransaksi aset: "+r.optJSONArray("tx").length()+"\nTujuan: "+AssetLogic.goals(ledger).size()+" · Riwayat alokasi: "+r.optJSONArray("allocs").length()+"\nHarga manual dan riwayat harga ikut diganti.";
        }
        String summary(){
            return "Rutinitas: "+ledger.optJSONArray("habits").length()+"\nTransaksi: "+ledger.optJSONArray("transactions").length()+"\nCatatan tidur: "+ledger.optJSONArray("sleep").length()+"\nJurnal: "+ledger.optJSONObject("journal").length()+"\n"+(legacy?"Cadangan versi lama; pengaturan makan dan kotak transaksi yang sekarang tidak diganti.":"Usulan transaksi: "+finance.optJSONArray("drafts").length()+"\nPengaturan sumber pembayaran dan makan ikut dipulihkan.")+assets();
        }
    }
    static JSONObject archive(JSONObject ledger,JSONObject finance)throws Exception{return archive(ledger,finance,null);}
    // Version 3 only when asset data exists. Older apps then refuse the file
    // instead of silently dropping purchases; plain backups stay readable by them.
    static JSONObject archive(JSONObject ledger,JSONObject finance,JSONObject prices)throws Exception{
        JSONObject core=copyFields(ledger,CORE);validateLedger(core);
        JSONObject f=cleanFinance(finance,core);
        boolean assets=AssetLogic.used(core)||PriceLogic.hasData(prices);
        JSONObject out=new JSONObject().put("format",FORMAT).put("version",core.has("dailyBudget")?4:assets?3:2).put("created",Instant.now().toString()).put("data",core).put("finance",f);
        return assets?out.put("prices",PriceLogic.clean(prices,core)):out;
    }
    static Data parse(JSONObject doc)throws Exception{
        if(doc.has("format")){
            if(!FORMAT.equals(doc.getString("format"))||(doc.getInt("version")!=2&&doc.getInt("version")!=3&&doc.getInt("version")!=4))throw new Exception("Format cadangan tidak didukung.");
            JSONObject core=copyFields(doc.getJSONObject("data"),CORE);validateLedger(core);
            if((doc.getInt("version")==4)!=core.has("dailyBudget"))throw new Exception("Versi dan data anggaran tidak sesuai.");
            return new Data(core,cleanFinance(doc.getJSONObject("finance"),core),PriceLogic.clean(doc.optJSONObject("prices"),core),false);
        }
        JSONObject core=copyFields(doc,CORE);validateLedger(core);return new Data(core,null,PriceLogic.clean(null,core),true);
    }
    static JSONObject cleanFinance(JSONObject f,JSONObject core)throws Exception{
        JSONArray src=f.getJSONArray("sources"),pending=f.getJSONArray("drafts"),sources=new JSONArray(),drafts=new JSONArray();
        if(src.length()>30||pending.length()>200)throw new Exception("Sumber atau usulan transaksi terlalu banyak.");
        HashSet<String> ids=new HashSet<>();
        for(int i=0;i<src.length();i++){
            JSONObject o=src.getJSONObject(i);String pkg=o.getString("package"),name=o.getString("label");
            if(!pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*){1,8}")||pkg.equals("id.alexander.lifeos")||!ids.add(pkg)||name.trim().isEmpty()||name.length()>40||!FinanceLogic.Catalog.known(core,"account",o.getString("account")))throw new Exception("Sumber pembayaran cadangan tidak valid.");
            o.getBoolean("enabled");sources.put(copyFields(o,"package","label","account","enabled"));
        }
        ids.clear();
        for(int i=0;i<pending.length();i++){
            JSONObject o=pending.getJSONObject(i);String id=o.getString("id"),type=o.getString("type");
            long n=o.getLong("amount");if(id.isEmpty()||id.length()>100||!ids.add(id)||!type.matches("review|income|expense|save|withdraw|transfer")||n<0||n>FinanceLogic.MAX||!FinanceLogic.Catalog.known(core,"account",o.getString("account")))throw new Exception("Usulan transaksi cadangan tidak valid.");
            LocalDate.parse(o.getString("date"));if(o.has("dest")&&!FinanceLogic.Catalog.known(core,"account",o.getString("dest")))throw new Exception("Tujuan transaksi tidak valid.");
            if(o.has("meal")&&!FinanceLogic.validMeal(o.getString("meal")))throw new Exception("Kategori makan tidak valid.");
            drafts.put(copyFields(o,"id","received","parser","type","amount","account","dest","category","meal","date","note","source","channel"));
        }
        JSONObject no=f.getJSONObject("mealNoCost"),marks=new JSONObject();
        if(no.length()>2000)throw new Exception("Riwayat makan terlalu banyak.");
        Iterator<String> keys=no.keys();while(keys.hasNext()){String k=keys.next();if(!k.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}:[01]"))throw new Exception("Tanggal makan tidak valid.");LocalDate.parse(k.substring(0,10));if(no.getBoolean(k))marks.put(k,true);}
        JSONObject out=new JSONObject().put("sources",sources).put("drafts",drafts).put("mealNoCost",marks);
        for(int i=0;i<2;i++){String time=f.getString("mealTime"+i);if(!time.matches("[0-9]{2}:[0-9]{2}"))throw new Exception("Jam makan tidak valid.");LocalTime.parse(time);out.put("mealTime"+i,time).put("mealEnabled"+i,f.getBoolean("mealEnabled"+i));}
        return out;
    }
    static void validateLedger(JSONObject d)throws Exception{
        if(d.has("dailyBudget")){
            JSONObject plan=d.getJSONObject("dailyBudget");Logic.Budget.validate(plan);
            Iterator<String> it=plan.getJSONObject("reserves").keys();
            while(it.hasNext())if(!FinanceLogic.Catalog.known(d,"category",it.next()))throw new Exception("Kategori anggaran tidak ada.");
        }
        if(d.getInt("schema")!=1)throw new Exception("Versi cadangan tidak didukung.");
        for(String k:new String[]{"habits","transactions","sleep"}){JSONArray a=d.getJSONArray(k);if(a.length()>25000)throw new Exception("Cadangan terlalu besar.");}
        d.getJSONObject("dayDone");d.getJSONObject("journal");
        FinanceLogic.Catalog.validate(d);
        d.getString("name");JSONObject w=d.optJSONObject("walletOpening");if(w!=null){Iterator<String> it=w.keys();while(it.hasNext()){String a=it.next();if(!FinanceLogic.Catalog.known(d,"account",a))throw new Exception("Dompet tidak ditemukan.");long val=w.getLong(a);if(val<0||val>FinanceLogic.MAX)throw new Exception("Saldo awal per sumber tidak valid.");}if(FinanceLogic.openingTotal(w)!=d.getLong("opening"))throw new Exception("Saldo awal tidak konsisten.");}for(String k:new String[]{"opening","weddingTarget","incomeGoal"}){long n=d.getLong(k);if(n < -100000000000000L||n>100000000000000L)throw new Exception("Jumlah tidak valid.");}
        LocalDate.parse(d.getString("weddingDate"));LocalTime.parse(d.getString("wake"));LocalTime.parse(d.getString("bed"));
        java.util.HashSet<String> ids=new java.util.HashSet<>();
        JSONArray h=d.getJSONArray("habits");
        for(int i=0;i<h.length();i++){JSONObject o=h.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");o.getString("title");o.getString("category");LocalTime.parse(o.getString("time"));if(!o.getString("days").matches("[01]{7}"))throw new Exception("Hari tidak valid.");o.getBoolean("notify");}
        JSONArray t=d.getJSONArray("transactions");ids.clear();
        for(int i=0;i<t.length();i++){JSONObject o=t.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");if(!o.getString("type").matches("income|expense|save|withdraw|transfer")&&!AssetLogic.cashType(o.getString("type")))throw new Exception("Transaksi tidak valid.");long n=o.getLong("amount");if(n<=0||n>1000000000000L)throw new Exception("Jumlah tidak valid.");LocalDate.parse(o.getString("date"));o.getString("note");o.getString("category");
            for(String k:new String[]{"category","channel"}){
                String key=o.optString(k);
                if(key.startsWith("@")&&!FinanceLogic.Catalog.known(d,k,key))throw new Exception("Pilihan transaksi tidak ditemukan.");
            }
            if(o.has("account")&&!FinanceLogic.Catalog.known(d,"account",o.getString("account")))throw new Exception("Sumber uang tidak valid.");if(o.optString("type").equals("transfer")){String from=o.optString("account"),to=o.optString("dest");if(!FinanceLogic.Catalog.known(d,"account",from)||!FinanceLogic.Catalog.known(d,"account",to)||from.equals(to)||FinanceLogic.UNKNOWN.equals(from)||FinanceLogic.UNKNOWN.equals(to))throw new Exception("Akun transfer tidak valid.");}if(o.has("meal")&&!FinanceLogic.validMeal(o.getString("meal")))throw new Exception("Jenis makan tidak valid.");}
        AssetLogic.validate(d);
        JSONArray s=d.getJSONArray("sleep");ids.clear();for(int i=0;i<s.length();i++){JSONObject o=s.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");long n=Logic.duration(o.getString("start"),o.getString("end"));if(n<=0||n>1440)throw new Exception("Durasi tidur tidak valid.");o.getString("type");o.getString("note");}
        if(d.has(Logic.SESSION))Logic.checkSession(d.getJSONObject(Logic.SESSION),s);
        JSONObject done=d.getJSONObject("dayDone");java.util.Iterator<String> keys=done.keys();while(keys.hasNext()){String day=keys.next();LocalDate.parse(day);done.getJSONObject(day);}
        JSONObject j=d.getJSONObject("journal");keys=j.keys();while(keys.hasNext()){String day=keys.next();LocalDate.parse(day);j.getString(day);}
    }
}
