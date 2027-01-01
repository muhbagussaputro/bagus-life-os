package id.alexander.lifeos;
import org.json.*;
import java.time.*;
import java.util.Arrays;
public class LogicTest {
    static int count=0;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);System.out.println("PASS "+label);count++;}
    static JSONObject h(String time,String days)throws Exception{return new JSONObject().put("time",time).put("days",days);}
    static JSONObject tx(String type,long amount,String date)throws Exception{return new JSONObject().put("type",type).put("amount",amount).put("date",date);}
    interface Run { void run()throws Exception; }
    static void rejects(Run action,String title)throws Exception{
        try{action.run();throw new AssertionError(title);}catch(Exception expected){check(true,title);}
    }
    public static void main(String[] args)throws Exception{
        {
        LocalDateTime night=LocalDateTime.of(2026,12,31,23,58,39);
        LocalDateTime start=Logic.minute(night).plusMinutes(5);
        check(start.toString().equals("2027-01-01T00:03"),"5 minutes across year boundary");
        check(Logic.nextSleep(night,LocalTime.of(0,3)).equals(start),"custom time tomorrow");
        check(Logic.nextSleep(night,LocalTime.of(23,58)).equals(Logic.minute(night)),"same minute starts now");
        check(Logic.nextSleep(night,LocalTime.of(23,59)).equals(start.minusMinutes(4)),"custom time later today");
        JSONObject db=new JSONObject().put("sleep",new JSONArray());
        Logic.planSleep(db,null,"future",start,"Tidur malam");
        check(db.getJSONArray("sleep").length()==0,"scheduled session excluded from sleep total");
        rejects(()->Logic.planSleep(db,null,"other",start,"Tidur malam"),"no concurrent sessions");
        Logic.planSleep(db,"future","now",night,"Tidur malam");
        rejects(()->Logic.requireSession(db,"future"),"stale session cannot cancel new one");
        JSONObject row=new JSONObject(db.getJSONObject(Logic.SESSION).toString()).put("end","2027-01-01 07:03").put("note","");
        LocalDateTime later=start.plusHours(7);
        rejects(()->Logic.saveSleep(db,row,false,"now",night),"can't wake in future");
        rejects(()->Logic.saveSleep(db,new JSONObject(row.toString()).put("end","2026-12-31 23:58"),false,"now",later),"no zero minute sessions");
        rejects(()->Logic.saveSleep(db,new JSONObject(row.toString()).put("end","2027-01-02 02:00"),false,"now",later.plusDays(2)),"duration over 24 hours");
        check(db.has(Logic.SESSION)&&db.getJSONArray("sleep").length()==0,"bad end preserves active session");
        Logic.saveSleep(db,row,false,"now",later);
        check(!db.has(Logic.SESSION)&&db.getJSONArray("sleep").length()==1,"wake adds one session");
        check(Logic.duration(row.getString("start"),row.getString("end"))==425,"overnight duration from scheduled start");
        rejects(()->Logic.saveSleep(db,row,false,"now",later),"duplicate wake rejected");
        rejects(()->Logic.planSleep(db,null,"a",start,"Tidur siang"),"new start overlaps history");
        Logic.planSleep(db,null,"nap",later,"Tidur siang");
        check(db.getJSONObject(Logic.SESSION).getString("type").equals("Tidur siang"),"adjacent nap permitted");
        rejects(()->Logic.saveSleep(db,new JSONObject(row.toString()).put("end","2027-01-01 07:04"),true,null,later.plusHours(1)),"history edit overlaps nap");
        Logic.saveSleep(db,new JSONObject(row.toString()).put("note","ok"),true,null,later);
        check(db.getJSONArray("sleep").length()==1&&db.has(Logic.SESSION),"edit history keeps active nap");
        }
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
        {
            ZonedDateTime now=ZonedDateTime.of(2026,12,27,10,0,0,0,ZoneId.of("Asia/Jakarta"));
            JSONObject earlier=h("08:00","0000001").put("id","early").put("notify",true);
            JSONObject today=h("10:00","1111111").put("id","now").put("notify",true);
            JSONObject silent=h("06:00","1111111").put("id","silent").put("notify",false);
            JSONObject later=h("10:01","1111111").put("id","later").put("notify",true);
            JSONObject weekday=h("05:00","1111100").put("id","week").put("notify",true);
            JSONArray pending=new JSONArray().put(silent).put(later).put(weekday).put(today).put(earlier);
            java.util.Map<String,Long> paused=new java.util.HashMap<>();
            check(Logic.nextPopup(pending,null,paused,now)==earlier,"one oldest eligible reminder on unlock");
            check(Logic.dueForPopup(today,false,now,0),"exact scheduled minute");
            check(!Logic.dueForPopup(later,false,now,0),"no premature reminders");
            check(!Logic.dueForPopup(weekday,false,now,0),"skip wrong weekday");
            check(!Logic.dueForPopup(silent,false,now,0),"skip disabled notifications");
            check(!Logic.dueForPopup(today,true,now,0),"skip completed routine");
            check(!Logic.dueForPopup(null,false,now,0),"ignore deleted routine");
            check(!Logic.dueForPopup(h("25:00","1111111").put("notify",true).put("id","bad"),false,now,0),"skip malformed time");
            JSONObject done=new JSONObject().put("early",true);
            check(Logic.nextPopup(pending,done,paused,now)==today,"advance after completing previous task");
            long until=Logic.popupPauseUntil(now);
            check(until-now.toInstant().toEpochMilli()==600000,"pause ten minutes");
            paused.put("now",until);
            check(Logic.nextPopup(pending,done,paused,now.plusSeconds(30))==null,"repeated unlock while paused");
            check(Logic.nextPopup(pending,done,paused,now.plusMinutes(1))==later,"different habit still eligible");
            check(Logic.nextPopup(pending,done,paused,now.plusMinutes(10))==today,"paused until boundary");
            check(Logic.popupPauseUntil(now.withHour(23).withMinute(57))==now.plusDays(1).withHour(0).toInstant().toEpochMilli(),"pause clipped at midnight");
            check(Logic.nextPopup(pending,null,paused,now.plusDays(1))==weekday,"Monday activates earlier weekday task");
            check(Logic.nextPopup(pending,new JSONObject().put("week",true),paused,now.plusDays(1))==today,"expired pause has no effect on Monday");
            Logic.CheckIn card=new Logic.CheckIn(100);
            check(card.answer(false,200)==Logic.CheckIn.Result.IGNORE,"cannot complete without asking");
            check(card.finish(350)==Logic.CheckIn.Result.ASK&&card.quick,"immediate tap triggers prompt");
            check(card.finish(450)==Logic.CheckIn.Result.IGNORE,"single confirmation");
            check(card.answer(false,500)==Logic.CheckIn.Result.IGNORE,"ignore accidental double tap");
            check(card.answer(true,900)==Logic.CheckIn.Result.RETURN&&!card.closed&&!card.asking,"yes returns to reminder");
            check(card.finish(10100)==Logic.CheckIn.Result.ASK&&!card.quick,"ask even after ten seconds");
            check(card.answer(false,10600)==Logic.CheckIn.Result.COMPLETE,"no completes after confirmation");
            check(card.answer(false,11200)==Logic.CheckIn.Result.IGNORE,"no repeat completion");
            check(card.pause()==Logic.CheckIn.Result.IGNORE,"cannot snooze after completion");
            Logic.CheckIn another=new Logic.CheckIn(0);
            check(another.pause()==Logic.CheckIn.Result.PAUSE,"snooze closes without a check mark");
            check(another.finish(1000)==Logic.CheckIn.Result.IGNORE,"no completion after snooze");
        }
        {
            LocalDate jan=LocalDate.of(2027,1,1);
            JSONObject cfg=new JSONObject().put("fund",2000000).put("fixed",0).put("day",0).put("cap",false)
                .put("start","2027-01-01").put("end","2027-01-29").put("reserves",new JSONObject());
            JSONArray rowsBudget=new JSONArray().put(tx("expense",100000,jan.toString()));
            Logic.Budget budgetResult=new Logic.Budget(cfg,rowsBudget,jan,0,0);
            check(budgetResult.limit==68965&&budgetResult.todayLeft==-31035&&budgetResult.remaining==1900000&&budgetResult.tomorrow==67857,"daily budget overspend");
            rowsBudget.put(tx("transfer",300000,jan.toString())).put(tx("income",100000,jan.toString())).put(tx("asset_buy",500000,jan.toString()));
            check(new Logic.Budget(cfg,rowsBudget,jan,0,0).spent==100000,"non consumption excluded");
            rowsBudget.put(tx("expense",50000,"2027-01-02"));
            budgetResult=new Logic.Budget(cfg,rowsBudget,jan.plusDays(1),0,0);
            check(budgetResult.todayLeft==17857&&budgetResult.tomorrow==68518,"next day");
            rowsBudget.getJSONObject(0).put("amount",60000);
            check(new Logic.Budget(cfg,rowsBudget,jan,0,0).tomorrow==69285,"edit reflected");
            check(new Logic.Budget(cfg,rowsBudget,jan,0,40000).tomorrow==67857&&rowsBudget.length()==5,"preview without save");
            check(new Logic.Budget(cfg,rowsBudget,jan.plusDays(28),0,0).tomorrow==null,"last day");
            rejects(()->new Logic.Budget(cfg,rowsBudget,jan.plusDays(29),0,0),"expired period");
            cfg.put("cap",true);
            check(new Logic.Budget(cfg,rowsBudget,jan,230000,0).limit==10000,"cash cap");
            cfg.put("cap",false).put("day",31);
            budgetResult=new Logic.Budget(cfg,new JSONArray(),LocalDate.of(2027,2,28),0,0);
            check(budgetResult.days==31&&budgetResult.end.toString().equals("2027-03-30"),"short month restores payday");
            check(new Logic.Budget(cfg,new JSONArray(),LocalDate.of(2028,2,29),0,0).days==31,"leap payday");
            cfg.put("day",0).getJSONObject("reserves").put("Kos",800000).put("Laundry",120000);
            JSONArray bills=new JSONArray().put(tx("expense",800000,jan.toString()).put("category","Kos"));
            budgetResult=new Logic.Budget(cfg,bills,jan,0,0);
            check(budgetResult.limit==37241&&budgetResult.held==120000&&budgetResult.spent==0,"protected payment");
            bills.put(tx("expense",35000,"2027-01-02").put("category","Laundry"));
            bills.put(tx("expense",110000,"2027-01-01").put("category","Laundry"));
            budgetResult=new Logic.Budget(cfg,bills,jan.plusDays(1),0,0);
            check(budgetResult.spent==25000&&budgetResult.held==0,"unsorted bills overflow");
            check(new Logic.Budget(cfg,bills,jan,0,1200000).remaining==-120000,"negative remaining");
            cfg.put("fixed",2000000);
            rejects(()->Logic.Budget.validate(cfg),"reserve overflow rejected");
            java.math.BigDecimal cost=new java.math.BigDecimal("1000000000");
            check(AssetLogic.changePercent(new java.math.BigDecimal("850000000"),cost).equals("-15%"),"portfolio loss");
            check(AssetLogic.changePercent(new java.math.BigDecimal("1123450000"),cost).equals("12,35%"),"portfolio gain");
            check(AssetLogic.changePercent(cost,java.math.BigDecimal.ZERO).isEmpty(),"no invalid percentage");
        }
        System.out.println("TOTAL "+count+" passed");
    }
}
