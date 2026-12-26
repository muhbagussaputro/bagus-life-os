package id.alexander.lifeos;
import org.json.*;
import java.time.*;
import java.util.Arrays;
public class LogicTest {
    static int count=0;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);System.out.println("PASS "+label);count++;}
    static JSONObject h(String time,String days)throws Exception{return new JSONObject().put("time",time).put("days",days);}
    static JSONObject tx(String type,long amount,String date)throws Exception{return new JSONObject().put("type",type).put("amount",amount).put("date",date);}
    public static void main(String[] args)throws Exception{
        JSONArray txs=new JSONArray().put(tx("income",500000,"2027-01-01")).put(tx("expense",125000,"2027-01-01")).put(tx("save",200000,"2027-01-01")).put(tx("withdraw",50000,"2027-01-02"));
        check(Arrays.equals(Logic.totals(1000000,txs,"2027-01-01"),new long[]{1225000,150000,500000,125000}),"ledger + fund transfer + daily totals");
        check(Arrays.equals(Logic.totals(1000000,txs,"2027-01-02"),new long[]{1225000,150000,0,0}),"transfers excluded from cashflow");
        check(Arrays.equals(Logic.totals(0,new JSONArray(),"2027-01-01"),new long[]{0,0,0,0}),"empty ledger");
        check(Logic.duration("2026-12-26 23:30","2026-12-27 07:00")==450,"overnight sleep");
        check(Logic.duration("2026-12-26 15:00","2026-12-26 18:00")==180,"afternoon nap");
        ZoneId z=ZoneId.of("Asia/Jakarta");ZonedDateTime monday=ZonedDateTime.of(LocalDate.of(2027,1,4),LocalTime.of(6,0),z);
        check(Logic.nextAlarm(h("07:00","1111111"),monday).equals(monday.plusHours(1)),"same-day reminder");
        check(Logic.nextAlarm(h("05:00","1111100"),monday).equals(monday.plusDays(1).minusHours(1)),"next-day reminder");
        ZonedDateTime friday=monday.plusDays(4).plusHours(4);
        check(Logic.nextAlarm(h("07:00","1111100"),friday).equals(monday.plusWeeks(1).plusHours(1)),"skip weekend");
        check(Logic.nextAlarm(h("05:00","0000000"),monday)==null,"no active days");
        check(Logic.active(h("10:00","0000001"),LocalDate.of(2027,1,10)),"weekly Sunday task");
        check(Logic.money(1234567).equals("Rp1.234.567"),"Indonesian money notation");
        JSONObject a=h("10:00","1111111").put("id","a").put("notify",true);
        JSONObject b=h("08:00","1111100").put("id","b").put("notify",false);
        JSONArray tasks=new JSONArray().put(a).put(b);
        LocalDate day=monday.toLocalDate();
        check(Logic.firstPending(tasks,null,day)==b,"focus sorted by time including silent habits");
        check(Logic.firstPending(tasks,new JSONObject().put("b",true),day)==a,"skip checked");
        check(Logic.firstPending(tasks,new JSONObject().put("b",true).put("a",true),day)==null,"all done");
        check(Logic.firstPending(tasks,null,day.plusDays(6))==a,"weekend");
        check(Logic.firstPending(new JSONArray(),null,day)==null,"empty focus");
        check(Logic.validReminder(a,day.toString(),day,false),"allow action");
        check(!Logic.validReminder(a,day.toString(),day,true),"ignore repeated completion");
        check(!Logic.validReminder(null,day.toString(),day,false),"deleted habit");
        check(!Logic.validReminder(b,day.toString(),day,false),"muted habit");
        check(!Logic.validReminder(a,day.toString(),day.plusDays(1),false),"expired action");
        check(!Logic.validReminder(b.put("notify",true),day.plusDays(6).toString(),day.plusDays(6),false),"inactive day");
        check(Logic.snoozeUntil(monday).equals(monday.plusMinutes(10)),"ten minute snooze");
        check(Logic.snoozeUntil(monday.withHour(23).withMinute(49)).toLocalTime().equals(LocalTime.of(23,59)),"late snooze");
        check(Logic.snoozeUntil(monday.withHour(23).withMinute(50))==null,"no rollover");
        System.out.println("TOTAL "+count+" passed");
    }
}
