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
    static boolean dueForPopup(JSONObject task,boolean done,ZonedDateTime now,long pausedUntil){
        if(task==null||task.optString("id").isEmpty()||pausedUntil>now.toInstant().toEpochMilli())return false;
        LocalDate today=now.toLocalDate();
        if(!validReminder(task,today.toString(),today,done))return false;
        try{return !LocalTime.parse(task.optString("time")).isAfter(now.toLocalTime());}
        catch(DateTimeException invalid){return false;}
    }
    static JSONObject nextPopup(JSONArray tasks,JSONObject done,java.util.Map<String,?> pauses,ZonedDateTime now){
        JSONObject first=null;
        for(int i=0;i<tasks.length();i++){
            JSONObject task=tasks.optJSONObject(i);if(task==null)continue;
            String id=task.optString("id");Object until=pauses.get(id);
            if(!dueForPopup(task,done!=null&&done.optBoolean(id),now,until instanceof Long?(Long)until:0L))continue;
            if(first==null||task.optString("time").compareTo(first.optString("time"))<0)first=task;
        }
        return first;
    }
    static long popupPauseUntil(ZonedDateTime now){
        ZonedDateTime later=snoozeUntil(now);
        return (later==null?now.toLocalDate().plusDays(1).atStartOfDay(now.getZone()):later).toInstant().toEpochMilli();
    }
    static final class CheckIn {
        enum Result { ASK, RETURN, COMPLETE, PAUSE, IGNORE }
        final long shown;
        boolean asking,quick,closed;
        long asked;
        CheckIn(long elapsed){shown=elapsed;}
        Result finish(long elapsed){
            if(closed||asking)return Result.IGNORE;
            asking=true;asked=elapsed;quick=elapsed-shown<10000;
            return Result.ASK;
        }
        Result answer(boolean yes,long elapsed){
            // Do not let the second tap of a double-tap mark a habit complete.
            if(closed||!asking||elapsed-asked<500)return Result.IGNORE;
            asking=false;
            if(yes)return Result.RETURN;
            closed=true;return Result.COMPLETE;
        }
        Result pause(){
            if(closed)return Result.IGNORE;
            closed=true;return Result.PAUSE;
        }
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
    // A scheduled session is just a local start time. No service needs to run overnight.
    static final String SESSION="sleepSession";
    static final String[] SLEEP_TYPES={"Tidur malam","Tidur siang"};
    static LocalDateTime minute(LocalDateTime t){return t.withSecond(0).withNano(0);}
    static LocalDateTime nextSleep(LocalDateTime now,LocalTime at){
        LocalDateTime proposed=minute(now.toLocalDate().atTime(at));
        return proposed.isBefore(minute(now))?proposed.plusDays(1):proposed;
    }
    static LocalDateTime sleepStart(JSONObject session){
        return LocalDateTime.parse(session.optString("start"),STAMP);
    }
    static void checkSession(JSONObject session,JSONArray history)throws Exception{
        String start=session.getString("start"),type=session.getString("type");
        if(session.getString("id").trim().isEmpty()||!sleepStart(session).format(STAMP).equals(start)
            ||!(type.equals(SLEEP_TYPES[0])||type.equals(SLEEP_TYPES[1])))
            throw new Exception("Sesi tidur tidak valid.");
        for(int i=0;i<history.length();i++){
            JSONObject other=history.getJSONObject(i);
            if(other.getString("id").equals(session.getString("id"))||other.getString("end").compareTo(start)>0)
                throw new Exception("Jam mulai bertabrakan dengan riwayat tidur.");
        }
    }
    static void requireSession(JSONObject data,String expected)throws Exception{
        JSONObject previous=data.optJSONObject(SESSION);
        if(expected==null?previous!=null:previous==null||!expected.equals(previous.optString("id")))
            throw new Exception("Sesi sudah berubah. Buka kembali menu Tidur.");
    }
    static void planSleep(JSONObject data,String previous,String id,LocalDateTime start,String type)throws Exception{
        requireSession(data,previous);
        JSONObject session=new JSONObject().put("start",start.format(STAMP)).put("type",type).put("id",id);
        checkSession(session,data.getJSONArray("sleep"));
        data.put(SESSION,session);
    }
    // Replace the history only once validation succeeds. Ending a session and
    // appending its record are persisted in the same ledger commit.
    static void saveSleep(JSONObject data,JSONObject row,boolean editing,String finishing,LocalDateTime now)throws Exception{
        String start=row.getString("start"),end=row.getString("end");
        long n=duration(start,end);
        if(n<=0)throw new Exception("Jam bangun harus setelah jam mulai. Durasi minimal 1 menit.");
        if(n>1440)throw new Exception("Lebih dari 24 jam. Sesuaikan waktu tidur dan bangun.");
        if(LocalDateTime.parse(end,STAMP).isAfter(now))throw new Exception("Waktu bangun belum terjadi.");
        if(finishing!=null)requireSession(data,finishing);
        JSONObject session=data.optJSONObject(SESSION);
        if(finishing==null&&session!=null&&end.compareTo(session.getString("start"))>0)
            throw new Exception("Ada sesi tidur yang belum selesai.");
        JSONArray history=data.getJSONArray("sleep"),out=new JSONArray();
        boolean found=false;
        for(int i=0;i<history.length();i++){
            JSONObject other=history.getJSONObject(i);
            if(row.getString("id").equals(other.getString("id"))){
                if(!editing)throw new Exception("Sesi sudah tercatat.");
                found=true;continue;
            }
            if(start.compareTo(other.getString("end"))<0&&end.compareTo(other.getString("start"))>0)
                throw new Exception("Sesi bertabrakan dengan riwayat tidur.");
            out.put(other);
        }
        if(editing&&!found)throw new Exception("Sesi sudah dihapus.");
        data.put("sleep",out.put(row));
        if(finishing!=null)data.remove(SESSION);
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
                // Asset purchases change the form of money. They are not income or spending.
                case AssetLogic.BUY: case AssetLogic.FEE: available-=amount; break;
                case AssetLogic.SELL: available+=amount; break;
            }
        }
        return new long[]{available,fund,in,out};
    }
    public static String money(long value){return "Rp"+String.format(new Locale("id","ID"),"%,d",value);}

    /** Pure projection of confirmed ledger rows. No second balance to keep in sync. */
    static final class Budget {
        final LocalDate start,end;
        final long days,limit,spent,remaining,held,free,todayLeft;
        final Long tomorrow;
        final java.util.Map<String,Long> reserves=new java.util.LinkedHashMap<>();

        static LocalDate payday(YearMonth month,int day){
            return month.atDay(Math.min(day,month.lengthOfMonth()));
        }
        static long amount(JSONObject obj,String key)throws Exception{
            String s=String.valueOf(obj.get(key));
            if(!s.matches("[0-9]{1,13}")||Long.parseLong(s)>1000000000000L)
                throw new Exception("Periksa nominal anggaran.");
            return Long.parseLong(s);
        }
        static void validate(JSONObject cfg)throws Exception{
            int day=cfg.getInt("day");
            if(day<0||day>31)throw new Exception("Tanggal gajian harus 1–31.");
            LocalDate first=LocalDate.parse(cfg.getString("start")), last=LocalDate.parse(cfg.getString("end"));
            if(day==0&&(last.isBefore(first)||last.toEpochDay()-first.toEpochDay()>=366))
                throw new Exception("Pilih periode 1–366 hari.");
            long fund=amount(cfg,"fund"),total=amount(cfg,"fixed");
            JSONObject map=cfg.getJSONObject("reserves");
            if(map.length()>200)throw new Exception("Terlalu banyak pos.");
            for(java.util.Iterator<String> it=map.keys();it.hasNext();){
                String id=it.next();
                if(id.trim().isEmpty())throw new Exception("Kategori kosong.");
                total=Math.addExact(total,amount(map,id));
            }
            if(fund==0||total>fund)throw new Exception("Isi dana dan pastikan semua pos tertutup.");
            cfg.getBoolean("cap");
        }
        Budget(JSONObject cfg,JSONArray ledger,LocalDate now,long available,long trial)throws Exception{
            validate(cfg);
            if(trial<0)throw new IllegalArgumentException();
            int day=cfg.getInt("day");
            if(day==0){
                start=LocalDate.parse(cfg.getString("start"));
                end=LocalDate.parse(cfg.getString("end"));
            } else {
                YearMonth m=YearMonth.from(now);
                if(payday(m,day).isAfter(now))m=m.minusMonths(1);
                start=payday(m,day);end=payday(m.plusMonths(1),day).minusDays(1);
            }
            if(now.isBefore(start)||now.isAfter(end))throw new Exception("Anggaran di luar periode. Atur tanggal baru.");
            days=end.toEpochDay()-now.toEpochDay()+1;
            long pool=cfg.getLong("fund")-cfg.getLong("fixed");
            JSONObject map=cfg.getJSONObject("reserves");
            for(java.util.Iterator<String> it=map.keys();it.hasNext();){
                String k=it.next();long v=map.getLong(k);reserves.put(k,v);pool-=v;
            }
            long used=0;
            // The ledger need not be sorted. Exhaust prior days' reserves first.
            for(int pass=0;pass<2;pass++){
                for(int j=0;j<ledger.length();j++){
                    JSONObject row=ledger.optJSONObject(j);
                    if(row==null||!"expense".equals(row.optString("type")))continue;
                    LocalDate date=LocalDate.parse(row.getString("date"));
                    if(date.isBefore(start)||date.isAfter(now)||date.equals(now)!=(pass==1))continue;
                    long n=row.getLong("amount");
                    if(n<0)throw new Exception("Periksa nilai transaksi.");
                    String k=row.optString("category");
                    Long left=reserves.get(k);
                    if(left!=null){
                        long paid=Math.min(n,left);reserves.put(k,left-paid);n-=paid;
                    }
                    if(pass==0)pool=Math.subtractExact(pool,n);
                    else used=Math.addExact(used,n);
                }
            }
            long protectedCash=0;
            for(Long n:reserves.values())protectedCash+=n;
            held=protectedCash;
            // 'fixed' is money set aside outside spending cash. Available already excludes asset goals.
            long cash=Math.subtractExact(available,held);
            long base=cfg.getBoolean("cap")?Math.min(pool,Math.addExact(cash,used)):pool;
            spent=Math.addExact(used,trial);
            limit=Math.max(0,base)/days;
            remaining=Math.subtractExact(base,spent);
            free=Math.subtractExact(cash,trial);
            todayLeft=limit-spent;
            tomorrow=days<=1?null:Math.max(0,remaining)/(days-1);
        }
    }
}
