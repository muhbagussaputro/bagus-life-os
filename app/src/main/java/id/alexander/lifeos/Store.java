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
        JSONObject o=obj("schema",1,"name","Pengguna","nameMigration",true,"opening",0L,"weddingTarget",0L,"weddingDate","2027-12-31",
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
    static void validate(JSONObject d)throws Exception{BackupLogic.validateLedger(d);}
}
