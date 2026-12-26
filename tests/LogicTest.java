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
        System.out.println("TOTAL "+count+" passed");
    }
}
