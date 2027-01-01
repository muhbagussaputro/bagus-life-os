package id.alexander.lifeos;
import org.json.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import id.alexander.lifeos.PriceLogic.*;

/** Response shapes follow the live samples of 2026-12-30; the numbers are synthetic. */
public class PriceTest {
    static int count=0;
    static void ok(boolean v,String title){if(!v)throw new AssertionError(title);System.out.println("PASS "+title);count++;}
    static BigDecimal n(String s){return new BigDecimal(s);}
    static final String PAIRS="[{\"id\":\"ethidr\"},{\"id\":\"btcidr\",\"base_currency\":\"idr\",\"traded_currency\":\"btc\",\"is_maintenance\":0,\"is_market_suspended\":0}]";
    static String btc(String last,long t){return "{\"ticker\":{\"last\":\""+last+"\",\"server_time\":"+t+",\"vol_btc\":\"1\",\"vol_idr\":\"2\"}}";}
    static String xau(String v,String t){return "{\"currency\":\"USD\",\"symbol\":\"XAU\",\"price\":"+v+",\"updatedAt\":\""+t+"\"}";}
    static String fx(String v,String d){return "{\"date\":\""+d+"\",\"base\":\"USD\",\"quote\":\"IDR\",\"rate\":"+v+"}";}
    static Instant now=Instant.parse("2026-12-30T02:00:00Z");
    static final Map<String,Deque<Resp>> script=new HashMap<>();static final List<String> calls=new ArrayList<>();static final List<Long> waits=new ArrayList<>();
    static void on(String url,Resp... r){script.put(url,new ArrayDeque<>(Arrays.asList(r)));}
    static Resp body(String s){return new Resp(200,s,null);}
    static final Net NET=url->{calls.add(url);Deque<Resp> q=script.get(url);if(q==null||q.isEmpty())throw new IOException("offline");return q.size()>1?q.poll():q.peek();};
    static JSONObject go(JSONObject p,String... keys)throws Exception{calls.clear();waits.clear();return PriceLogic.refresh(p,new LinkedHashSet<>(Arrays.asList(keys)),NET,waits::add,()->now);}
    static void bad(String key,String body,String title){try{PriceLogic.parse(key,body,now);}catch(Bad e){ok(true,title);return;}throw new AssertionError("Accepted: "+title);}
    static Quote gold(JSONObject p){return PriceLogic.latest(p,AssetLogic.GOLD,"auto");}

