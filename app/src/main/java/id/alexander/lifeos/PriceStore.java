package id.alexander.lifeos;

import android.content.*;
import org.json.*;
import java.util.*;

/** Prices and their switches live apart from the ledger, so a refresh cannot overwrite a transaction. */
final class PriceStore {
    private PriceStore(){}
    static SharedPreferences prefs(Context c){return c.getApplicationContext().getSharedPreferences("prices",Context.MODE_PRIVATE);}
    static synchronized JSONObject read(Context c){
        try{return new JSONObject(prefs(c).getString("data","{}"));}catch(JSONException e){return new JSONObject();}
    }
    static synchronized boolean write(Context c,JSONObject p){return prefs(c).edit().putString("data",p.toString()).commit();}
    static synchronized boolean finish(Context c,JSONObject refreshed){return write(c,PriceLogic.merge(read(c),refreshed));}
    /** Restore: prices are replaced, switches and request counters of this phone stay. */
    static synchronized boolean replace(Context c,JSONObject incoming){
        JSONObject now=read(c),out=AssetLogic.copy(incoming==null?new JSONObject():incoming);
        for(String k:new String[]{"status","pairsAt"})if(now.has(k))FinanceLogic.put(out,k,now.opt(k));
        return write(c,out);
    }
    static boolean online(Context c){return prefs(c).getBoolean("online",false);}
    static Set<String> off(Context c){return new HashSet<>(prefs(c).getStringSet("off",Collections.emptySet()));}
    static void online(Context c,boolean on){prefs(c).edit().putBoolean("online",on).commit();PriceClient.schedule(c,true);}
    static void source(Context c,String key,boolean on){Set<String> s=off(c);if(on)s.remove(key);else s.add(key);prefs(c).edit().putStringSet("off",s).commit();}
    static long lastManual(Context c){return prefs(c).getLong("lastManual",0);}
}
