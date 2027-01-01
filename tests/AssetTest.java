package id.alexander.lifeos;
import org.json.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import id.alexander.lifeos.AssetLogic.*;

/** Synthetic numbers only. */
public class AssetTest {
    static int count=0;
    static void ok(boolean v,String title){if(!v)throw new AssertionError(title);System.out.println("PASS "+title);count++;}
    interface Run{void run()throws Exception;}
    static String rejects(Run f,String title){
        try{f.run();}catch(Exception good){ok(true,title);return String.valueOf(good.getMessage());}
        throw new AssertionError("Accepted: "+title);
    }
    static void needs(Run f,String title){try{f.run();}catch(NeedRelease good){ok(true,title);return;}catch(Exception e){throw new AssertionError(title+": "+e);}throw new AssertionError("Accepted: "+title);}
    static BigDecimal n(String s){return new BigDecimal(s);}
    static boolean same(BigDecimal a,String b){return a.compareTo(n(b))==0;}
    static final Instant NOW=Instant.parse("2026-12-30T05:00:00Z");
    static final LocalDate TODAY=LocalDate.parse("2026-12-30");
    static int seq=0;
    static JSONObject ledger(long cash)throws Exception{
        return BackupTest.ledger().put("opening",cash).put("walletOpening",new JSONObject().put("Cash",cash)).put("transactions",new JSONArray());
    }
    static JSONObject row(String kind,String inst,String loc,String qty,long gross,long fee,String day)throws Exception{
        Instant at=day.equals("2026-12-30")?NOW:LocalDate.parse(day).atTime(12,0).atZone(AssetLogic.WIB).toInstant();
        return new JSONObject().put("id","a"+(++seq)).put("kind",kind).put("inst",inst).put("loc",loc).put("qty",qty).put("gross",gross).put("fee",fee)
            .put("day",day).put("at",at.toString()).put("note","").put("account",kind.equals("open")?"":"Cash");
    }
    static JSONObject rec(JSONObject d,JSONObject r)throws Exception{return AssetLogic.record(d,r,false,new Options(),NOW);}
    static JSONObject price(JSONObject p,String inst,String v,String day)throws Exception{return PriceLogic.manual(p,inst,n(v),"Harga manual",LocalDate.parse(day),NOW);}
    static long wallet(JSONObject d,String a){return FinanceLogic.wallets(d).get(a);}
    static Pos pos(JSONObject d,String k){return AssetLogic.book(d).get(k);}
    static Plan plan(JSONObject d,JSONObject p)throws Exception{JSONObject g=AssetLogic.goal(d,"wedding");return AssetLogic.plan(d,p,g,LocalDate.parse(g.getString("date")),TODAY);}

