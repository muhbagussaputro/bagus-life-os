package id.alexander.lifeos;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.json.*;
public final class Logic {
    private Logic(){}
    public static final DateTimeFormatter DAY = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static String today(){return LocalDate.now().format(DAY);}
    public static String now(){return LocalDateTime.now().format(STAMP);}
    public static boolean active(JSONObject h, LocalDate day){
        String days=h.optString("days","1111111");
        int i=day.getDayOfWeek().getValue()-1;
        return days.length()==7 && days.charAt(i)=='1';
    }
    static JSONObject firstPending(JSONArray habits,JSONObject checked,LocalDate day){
        JSONObject first=null;
        for(int i=0;i<habits.length();i++){
            JSONObject h=habits.optJSONObject(i);
            if(h==null||!active(h,day)||(checked!=null&&checked.optBoolean(h.optString("id"))))continue;
            if(first==null||h.optString("time").compareTo(first.optString("time"))<0)first=h;
        }
        return first;
    }
    static boolean validReminder(JSONObject habit,String day,LocalDate today,boolean done){
        return habit!=null && habit.optBoolean("notify") && !done
            && today.toString().equals(day) && active(habit,today);
    }
    static ZonedDateTime snoozeUntil(ZonedDateTime now){
        ZonedDateTime later=now.plusMinutes(10);
        return later.toLocalDate().equals(now.toLocalDate())?later:null;
    }
    public static ZonedDateTime nextAlarm(JSONObject h, ZonedDateTime now){
        LocalTime time=LocalTime.parse(h.optString("time","07:00"),CLOCK);
        for(int i=0;i<8;i++){
            LocalDate day=now.toLocalDate().plusDays(i);
            if(!active(h,day)) continue;
            ZonedDateTime candidate=ZonedDateTime.of(day,time,now.getZone());
            if(candidate.isAfter(now))return candidate;
        }
        return null;
    }
    public static long duration(String start,String end){
        return Duration.between(LocalDateTime.parse(start,STAMP),LocalDateTime.parse(end,STAMP)).toMinutes();
    }
    public static long[] totals(long opening,JSONArray tx,String day){
        long available=opening, fund=0, in=0, out=0;
        for(int i=0;i<tx.length();i++){
            JSONObject t=tx.optJSONObject(i); if(t==null)continue;
            long amount=t.optLong("amount",0);
            boolean isDay=day.equals(t.optString("date"));
            switch(t.optString("type")){
                case "income": available+=amount; if(isDay) in+=amount; break;
                case "expense": available-=amount; if(isDay) out+=amount; break;
                case "save": available-=amount; fund+=amount; break;
                case "withdraw": available+=amount; fund-=amount; break;
            }
        }
        return new long[]{available,fund,in,out};
    }
    public static String money(long value){return "Rp"+String.format(new Locale("id","ID"),"%,d",value);}
}
