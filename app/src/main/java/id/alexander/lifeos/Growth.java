package id.alexander.lifeos;
import java.time.*;
import java.util.*;
import org.json.*;

final class Growth {
    static final String[] topics={"Keuangan","Kebiasaan","Karier","Ketenangan"};
    static String source(String author){
        switch(author){
            case "Warren Buffett":return "https://www.berkshirehathaway.com/letters/letters.html";
            case "Naval Ravikant":return "https://nav.al/rich";
            case "James Clear":return "https://jamesclear.com/atomic-habits";
            case "Marcus Aurelius":return "https://www.gutenberg.org/ebooks/55317";
            default:return "";
        }
    }
    static List<String[]> parse(String feed){
        List<String[]> out=new ArrayList<>();Set<String> found=new HashSet<>(),seen=new HashSet<>();
        for(String line:feed.split("\\n")){
            String[] p=line.trim().split("[|]",-1);
            if(p.length!=4||!Arrays.asList(topics).contains(p[0])||source(p[1]).isEmpty()||p[2].isEmpty()||p[3].isEmpty()||line.length()>600||!seen.add(p[2]))throw new IllegalArgumentException();
            out.add(p);found.add(p[0]);
        }
        if(found.size()!=topics.length||out.size()>1500)throw new IllegalArgumentException();
        return out;
    }
    static String[] daily(List<String[]> all,int mask,LocalDate date){
        if(mask<1||mask>15)mask=15;
        List<List<String[]>> groups=new ArrayList<>();
        for(int i=0;i<4;i++)if((mask&(1<<i))!=0){
            List<String[]> group=new ArrayList<>();
            for(String[] q:all)if(topics[i].equals(q[0]))group.add(q);
            groups.add(group);
        }
        int d=(int)date.toEpochDay();
        List<String[]> pick=groups.get(Math.floorMod(d,groups.size()));
        return pick.get(Math.floorMod(Math.floorDiv(d,groups.size()),pick.size()));
    }
    static final class Stats {
        int journal,active,checks,nights,daysMoney;
        long income,spent,minutes;
        String category="";long biggest;
        Stats(JSONObject data,LocalDate end,int days){
            String lo=end.minusDays(days-1).toString(),hi=end.toString();
            JSONObject done=data.optJSONObject("dayDone"),j=data.optJSONObject("journal");
            for(int n=0;n<days;n++){
                String key=end.minusDays(n).toString();
                if(j!=null&&!j.optString(key).trim().isEmpty())journal++;
                JSONObject o=done==null?null:done.optJSONObject(key);
                if(o!=null){int before=checks;Iterator<String> it=o.keys();while(it.hasNext())if(o.optBoolean(it.next()))checks++;if(before<checks)active++;}
            }
            Map<String,Long> totals=new TreeMap<>();Set<String> dates=new HashSet<>();
            JSONArray tx=data.optJSONArray("transactions");
            for(int i=0;tx!=null&&i<tx.length();i++){
                JSONObject o=tx.optJSONObject(i);String day=o.optString("date");
                if(day.compareTo(lo)<0||day.compareTo(hi)>0)continue;
                long a=o.optLong("amount");String type=o.optString("type");
                if(type.equals("income"))income+=a;
                else if(type.equals("expense")){spent+=a;String k=o.optString("category","Lainnya");totals.put(k,totals.getOrDefault(k,0L)+a);}
                else continue;
                dates.add(day);
            }
            daysMoney=dates.size();
            for(Map.Entry<String,Long> e:totals.entrySet())if(e.getValue()>biggest){biggest=e.getValue();category=FinanceLogic.Catalog.label(data,"category",e.getKey());}
            JSONArray sleep=data.optJSONArray("sleep");
            for(int i=0;sleep!=null&&i<sleep.length();i++){
                JSONObject o=sleep.optJSONObject(i);String endTime=o.optString("end");
                if(!"Tidur malam".equals(o.optString("type"))||endTime.length()<10)continue;
                String day=endTime.substring(0,10);
                if(day.compareTo(lo)>=0&&day.compareTo(hi)<=0){minutes+=Logic.duration(o.optString("start"),endTime);nights++;}
            }
        }
        String next(int days){
            if(active==0)return "Pilih satu rutinitas singkat untuk besok. Centang setelah selesai agar progres terlihat.";
            if(active*2<days)return "Coba kaitkan satu rutinitas dengan kegiatan yang sudah rutin, lalu lihat lagi setelah 7 hari.";
            if(journal*3<days)return "Setelah mencentang rutinitas malam, tulis satu kalimat tentang hal yang membantumu hari ini.";
            if(daysMoney==0)return "Mulai dengan mencatat satu transaksi berikutnya beserta sumber uangnya.";
            if(biggest>0)return "Buka kategori "+category+" dan tinjau tiga pengeluaran terakhir. Mana yang paling bermanfaat?";
            return "Pilih satu kebiasaan yang paling membantu dan tulis cara mempertahankannya minggu depan.";
        }
    }
}