    public static void main(String[] x)throws Exception{
        quantities();acceptance();partialSale();cashLink();edges();reservations();goals();history();backup();proof();
        System.out.println("TOTAL "+count+" passed");
    }
    static void quantities()throws Exception{
        ok(same(AssetLogic.quantity("0,00000001",8),"0.00000001"),"eight BTC decimals");
        ok(same(AssetLogic.quantity("0.001",8),"0.001"),"dot after zero is a decimal mark");
        ok(same(AssetLogic.quantity("1.250,5",4),"1250.5")&&same(AssetLogic.quantity("1,250.5",4),"1250.5"),"both separators");
        ok(same(AssetLogic.quantity("1.250.000",0),"1250000"),"grouped thousands");
        ok(rejects(()->AssetLogic.quantity("1.250",4),"ambiguous 1.250 is asked").contains("1,250"),"both readings are shown");
        for(String bad:new String[]{"","0","-1","1,2,3","abc","0,123456789","1.25.0"})rejects(()->AssetLogic.quantity(bad,8),"reject quantity "+bad);
        rejects(()->AssetLogic.quantity("1,5",0),"whole shares only");
        ok(AssetLogic.units(n("1234567.1250")).equals("1.234.567,125")&&AssetLogic.units(n("0.00000001")).equals("0,00000001"),"Indonesian unit format");
        ok(AssetLogic.money(n("1000.5")).equals("Rp1.001")&&AssetLogic.money(n("-1000.4")).equals("−Rp1.000"),"rounding only for display");
    }
    // The Rp8 million screen in the specification.
    static JSONObject demo()throws Exception{
        JSONObject d=ledger(4000000).put("weddingTarget",12000000).put("weddingDate","2027-11-30");
        d=rec(d,row("open","btc","indodax","0.001",0,0,"2026-12-01").put("cost",1400000));
        d=rec(d,row("open","gold","home","1.25",0,0,"2026-12-01"));
        d=AssetLogic.setBasis(AssetLogic.setBasis(d,"btc|indodax","manual"),"gold|home","manual");
        d=AssetLogic.reserve(d,"r1","wedding",AssetLogic.cash("Cash"),n("3000000"),NOW);
        return AssetLogic.reserve(d,"r2","wedding","unit|gold|home",n("1.25"),NOW);
    }
    static JSONObject demoPrices()throws Exception{return price(price(new JSONObject(),"btc","1500000000","2026-12-30"),"gold","2000000","2026-12-30");}
    static void acceptance()throws Exception{
        JSONObject d=demo(),p=demoPrices();Summary s=AssetLogic.summary(d,p);
        ok(same(s.total(),"8000000")&&s.unpriced==0&&s.label().equals("Total aset tercatat"),"total Rp8.000.000");
        ok(s.free==1000000&&s.reservedCash==3000000&&s.cash==4000000,"free Rp1.000.000, reserved Rp3.000.000");
        ok(same(s.values.get("btc|indodax"),"1500000")&&same(s.values.get("gold|home"),"2500000"),"BTC and gold values");
        Plan g=plan(d,p);
        ok(AssetLogic.percent(BigDecimal.valueOf(g.cash),g.target).equals("25%"),"25% in cash");
        ok(AssetLogic.percent(g.withUnits(),g.target).equals("45,8%"),"45,8% with reserved gold");
        ok(g.shortCash()==9000000&&g.shortAll()==6500000,"short Rp9.000.000 or Rp6.500.000");
        g.left=12;ok(g.each(g.shortCash())==750000&&g.each(g.shortAll())==541667,"Rp750.000 or Rp541.667 per deposit");
        ok(wallet(d,"Cash")==4000000&&d.getJSONArray("transactions").length()==0,"reserving writes no spending");
        // Gold −10% changes the goal by Rp250.000. BTC is not reserved, so it only changes the total.
        JSONObject low=price(p,"gold","1800000","2026-12-30");
        ok(same(plan(d,p).withUnits().subtract(plan(d,low).withUnits()),"250000"),"gold drop reaches the goal");
        low=price(p,"btc","1350000000","2026-12-30");
        ok(plan(d,low).withUnits().compareTo(plan(d,p).withUnits())==0&&same(AssetLogic.summary(d,low).total(),"7850000"),"BTC drop does not");
        s=AssetLogic.summary(d,price(new JSONObject(),"btc","1500000000","2026-12-30"));
        ok(s.unpriced==1&&s.label().equals("Subtotal · 1 aset belum dinilai")&&!s.values.containsKey("gold|home"),"unpriced is not zero");
        ok(plan(d,new JSONObject()).unpriced==1,"goal reports unpriced units");
    }
    static void partialSale()throws Exception{
        JSONObject d=ledger(2000000);
        d=rec(d,row("buy","btc","indodax","0.001",1000000,10000,"2026-12-10"));
        ok(wallet(d,"Cash")==990000,"purchase and fee leave the wallet once");
        d=rec(d,row("sell","btc","indodax","0.0004",480000,4000,"2026-12-20"));
        Pos p=pos(d,"btc|indodax");
        ok(wallet(d,"Cash")==990000+476000,"net proceeds Rp476.000");
        ok(same(p.realized,"72000")&&p.realizedKnown,"realized Rp72.000");
        ok(same(p.qty,"0.0006")&&same(p.cost,"606000"),"0,0006 BTC left with cost Rp606.000");
        BigDecimal value=p.qty.multiply(n("1200000000")),open=value.subtract(p.cost);
        ok(same(value,"720000")&&same(open,"114000"),"value Rp720.000, unrealized Rp114.000");
        ok(same(p.realized.add(open),"186000")&&same(n("476000").add(value).subtract(n("1010000")),"186000"),"total difference Rp186.000");
        long[] t=Logic.totals(d.getLong("opening"),d.getJSONArray("transactions"),"2026-12-10");
        ok(t[0]==1466000&&t[2]==0&&t[3]==0,"a purchase is not spending");
        Growth.Stats s=new Growth.Stats(d,TODAY,365);ok(s.income==0&&s.spent==0,"reports ignore asset rows");
        d=rec(d,row("sell","btc","indodax","0.0006",720000,0,"2026-12-30"));p=pos(d,"btc|indodax");
        ok(p.qty.signum()==0&&p.cost.signum()==0&&same(p.realized,"186000"),"selling the rest leaves no residue");
        JSONObject third=ledger(1000000);
        third=rec(third,row("buy","gold","home","3",100000,0,"2026-12-01"));
        for(int i=0;i<3;i++)third=rec(third,row("sell","gold","home","1",40000,0,"2026-12-0"+(2+i)));
        p=pos(third,"gold|home");ok(p.cost.signum()==0&&p.realized.setScale(0,java.math.RoundingMode.HALF_UP).longValue()==20000,"repeating decimals still close");
    }
    static JSONObject expense(String id,long amount,String day)throws Exception{
        return FinanceLogic.json("id",id,"type","expense","amount",amount,"date",day,"note","Transfer terdeteksi","category","Umum","account","Cash","channel","Notifikasi","originId","draft-"+id,"parser",2);
    }
    static void cashLink()throws Exception{
        JSONObject d=ledger(1000000);d.getJSONArray("transactions").put(expense("bank",302000,"2026-12-29"));
        ok(wallet(d,"Cash")==698000,"bank notice already reduced cash");
        JSONObject buy=row("buy","btc","indodax","0.0003",300000,2000,"2026-12-30");
        ok(AssetLogic.matches(d,"Cash",302000,"2026-12-30").size()==1,"offer the matching payment");
        ok(AssetLogic.matches(d,"Cash",300000,"2026-12-30").isEmpty()&&AssetLogic.matches(d,"DANA",302000,"2026-12-30").isEmpty()&&AssetLogic.matches(d,"Cash",302000,"2026-12-25").isEmpty(),"amount, wallet and time must match");
        Options o=new Options();o.link="bank";JSONObject linked=AssetLogic.record(d,buy,false,o,NOW);
        ok(wallet(linked,"Cash")==698000&&linked.getJSONArray("transactions").length()==1,"linking does not charge twice");
        ok(same(pos(linked,"btc|indodax").cost,"302000"),"cost includes the fee");
        ok(AssetLogic.matches(linked,"Cash",302000,"2026-12-30").isEmpty(),"one payment settles one purchase");
        rejects(()->AssetLogic.record(linked,row("buy","btc","indodax","0.0003",300000,2000,"2026-12-30"),false,o,NOW),"reusing a linked payment");
        ok(AssetLogic.record(linked,buy,false,o,NOW)==linked,"double tap returns the same data");
        JSONObject two=rec(linked,row("buy","btc","indodax","0.0003",300000,2000,"2026-12-30"));
        ok(wallet(two,"Cash")==396000&&same(pos(two,"btc|indodax").qty,"0.0006"),"two equal purchases are both kept");
        rejects(()->AssetLogic.record(linked,new JSONObject(buy.toString()).put("gross",310000),true,new Options(),NOW),"linked amount cannot drift");
        JSONObject back=AssetLogic.cancel(linked,buy.getString("id"),new Options(),NOW);
        JSONObject bank=back.getJSONArray("transactions").getJSONObject(0);
        ok(bank.getString("type").equals("expense")&&bank.getString("category").equals("Umum")&&!bank.has("asset")&&wallet(back,"Cash")==698000,"cancelling gives the bank row back");
        ok(!AssetLogic.book(back).containsKey("btc|indodax")&&AssetLogic.root(back).getJSONArray("tx").getJSONObject(0).getBoolean("void"),"cancelled purchase stays in the audit trail");
        Options draft=new Options();draft.draft="d77";JSONObject viaDraft=AssetLogic.record(ledger(1000000),row("buy","btc","indodax","0.0003",300000,2000,"2026-12-30"),false,draft,NOW);
        ok(viaDraft.getJSONArray("transactions").getJSONObject(0).getString("originId").equals("d77")&&wallet(viaDraft,"Cash")==698000,"pending notice is settled once");
        // A notice that arrives after the purchase was typed in is flagged as a possible duplicate.
        JSONObject late=FinanceLogic.json("type","expense","amount",302000,"date","2026-12-30");
        ok(FinanceLogic.possibleDuplicate(viaDraft.getJSONArray("transactions"),late)&&FinanceLogic.possibleDuplicate(viaDraft.getJSONArray("transactions"),FinanceLogic.json("type","transfer","amount",302000,"date","2026-12-30")),"late notice needs confirmation");
        ok(!FinanceLogic.possibleDuplicate(viaDraft.getJSONArray("transactions"),FinanceLogic.json("type","income","amount",302000,"date","2026-12-30")),"incoming money is a different flow");
        JSONObject top=ledger(1000000);top.getJSONArray("transactions").put(FinanceLogic.json("id","t","type","transfer","amount",302000,"date","2026-12-30","note","","category","Umum","account","Cash","dest","DANA"));
        ok(AssetLogic.matches(top,"Cash",302000,"2026-12-30").isEmpty()&&AssetLogic.book(top).isEmpty(),"an exchange top up is not a purchase");
    }
    static void edges()throws Exception{
        JSONObject base=ledger(1000000);
        rejects(()->rec(base,row("buy","btc","indodax","0.01",2000000,0,"2026-12-30")),"not enough cash");
        rejects(()->rec(base,row("sell","btc","indodax","0.01",100000,0,"2026-12-30")),"nothing to sell");
        rejects(()->rec(base,row("buy","btc","indodax","0.001",100000,0,"2026-12-31")),"future date");
        rejects(()->rec(base,row("buy","btc","indodax","0.123456789",100000,0,"2026-12-30")),"ninth decimal");
        rejects(()->rec(base,row("buy","gold","home","1",100000,0,"2026-12-30").put("account",FinanceLogic.UNKNOWN)),"wallet required");
        rejects(()->rec(base,row("buy","nope","home","1",100000,0,"2026-12-30")),"unknown asset");
        JSONObject d=rec(base,row("open","btc","indodax","0.002",0,0,"2026-12-01"));
        ok(wallet(d,"Cash")==1000000&&d.getJSONArray("transactions").length()==0&&!pos(d,"btc|indodax").known,"opening without cost stays unknown");
        final JSONObject open=d;
        rejects(()->rec(open,row("sell","btc","indodax","0.0021",100000,0,"2026-12-30")),"oversell");
        rejects(()->rec(open,row("sell","btc","indodax","0.001",100000,0,"2026-11-30")),"sale before the units existed");
        d=rec(d,row("sell","btc","indodax","0.001",900000,0,"2026-12-30"));
        ok(!pos(d,"btc|indodax").realizedKnown,"profit without cost is marked incomplete");
        d=rec(d,row("sell","btc","indodax","0.001",900000,0,"2026-12-30"));
        d=rec(d,row("buy","btc","indodax","0.001",900000,0,"2026-12-30"));
        ok(pos(d,"btc|indodax").known&&same(pos(d,"btc|indodax").cost,"900000"),"a fresh position has a known cost again");
        rejects(()->rec(base,row("sell","gold","home","1",1000,1000,"2026-12-30")),"nothing received");
        // Move: cost follows, the fee is charged once, lost units are visible.
        JSONObject m=rec(base,row("buy","btc","indodax","0.002",500000,0,"2026-12-10"));
        m=rec(m,row("move","btc","indodax","0.001",0,5000,"2026-12-11").put("toLoc","wallet").put("recv","0.00099"));
        ok(same(pos(m,"btc|indodax").cost,"250000")&&same(pos(m,"btc|wallet").cost,"250000")&&same(pos(m,"btc|wallet").qty,"0.00099"),"move keeps the cost");
        ok(wallet(m,"Cash")==495000&&m.getJSONArray("transactions").getJSONObject(1).getString("type").equals(AssetLogic.FEE),"move fee once");
        final JSONObject moved=m;
        rejects(()->rec(moved,row("move","btc","indodax","0.001",0,0,"2026-12-12").put("toLoc","indodax").put("recv","0.001")),"same storage");
        rejects(()->rec(moved,row("move","btc","indodax","0.001",0,0,"2026-12-12").put("toLoc","wallet").put("recv","0.0011")),"receiving more than sent");
        String first=AssetLogic.root(m).getJSONArray("tx").getJSONObject(0).getString("id");
        rejects(()->AssetLogic.cancel(moved,first,new Options(),NOW),"cannot cancel units that were moved");
        // Editing history recalculates everything after it.
        JSONObject e=rec(base,row("buy","gold","home","2",400000,0,"2026-12-01"));e=rec(e,row("sell","gold","home","1",300000,0,"2026-12-05"));
        JSONObject r=new JSONObject(AssetLogic.root(e).getJSONArray("tx").getJSONObject(0).toString()).put("gross",500000);
        JSONObject fixed=AssetLogic.record(e,r,true,new Options(),NOW);
        ok(same(pos(e,"gold|home").realized,"100000")&&same(pos(fixed,"gold|home").realized,"50000")&&wallet(fixed,"Cash")==800000,"editing an old purchase recalculates");
        ok(fixed.getJSONArray("transactions").length()==2,"editing keeps one wallet row");
        final JSONObject ee=e;rejects(()->AssetLogic.record(ee,new JSONObject(r.toString()).put("qty","0.5"),true,new Options(),NOW),"edit cannot oversell later rows");
        JSONObject gone=AssetLogic.cancel(e,AssetLogic.root(e).getJSONArray("tx").getJSONObject(1).getString("id"),new Options(),NOW);
        ok(wallet(gone,"Cash")==600000&&same(pos(gone,"gold|home").qty,"2"),"cancelling a sale restores units and cash");
        ok(base.getJSONArray("transactions").length()==0&&!base.has("assets"),"operations never edit their input");
        JSONObject c=AssetLogic.addInst(base,AssetLogic.newId("inst"),"Saham Contoh","stock","lembar",0);
        Inst stock=AssetLogic.insts(c).get(2);
        c=rec(c,row("buy",stock.id,"provider","100",250000,0,"2026-12-30"));
        ok(same(pos(c,stock.id+"|provider").qty,"100")&&AssetLogic.basis(c,stock.id+"|provider").equals("manual"),"custom instrument uses manual prices");
        final JSONObject cc=c;rejects(()->AssetLogic.addInst(cc,AssetLogic.newId("inst"),"saham contoh","stock","lembar",0),"duplicate asset name");
        c=AssetLogic.addLoc(c,AssetLogic.newId("loc"),"Brankas kantor");ok(AssetLogic.locs(c).size()==5,"custom storage");
    }
    static void reservations()throws Exception{
        JSONObject d=demo();
        rejects(()->AssetLogic.reserve(d,"r9","wedding","kas|Cash",n("1000001"),NOW),"reserve more than free cash");
        rejects(()->AssetLogic.reserve(d,"r9","wedding","unit|gold|home",n("0.01"),NOW),"same unit reserved twice");
        rejects(()->AssetLogic.reserve(d,"r9","wedding","kas|Cash",n("-3000001"),NOW),"release more than reserved");
        ok(AssetLogic.reserve(d,"r1","wedding","kas|Cash",n("3000000"),NOW)==d,"repeated tap reserves once");
        JSONObject fund=AssetLogic.saveGoal(d,new JSONObject().put("id",AssetLogic.newId("goal")).put("name","Dana darurat").put("target",5000000).put("date","2027-06-30").put("every","month").put("day",5));
        String id=AssetLogic.goals(fund).get(1).getString("id");
        JSONObject moved=AssetLogic.reallocate(fund,"m1","wedding",id,"kas|Cash",n("500000"),NOW);
        ok(AssetLogic.summary(moved,demoPrices()).free==1000000&&same(AssetLogic.reserved(moved,id).get("kas|Cash"),"500000")&&same(AssetLogic.reserved(moved,"wedding").get("kas|Cash"),"2500000"),"moving between goals keeps the total");
        rejects(()->AssetLogic.reallocate(fund,"m2","wedding",id,"kas|Cash",n("3000001"),NOW),"move more than reserved");
        rejects(()->AssetLogic.saveGoal(moved,AssetLogic.goal(moved,id).put("closed",true)),"close a goal that still holds money");
        // Selling reserved units needs consent; the purpose can follow the money.
        JSONObject sale=row("sell","gold","home","0.5",1000000,0,"2026-12-30");
        needs(()->rec(d,sale),"selling reserved gold asks first");
        Options o=new Options();o.release=true;
        JSONObject sold=AssetLogic.record(d,sale,false,o,NOW);
        ok(same(AssetLogic.reserved(sold,"wedding").get("unit|gold|home"),"0.75")&&same(AssetLogic.reserved(sold,"wedding").get("kas|Cash"),"3000000"),"release only what was sold");
        o.keep=true;JSONObject kept=AssetLogic.record(d,sale,false,o,NOW);
        ok(same(AssetLogic.reserved(kept,"wedding").get("kas|Cash"),"4000000")&&AssetLogic.summary(kept,demoPrices()).free==1000000,"proceeds stay reserved for the goal");
        JSONObject buy=row("buy","gold","home","1",2000000,0,"2026-12-30");
        needs(()->rec(d,buy),"spending reserved cash asks first");
        JSONObject bought=AssetLogic.record(d,buy,false,o,NOW);
        ok(same(AssetLogic.reserved(bought,"wedding").get("kas|Cash"),"2000000")&&same(AssetLogic.reserved(bought,"wedding").get("unit|gold|home"),"1.75"),"half came from the reserve, half the gold is reserved");
        needs(()->AssetLogic.cancel(d,AssetLogic.root(d).getJSONArray("tx").getJSONObject(1).getString("id"),new Options(),NOW),"cancelling reserved units asks first");
        JSONObject travel=AssetLogic.record(d,row("move","gold","home","1.25",0,0,"2026-12-30").put("toLoc","provider").put("recv","1.25").put("account",""),false,new Options(),NOW);
        ok(same(AssetLogic.reserved(travel,"wedding").get("unit|gold|provider"),"1.25")&&!AssetLogic.reserved(travel,"wedding").containsKey("unit|gold|home"),"reservation follows the units");
        // Ordinary spending may exceed the reserve; the shortage is shown and nothing else pays for it.
        JSONObject spent=AssetLogic.copy(d);spent.getJSONArray("transactions").put(expense("big",1500000,"2026-12-30"));
        ok(same(AssetLogic.shortages(spent).get("kas|Cash"),"500000")&&AssetLogic.summary(spent,demoPrices()).free==-500000,"deficit is visible");
        ok(same(AssetLogic.reserved(spent,"wedding").get("unit|gold|home"),"1.25"),"other assets do not cover it silently");
        ok(AssetLogic.summary(AssetLogic.setBlocked(d,250000),demoPrices()).free==750000,"blocked bills lower free money");
    }
    static void goals()throws Exception{
        LocalDate t=TODAY;
        ok(AssetLogic.schedule("month",1,t,LocalDate.parse("2027-11-30"),false)==12&&AssetLogic.schedule("month",1,t,LocalDate.parse("2027-11-30"),true)==11,"this month counts until it is paid");
        ok(AssetLogic.schedule("month",25,t,LocalDate.parse("2027-11-20"),true)==10,"last date after the deadline is skipped");
        ok(AssetLogic.schedule("month",31,LocalDate.parse("2027-01-31"),LocalDate.parse("2027-02-28"),true)==1,"day 31 in February");
        ok(AssetLogic.schedule("week",1,t,LocalDate.parse("2027-01-11"),false)==3,"weekly schedule");
        JSONObject d=ledger(5000000).put("weddingTarget",10000000).put("weddingDate","2027-12-31");
        JSONObject g=AssetLogic.goal(d,"wedding");
        Plan a=AssetLogic.plan(d,new JSONObject(),g,LocalDate.parse("2027-12-31"),t),b=AssetLogic.plan(d,new JSONObject(),g,LocalDate.parse("2028-12-31"),t);
        ok(a.left==13&&b.left==25&&a.each(a.shortCash())==769231&&b.each(b.shortCash())==400000,"compare 2027 and 2028");
        Plan late=AssetLogic.plan(d,new JSONObject(),g,LocalDate.parse("2026-12-29"),t);
        ok(late.overdue&&late.left==0&&late.each(late.shortCash())==0&&late.shortCash()==10000000,"past deadline never divides by zero");
        d.getJSONArray("transactions").put(FinanceLogic.json("id","s1","type","save","amount",1000000,"date","2026-12-05","note","","category","Tabungan","account","Cash"));
        a=AssetLogic.plan(d,new JSONObject(),g,LocalDate.parse("2027-12-31"),t);
        ok(a.cash==1000000&&a.deposited&&a.left==12,"existing wedding fund counts as this month's deposit");
        Summary s=AssetLogic.summary(d,new JSONObject());ok(s.cash==5000000&&s.free==4000000&&s.reservedCash==1000000,"existing fund is reserved once");
        JSONObject r=AssetLogic.reserve(d,"q","wedding","kas|Cash",n("500000"),NOW);
        ok(AssetLogic.plan(r,new JSONObject(),g,LocalDate.parse("2027-12-31"),t).cash==1500000&&AssetLogic.summary(r,new JSONObject()).free==3500000,"old fund and new reserve add up");
        JSONObject done=AssetLogic.saveGoal(d,AssetLogic.goal(d,"wedding").put("target",500000));
        ok(done.getLong("weddingTarget")==500000&&AssetLogic.plan(done,new JSONObject(),AssetLogic.goal(done,"wedding"),t,t).shortCash()==0,"reached goal needs nothing; old target field agrees");
        rejects(()->AssetLogic.saveGoal(d,AssetLogic.goal(d,"wedding").put("day",32)),"invalid deposit day");
    }
    static void history()throws Exception{
        JSONObject d=ledger(2000000);d=rec(d,row("buy","gold","home","1",300000,0,"2026-12-10"));
        d=AssetLogic.setBasis(d,"gold|home","manual");
        JSONObject p=price(price(new JSONObject(),"gold","310000","2026-12-12"),"gold","330000","2026-12-15");
        List<Point> h=AssetLogic.history(d,p,"gold|home",null,LocalDate.parse("2026-12-16"));
        ok(h.size()==5&&h.get(0).day.equals("2026-12-12")&&!h.get(0).estimated&&h.get(1).estimated&&h.get(4).temporary,"no zero before the first price; copied days are marked");
        d=rec(d,row("buy","gold","home","1",300000,0,"2026-12-16"));p=price(p,"gold","325000","2026-12-16");
        Result r=AssetLogic.result(d,p,LocalDate.parse("2026-12-12"),LocalDate.parse("2026-12-16"));
        ok(same(r.change,"340000")&&same(r.deposits,"300000")&&same(r.gain,"40000"),"deposits and price movement are separate");
        ok(AssetLogic.result(d,p,LocalDate.parse("2026-12-11"),LocalDate.parse("2026-12-16"))==null,"incomplete start hides the result");
        JSONObject o=rec(d,row("open","gold","home","1",0,0,"2026-12-14"));
        ok(AssetLogic.result(o,p,LocalDate.parse("2026-12-12"),LocalDate.parse("2026-12-16"))==null,"an opening balance is not profit");
        JSONObject fee=rec(d,row("sell","gold","home","1",325000,5000,"2026-12-16"));
        r=AssetLogic.result(fee,p,LocalDate.parse("2026-12-12"),LocalDate.parse("2026-12-16"));
        ok(same(r.gain,"35000")&&same(r.fees,"5000"),"result is after fees");
        Result internal=AssetLogic.result(rec(d,row("move","gold","home","1",0,0,"2026-12-16").put("toLoc","provider").put("recv","1").put("account","")),price(p,"gold","325000","2026-12-16"),LocalDate.parse("2026-12-12"),LocalDate.parse("2026-12-15"));
        ok(internal!=null&&internal.deposits.signum()==0,"internal move is not a deposit");
        Result all=AssetLogic.recent(d,p,LocalDate.parse("2026-12-16"),30);ok(all.start.equals("2026-11-16")&&same(all.gain,"50000"),"complete period from an empty start");
        // The specification sentence: up Rp350.000 = Rp300.000 deposits + Rp50.000 result after fees.
        JSONObject f=price(p,"gold","350000","2026-12-16");d=ledger(2000000);d=AssetLogic.setBasis(rec(d,row("buy","gold","home","1",300000,0,"2026-12-16")),"gold|home","manual");
        r=AssetLogic.recent(d,f,LocalDate.parse("2026-12-16"),7);ok(same(r.change,"350000")&&same(r.deposits,"300000")&&same(r.gain,"50000"),"Rp350.000 = Rp300.000 + Rp50.000");
    }
    static void backup()throws Exception{
        JSONObject plain=BackupTest.ledger();JSONObject old=new JSONObject(BackupLogic.archive(plain,BackupTest.finance()).toString());
        ok(old.getInt("version")==2&&!old.has("prices"),"without assets the file stays readable by 1.8");
        BackupLogic.Data v2=BackupLogic.parse(old);
        ok(FinanceLogic.wallets(v2.ledger).equals(FinanceLogic.wallets(plain))&&v2.ledger.getJSONArray("transactions").length()==1&&!v2.ledger.has("assets"),"old backup restores the same balances and rows");
        ok(v2.summary().contains("diganti menjadi kosong"),"preview says asset data is replaced");
        JSONObject d=demo(),p=demoPrices();Map<String,Long> before=FinanceLogic.wallets(d);
        d=rec(d,row("buy","btc","indodax","0.0001",100000,1000,"2026-12-30"));
        PriceLogic.store(p,"btc",new PriceLogic.Obs(n("897000000"),NOW),NOW);FinanceLogic.put(p,"status",new JSONObject().put("btc",new JSONObject().put("tried",1)));
        JSONObject doc=new JSONObject(BackupLogic.archive(d,BackupTest.finance(),p).toString());
        ok(doc.getInt("version")==3&&!doc.getJSONObject("prices").has("status"),"asset backup is version 3 without device state");
        BackupLogic.Data back=BackupLogic.parse(doc);
        ok(same(AssetLogic.summary(back.ledger,back.prices).total(),AssetLogic.summary(d,p).total().toPlainString())&&FinanceLogic.wallets(back.ledger).get("Cash")==before.get("Cash")-101000,"asset round trip");
        ok(AssetLogic.reserved(back.ledger,"wedding").equals(AssetLogic.reserved(d,"wedding")),"reservations round trip");
        ok(BackupLogic.parse(new JSONObject(BackupLogic.archive(back.ledger,back.finance,back.prices).toString())).ledger.getJSONArray("transactions").length()==d.getJSONArray("transactions").length(),"importing again adds nothing");
        rejects(()->{JSONObject b=new JSONObject(doc.toString());JSONArray t=b.getJSONObject("data").getJSONObject("assets").getJSONArray("tx");t.put(t.getJSONObject(0));BackupLogic.parse(b);},"duplicate asset id");
        rejects(()->{JSONObject b=new JSONObject(doc.toString());b.getJSONObject("data").getJSONArray("transactions").remove(0);BackupLogic.parse(b);},"purchase without its wallet row");
        rejects(()->{JSONObject b=new JSONObject(doc.toString());b.getJSONObject("data").remove("assets");BackupLogic.parse(b);},"wallet row without its purchase");
        rejects(()->{JSONObject b=new JSONObject(doc.toString());b.getJSONObject("data").getJSONObject("assets").getJSONArray("tx").getJSONObject(2).put("fee",5);BackupLogic.parse(b);},"amounts must agree");
        rejects(()->{JSONObject b=new JSONObject(doc.toString());b.getJSONObject("prices").getJSONObject("series").getJSONObject("btc").getJSONObject("2026-12-30").put("v","-5");BackupLogic.parse(b);},"negative stored price");
        rejects(()->BackupLogic.parse(new JSONObject(doc.toString()).put("version",4)),"future format");
    }
    static void proof()throws Exception{
        JSONObject p=AssetLogic.proof("Pembelian BTC berhasil\nJumlah 0,00031 BTC\nNilai transaksi Rp300.000\nBiaya Rp2.000\nTotal Rp302.000");
        ok(p.getString("inst").equals("btc")&&p.getString("qtyText").equals("0,00031")&&p.getLong("gross")==300000&&p.getLong("fee")==2000&&p.getString("kind").equals("buy"),"read a receipt");
        ok(!AssetLogic.proof("Deposit berhasil. Total Rp300.000").has("qtyText"),"BTC amount is never guessed");
        ok(AssetLogic.proof("OTP 123456 beli 0,1 BTC")==null&&AssetLogic.proof("halo")==null,"unsafe or empty text");
        JSONObject d=rec(ledger(1000000),row("buy","btc","indodax","0.00031",300000,2000,"2026-12-30").put("proof",p.getString("proof")));
        rejects(()->rec(d,row("buy","btc","indodax","0.00031",300000,2000,"2026-12-30").put("proof",p.getString("proof"))),"same receipt twice");
        ok(AssetLogic.proof("Pembelian emas berhasil 1.250 gram total Rp2.000.000").getString("qtyText").equals("1.250"),"ambiguous quantity is kept for the person to confirm");
    }
}