    public static void main(String[] a)throws Exception{
        ok(PriceLogic.gram(n("3110.34768"),n("16000")).compareTo(n("1600000"))==0,"3.110,34768 USD × 16.000 = Rp1.600.000 per gram");
        long t=now.getEpochSecond()-1;
        ok(PriceLogic.parse("btc",btc("900000000",t),now).eff.equals("2026-12-30T01:59:59Z")&&PriceLogic.parse("btc",btc("900000000",t*1000),now).eff.equals("2026-12-30T01:59:59Z"),"server time in seconds or milliseconds");
        bad("btc","{\"error\":\"invalid_pair\",\"error_description\":\"Invalid Pair\"}","invalid pair with HTTP 200");
        for(String v:new String[]{"0","-1","x","60000"})bad("btc",btc(v,t),"BTC price "+v);
        bad("btc",btc("900000000",t+9000),"BTC time in the future");
        bad("xau",xau("3500","2026-12-30T01:00:00Z").replace("XAU","XAG"),"wrong metal");
        bad("xau",xau("3500","2026-12-30T01:00:00Z").replace("USD","EUR"),"wrong currency");
        bad("xau",xau("112","2026-12-30T01:00:00Z"),"price per gram instead of per ounce");
        bad("xau",xau("3500","kemarin"),"unreadable time");bad("xau","<html>","html answer");
        bad("usdidr",fx("16000","2026-12-30").replace("IDR","JPY"),"wrong quote currency");bad("usdidr",fx("0.0000625","2026-12-30"),"inverted rate");
        for(String s:new String[]{PAIRS.replace("btcidr","btcusdt"),PAIRS.replace("\"idr\"","\"usdt\""),PAIRS.replace("suspended\":0","suspended\":1"),"{}"})
            try{PriceLogic.checkPairs(s);throw new AssertionError("pairs");}catch(Bad e){ok(true,"pair list rejected");}

        on(PriceLogic.URL_PAIRS,body(PAIRS));on(PriceLogic.URLS[0],body(btc("900000000",t)));on(PriceLogic.URLS[1],body(xau("3110.34768","2026-12-30T01:59:00Z")));on(PriceLogic.URLS[2],body(fx("16000","2026-12-30")));
        JSONObject p=go(new JSONObject(),"btc","xau","usdidr");
        ok(calls.equals(Arrays.asList(PriceLogic.URLS[1],PriceLogic.URLS[2]))&&gold(p).idr.compareTo(n("1600000"))==0,"first round contacts gold and FX only even when asked for BTC");
        ok(gold(p).fxDay.equals("2026-12-30")&&gold(p).eff.equals("2026-12-30T01:59:00Z"),"both source times are kept");
        p=go(p,"btc","xau","usdidr");ok(calls.size()==2,"later rounds also make only two requests");
        ok(PriceLogic.last(p,"xau").getString("at").equals(now.toString())&&p.getJSONObject("series").getJSONObject("xau").length()==1,"one point per day");
        ok(PriceLogic.last(p,"btc")==null&&PriceLogic.status(p,"btc").has("error"),"blocked BTC request cannot populate a price");
        ok(go(p).toString().equals(p.toString())&&calls.isEmpty(),"no wanted source, no request");
        ok(go(p,"xau")!=null&&calls.equals(Arrays.asList(PriceLogic.URLS[1])),"a switched-off source is never contacted");

        // Exchange rate moves while XAU does not.
        on(PriceLogic.URLS[2],body(fx("16160","2026-12-30")));JSONObject moved=go(p,"xau","usdidr");
        ok(gold(moved).idr.compareTo(n("1616000"))==0,"rate change alone changes the rupiah price");

        // Midnight in Jakarta, wherever the phone is.
        TimeZone zone=TimeZone.getDefault();
        for(String z:new String[]{"Asia/Jakarta","America/New_York","Asia/Jayapura"}){
            TimeZone.setDefault(TimeZone.getTimeZone(z));
            now=Instant.parse("2026-12-30T16:59:00Z");on(PriceLogic.URLS[1],body(xau("3111",now.toString())));JSONObject q=go(p,"xau");
            now=Instant.parse("2026-12-30T17:01:00Z");on(PriceLogic.URLS[1],body(xau("3112",now.toString())));q=go(q,"xau");
            JSONObject s=q.getJSONObject("series").getJSONObject("xau");
            ok(s.length()==2&&s.getJSONObject("2026-12-30").getString("v").equals("3111")&&s.getJSONObject("2026-12-31").getString("v").equals("3112"),"23.59 and 00.01 WIB are two days in "+z);
        }
        TimeZone.setDefault(zone);
        ok(PriceLogic.untilMorning(Instant.parse("2026-12-30T00:59:00Z"))==60000&&PriceLogic.untilMorning(Instant.parse("2026-12-30T01:00:00Z"))==86400000L,"next check at 08.00 WIB");

        // Weekend: checked on Sunday, observed on Friday.
        now=Instant.parse("2027-01-02T02:00:00Z");on(PriceLogic.URLS[2],body(fx("16000","2027-01-01")));p=go(p,"usdidr");
        now=Instant.parse("2027-01-03T02:00:00Z");p=go(p,"usdidr");JSONObject f=PriceLogic.last(p,"usdidr");
        ok(f.getString("eff").equals("2027-01-01")&&AssetLogic.wib(Instant.parse(f.getString("at"))).toString().equals("2027-01-03"),"Friday rate stays dated Friday");
        on(PriceLogic.URLS[2],body(fx("15900","2026-12-31")));JSONObject older=go(p,"usdidr");
        ok(PriceLogic.last(older,"usdidr").getString("v").equals("16000")&&PriceLogic.status(older,"usdidr").has("error"),"older data is refused");
        Quote g=gold(p);ok(g.stale(now),"gold older than 24 hours is marked old");
        now=Instant.parse("2027-01-03T02:00:00Z");on(PriceLogic.URLS[1],body(xau("3110.34768","2027-01-03T01:59:00Z")));p=go(p,"xau");
        ok(!gold(p).stale(now)&&gold(p).stale(Instant.parse("2027-01-04T02:00:00Z")),"24 hour limit");
        ok(!gold(p).stale(Instant.parse("2027-01-03T03:00:00Z")),"two day old rate is still current");
        Quote rate=new Quote();rate.eff="2027-01-06T01:00:00Z";rate.fxDay="2027-01-01";ok(rate.stale(Instant.parse("2027-01-06T02:00:00Z"))&&!rate.stale(Instant.parse("2027-01-05T02:00:00Z")),"rate older than four calendar days");

        // Failures.
        now=Instant.parse("2027-01-04T02:00:00Z");JSONObject keep=p;
        script.remove(PriceLogic.URLS[1]);on(PriceLogic.URLS[2],body(fx("16100","2027-01-04")));p=go(keep,"xau","usdidr");
        ok(Collections.frequency(calls,PriceLogic.URLS[1])==3&&waits.equals(Arrays.asList(2000L,6000L)),"offline: two retries with a growing pause");
        ok(PriceLogic.last(p,"usdidr").getString("v").equals("16100")&&PriceLogic.last(p,"xau").getString("eff").equals("2027-01-03T01:59:00Z"),"one failure does not block the others or change dates");
        on(PriceLogic.URLS[1],new Resp(503,"",null),new Resp(502,"",null),body(xau("3120","2027-01-04T01:59:00Z")));p=go(keep,"xau");
        ok(calls.size()==3&&PriceLogic.last(p,"xau").getString("v").equals("3120"),"5xx recovers on the third try");
        on(PriceLogic.URLS[1],new Resp(429,"","7200"));p=go(keep,"xau");
        ok(calls.size()==1&&PriceLogic.status(p,"xau").getLong("next")==now.toEpochMilli()+7200000,"429 is not retried and Retry-After is kept");
        go(p,"xau");ok(calls.isEmpty(),"no request before Retry-After");
        ok(PriceLogic.retryAfter("Mon, 04 Jan 2027 02:10:00 GMT",now)==600000&&PriceLogic.retryAfter(null,now)==900000&&PriceLogic.retryAfter("999999999",now)==86400000L,"Retry-After formats");
        on(PriceLogic.URLS[1],new Resp(404,"",null));go(keep,"xau");ok(calls.size()==1,"4xx is not retried");
        JSONObject full=AssetLogic.copy(keep);FinanceLogic.put(full,"status",new JSONObject().put("xau",new JSONObject().put("day","2027-01-04").put("count",24)));
        go(full,"xau");ok(calls.isEmpty(),"daily limit");

        // Sudden jumps.
        on(PriceLogic.URLS[1],body(xau("4500","2027-01-04T01:59:00Z")),body(xau("3115","2027-01-04T01:59:30Z")));p=go(keep,"xau");
        ok(PriceLogic.last(p,"xau").getString("v").equals("3110.34768")&&PriceLogic.status(p,"xau").getString("error").contains("Lonjakan"),"unconfirmed jump is refused");
        on(PriceLogic.URLS[1],body(xau("4500","2027-01-04T01:59:00Z")),body(xau("4510","2027-01-04T01:59:30Z")));p=go(keep,"xau");
        ok(PriceLogic.last(p,"xau").getString("v").equals("4510"),"confirmed jump is kept");

        // Manual prices.
        JSONObject m=PriceLogic.manual(p,"gold",n("1500000"),"Buyback",LocalDate.parse("2027-01-02"),now);
        on(PriceLogic.URLS[1],body(xau("4520","2027-01-04T01:59:40Z")));JSONObject after=PriceLogic.merge(m,go(m,"xau"));
        Quote hand=PriceLogic.latest(after,AssetLogic.GOLD,"manual");
        ok(hand.idr.compareTo(n("1500000"))==0&&hand.eff.equals("2027-01-02")&&hand.kind.equals("Buyback"),"online price never replaces a manual one");
        ok(gold(after).idr.compareTo(hand.idr)!=0,"spot stays a separate comparison");
        JSONObject fixed=PriceLogic.manual(after,"gold",n("1510000"),"Buyback",LocalDate.parse("2027-01-02"),now);
        ok(PriceLogic.latest(fixed,AssetLogic.GOLD,"manual").was.equals("1500000"),"correction is visible");
        ok(PriceLogic.merge(fixed,after).getJSONObject("manual").getJSONObject("gold").getJSONObject("2027-01-02").getString("v").equals("1510000"),"manual price typed during a refresh survives");
        try{PriceLogic.manual(p,"gold",n("0"),"Buyback",LocalDate.parse("2027-01-02"),now);throw new AssertionError();}catch(Exception e){ok(true,"zero manual price");}

        // History gaps, borrowed rate.
        JSONObject h=new JSONObject();Instant d1=Instant.parse("2027-01-01T02:00:00Z"),d3=Instant.parse("2027-01-03T02:00:00Z");
        PriceLogic.store(h,"xau",new Obs(n("3000"),d1),d1);PriceLogic.store(h,"usdidr",new Obs(n("16000"),LocalDate.parse("2027-01-01")),d1);PriceLogic.store(h,"xau",new Obs(n("3010"),d3),d3);
        ok(PriceLogic.on(h,AssetLogic.GOLD,"auto",LocalDate.parse("2027-01-02"))==null&&PriceLogic.on(h,AssetLogic.GOLD,"auto",LocalDate.parse("2027-01-03")).copied&&!PriceLogic.on(h,AssetLogic.GOLD,"auto",LocalDate.parse("2027-01-01")).copied,"gap stays a gap, borrowed rate is an estimate");

        // Policy.
        JSONObject data=AssetTest.ledger(0);
        ok(PriceLogic.wanted(data,new HashSet<>()).equals(new HashSet<>(Arrays.asList("xau","usdidr")))&&PriceLogic.wanted(AssetLogic.setWatch(data,"gold",false),new HashSet<>()).isEmpty(),"only online gold and exchange-rate sources are scheduled");
        ok(!PriceLogic.allowed(PriceLogic.URL_PAIRS)&&!PriceLogic.allowed(PriceLogic.URLS[0]),"public build denies both INDODAX API routes");
        ok(PriceLogic.wanted(data,Collections.singleton("xau")).equals(Collections.singleton("usdidr")),"enabled source switch");
        PriceLogic.store(p,"btc",new Obs(n("900000000"),now),now);
        ok(AssetLogic.basis(data,"btc|wallet").equals("manual")&&PriceLogic.latest(p,AssetLogic.BTC,"auto")==null&&PriceLogic.on(p,AssetLogic.BTC,"auto",LocalDate.parse("2026-12-30"))==null,"Bitcoin stays manual even when cached observations exist");
        JSONObject manualBtc=PriceLogic.manual(p,"btc",n("900000000"),"Harga manual",LocalDate.parse("2027-01-04"),now);
        ok(PriceLogic.latest(manualBtc,AssetLogic.BTC,"manual").idr.compareTo(n("900000000"))==0,"manual Bitcoin price still values holdings");
        JSONObject none=new JSONObject();Set<String> all=PriceLogic.wanted(data,new HashSet<>());
        ok(PriceLogic.due(none,all,now),"missed day is due");
        ok(PriceLogic.manualWait(now.toEpochMilli()-10000,now)==50000&&PriceLogic.manualWait(now.toEpochMilli()-60000,now)==0&&PriceLogic.manualWait(now.toEpochMilli()+9000000,now)==0,"one manual refresh per 60 seconds, clock changes do not lock it");
        ok(!PriceLogic.allowed("https://indodax.com/api/ticker/ethidr")&&!PriceLogic.allowed("http://api.gold-api.com/price/XAU")&&PriceLogic.link(PriceLogic.LINK_BTC)&&!PriceLogic.link(PriceLogic.LINK_BTC+"?qty=1"),"addresses are fixed");
        for(String u:PriceLogic.URLS)ok(u.startsWith("https://"),"https "+u);
        System.out.println("TOTAL "+count+" passed");
    }
}
