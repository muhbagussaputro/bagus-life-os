package id.alexander.lifeos;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.UUID;
class Store {
    final Context ctx; JSONObject data;
    Store(Context c){ctx=c.getApplicationContext(); reload();}
    void reload(){
        String stored=ctx.getSharedPreferences("lifeos",0).getString("data",null);
        if(stored==null){data=defaults(); save();}
        else {try{data=new JSONObject(stored);if(!data.optBoolean("nameMigration")){if("Alexander".equals(data.optString("name")))put(data,"name","Bagus");put(data,"nameMigration",true);save();}}catch(JSONException e){throw new IllegalStateException("Data lokal tidak bisa dibaca",e);}}
    }
    boolean save(){return ctx.getSharedPreferences("lifeos",0).edit().putString("data",data.toString()).commit();}
    static void put(JSONObject obj,String k,Object v){try{obj.put(k,v);}catch(JSONException e){throw new IllegalArgumentException(e);}}
    static String id(){return UUID.randomUUID().toString();}
    static JSONObject obj(Object...args){JSONObject o=new JSONObject();for(int i=0;i<args.length;i+=2)put(o,(String)args[i],args[i+1]);return o;}
    static JSONObject defaults(){
        JSONObject o=obj("schema",1,"name","Bagus","nameMigration",true,"opening",0L,"weddingTarget",0L,"weddingDate","2027-12-31",
                         "wake","07:00","bed","23:00","incomeGoal",0L,"dayDone",new JSONObject(),
                         "transactions",new JSONArray(),"sleep",new JSONArray(),"journal",new JSONObject());
        JSONArray h=new JSONArray();
        String[][] rows={
         {"Bangun & minum air","Pagi","07:00","1111111"},
         {"Rapikan kasur dan kamar","Kebersihan","07:15","1111111"},
         {"Mandi dan sikat gigi pagi","Kebersihan","07:30","1111111"},
         {"Ibadah wajib dan doa","Ibadah","08:00","1111111"},
         {"Tentukan 3 prioritas hari ini","Produktif","08:15","1111111"},
         {"Kerjakan proyek utama","Produktif","09:00","1111100"},
         {"Belajar / tawarkan jasa","Produktif","16:00","1111100"},
         {"Bergerak / jalan kaki","Kesehatan","17:00","1111111"},
         {"Catat pemasukan & pengeluaran","Keuangan","20:00","1111111"},
         {"Mandi / sikat gigi malam","Kebersihan","21:00","1111111"},
         {"Evaluasi diri dan jurnal","Refleksi","21:30","1111111"},
         {"Kurangi layar & bersiap tidur","Tidur","22:30","1111111"},
         {"Ganti seprai & cuci pakaian","Kebersihan","10:00","0000001"}
        };
        for(String[] row:rows) h.put(obj("id",id(),"title",row[0],"category",row[1],"time",row[2],"days",row[3],"notify",false));
        put(o,"habits",h);return o;
    }
    JSONArray arr(String key){return data.optJSONArray(key);}
    JSONObject map(String key){return data.optJSONObject(key);}
    JSONObject habit(String id){JSONArray a=arr("habits");for(int i=0;i<a.length();i++){JSONObject h=a.optJSONObject(i);if(id.equals(h.optString("id")))return h;}return null;}
    boolean done(String day,String id){JSONObject d=map("dayDone").optJSONObject(day);return d!=null&&d.optBoolean(id);}
    void done(String day,String id,boolean value){JSONObject d=map("dayDone").optJSONObject(day);if(d==null){d=new JSONObject();put(map("dayDone"),day,d);}if(value)put(d,id,true);else d.remove(id);save();}
    int[] progress(LocalDate day){int total=0,done=0;JSONArray a=arr("habits");for(int i=0;i<a.length();i++){JSONObject h=a.optJSONObject(i);if(Logic.active(h,day)){total++;if(done(day.toString(),h.optString("id")))done++;}}return new int[]{done,total};}
    void delete(String list,String id){JSONArray a=arr(list);for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id"))){a.remove(i);break;}save();}
    static void validate(JSONObject d)throws Exception{
        if(d.getInt("schema")!=1)throw new Exception("Versi cadangan tidak didukung.");
        for(String k:new String[]{"habits","transactions","sleep"}){JSONArray a=d.getJSONArray(k);if(a.length()>25000)throw new Exception("Cadangan terlalu besar.");}
        d.getJSONObject("dayDone");d.getJSONObject("journal");
        d.getString("name");JSONObject w=d.optJSONObject("walletOpening");if(w!=null){for(String a:FinanceLogic.ACCOUNTS){long val=w.optLong(a,0);if(val<0||val>FinanceLogic.MAX)throw new Exception("Saldo awal per sumber tidak valid.");}if(FinanceLogic.openingTotal(w)!=d.getLong("opening"))throw new Exception("Saldo awal tidak konsisten.");}for(String k:new String[]{"opening","weddingTarget","incomeGoal"}){long n=d.getLong(k);if(Math.abs(n)>100000000000000L)throw new Exception("Jumlah tidak valid.");}
        LocalDate.parse(d.getString("weddingDate"));LocalTime.parse(d.getString("wake"));LocalTime.parse(d.getString("bed"));
        java.util.HashSet<String> ids=new java.util.HashSet<>();
        JSONArray h=d.getJSONArray("habits");
        for(int i=0;i<h.length();i++){JSONObject o=h.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");o.getString("title");o.getString("category");LocalTime.parse(o.getString("time"));if(!o.getString("days").matches("[01]{7}"))throw new Exception("Hari tidak valid.");o.getBoolean("notify");}
        JSONArray t=d.getJSONArray("transactions");ids.clear();
        for(int i=0;i<t.length();i++){JSONObject o=t.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");if(!o.getString("type").matches("income|expense|save|withdraw|transfer"))throw new Exception("Transaksi tidak valid.");long n=o.getLong("amount");if(n<=0||n>1000000000000L)throw new Exception("Jumlah tidak valid.");LocalDate.parse(o.getString("date"));o.getString("note");o.getString("category");if(o.has("account")&&!FinanceLogic.validAccount(o.getString("account")))throw new Exception("Sumber uang tidak valid.");if(o.optString("type").equals("transfer")){String from=o.optString("account"),to=o.optString("dest");if(!FinanceLogic.validAccount(from)||!FinanceLogic.validAccount(to)||from.equals(to)||FinanceLogic.UNKNOWN.equals(from)||FinanceLogic.UNKNOWN.equals(to))throw new Exception("Akun transfer tidak valid.");}if(o.has("meal")&&!FinanceLogic.validMeal(o.getString("meal")))throw new Exception("Jenis makan tidak valid.");}
        JSONArray s=d.getJSONArray("sleep");ids.clear();for(int i=0;i<s.length();i++){JSONObject o=s.getJSONObject(i);if(!ids.add(o.getString("id")))throw new Exception("ID duplikat.");long n=Logic.duration(o.getString("start"),o.getString("end"));if(n<=0||n>1440)throw new Exception("Durasi tidur tidak valid.");o.getString("type");o.getString("note");}
        JSONObject done=d.getJSONObject("dayDone");java.util.Iterator<String> keys=done.keys();while(keys.hasNext()){String day=keys.next();LocalDate.parse(day);done.getJSONObject(day);}
        JSONObject j=d.getJSONObject("journal");keys=j.keys();while(keys.hasNext()){String day=keys.next();LocalDate.parse(day);j.getString(day);}
    }
}
