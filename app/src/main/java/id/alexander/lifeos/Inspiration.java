package id.alexander.lifeos;
import android.content.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.time.*;
import java.nio.charset.StandardCharsets;

final class Inspiration {
    static final String URL_FEED="https://raw.githubusercontent.com/muhbagussaputro/bagus-life-os/main/app/src/main/assets/inspirasi.txt";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("quotes",0);}
    static String read(InputStream in)throws Exception{
        try(InputStream s=in;ByteArrayOutputStream b=new ByteArrayOutputStream()){
            byte[] a=new byte[4096];int n;while((n=s.read(a))!=-1){if(b.size()+n>400000)throw new IOException();b.write(a,0,n);}
            return new String(b.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    static String[] today(MainActivity a){
        List<String[]> feed;
        try{feed=Growth.parse(prefs(a).getString("feed",""));}
        catch(Exception e){try{feed=Growth.parse(read(a.getAssets().open("inspirasi.txt")));}catch(Exception ex){return null;}}
        return Growth.daily(feed,a.store.data.optInt("interests",15),LocalDate.now());
    }
    static boolean busy;
    static void sync(MainActivity a,boolean manual){
        SharedPreferences p=prefs(a);
        if(busy||(!manual&&(!p.getBoolean("auto",true)||Logic.today().equals(p.getString("attempt","")))))return;
        busy=true;p.edit().putString("attempt",Logic.today()).apply();
        new Thread(()->{
            HttpURLConnection h=null;boolean ok=false;
            try{h=(HttpURLConnection)new URL(URL_FEED).openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(10000);
                if(h.getResponseCode()!=200)throw new IOException();
                String data=read(h.getInputStream());Growth.parse(data);
                p.edit().putString("feed",data).putString("date",Logic.today()).apply();ok=true;
            }catch(Exception ignored){}finally{if(h!=null)h.disconnect();}
            boolean success=ok;
            a.runOnUiThread(()->{busy=false;if(!a.liveUpdateUi())return;if(manual){a.show(success?"Katalog diperbarui.":"Koneksi gagal. Koleksi offline tetap tersedia.");if(a.tab==0||a.tab==4)a.render();}});
        },"inspiration").start();
    }
}
