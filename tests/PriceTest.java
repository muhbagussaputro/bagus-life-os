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
    static String btc(String last,String date){return "{\"date\":\""+date+"\",\"btc\":{\"idr\":\""+last+"\"}}";}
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
        if(a.length>0){for(String file:a){Obs o=PriceLogic.parse("btc",new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)),java.nio.charset.StandardCharsets.UTF_8),Instant.now());System.out.println("Provider response parsed: "+o.eff+" BTC/IDR "+o.value);}}
        String today="2026-12-30";
        ok(PriceLogic.parse("btc",btc("900000000",today),now).eff.equals(today),"Currency API quote keeps observation date");
        bad("btc","{\"error\":\"invalid_pair\",\"error_description\":\"Invalid Pair\"}","invalid pair with HTTP 200");
        for(String v:new String[]{"0","-1","x","60000"})bad("btc",btc(v,today),"BTC price "+v);
        bad("btc",btc("900000000","2026-12-31"),"BTC day in the future");
        bad("btc",btc("900000000","2026-12-27"),"stale BTC response");
        bad("btc",btc("900000000",today).replace("idr","usd"),"wrong BTC quote currency");
        bad("xau",xau("3500","2026-12-30T01:00:00Z").replace("XAU","XAG"),"wrong metal");
        bad("xau",xau("3500","2026-12-30T01:00:00Z").replace("USD","EUR"),"wrong currency");
        bad("xau",xau("112","2026-12-30T01:00:00Z"),"price per gram instead of per ounce");
        bad("xau",xau("3500","kemarin"),"unreadable time");bad("xau","<html>","html answer");
        bad("usdidr",fx("16000","2026-12-30").replace("IDR","JPY"),"wrong quote currency");bad("usdidr",fx("0.0000625","2026-12-30"),"inverted rate");
        on(PriceLogic.URLS[0],body(btc("900000000",today)));on(PriceLogic.URLS[1],body(xau("3110.34768","2026-12-30T01:59:00Z")));on(PriceLogic.URLS[2],body(fx("16000","2026-12-30")));
        JSONObject p=go(new JSONObject(),"btc","xau","usdidr");
        ok(calls.equals(Arrays.asList(PriceLogic.URLS))&&gold(p).idr.compareTo(n("1600000"))==0,"BTC, gold and FX refresh together");
        ok(gold(p).fxDay.equals("2026-12-30")&&gold(p).eff.equals("2026-12-30T01:59:00Z"),"both source times are kept");
        p=go(p,"btc","xau","usdidr");ok(calls.size()==3,"one request per enabled source");
        ok(PriceLogic.last(p,"xau").getString("at").equals(now.toString())&&p.getJSONObject("series").getJSONObject("xau").length()==1,"one point per day");
        ok(PriceLogic.latest(p,AssetLogic.BTC,"auto").kind.equals("Acuan harian")&&PriceLogic.last(p,"btc").getString("eff").equals(today),"BTC is labeled a daily reference");
        on(PriceLogic.URLS[0],new Resp(503,"",null));on(PriceLogic.BTC_MIRROR,body(btc("910000000",today)));
        JSONObject mirror=go(p,"btc");ok(calls.contains(PriceLogic.BTC_MIRROR)&&PriceLogic.latest(mirror,AssetLogic.BTC,"auto").idr.compareTo(n("910000000"))==0,"mirror handles primary failure");
        on(PriceLogic.URLS[0],new Resp(429,"","900"));go(p,"btc");ok(calls.equals(Collections.singletonList(PriceLogic.URLS[0])),"honor 429 without mirror requests");
        on(PriceLogic.URLS[0],body(btc("900000000","2026-12-27")));on(PriceLogic.BTC_MIRROR,body(btc("910000000",today)));
        ok(PriceLogic.latest(go(p,"btc"),AssetLogic.BTC,"auto").idr.compareTo(n("910000000"))==0,"stale CDN response uses mirror");
        on(PriceLogic.URLS[0],body(btc("905000000","2026-12-29")));
        ok(PriceLogic.latest(go(p,"btc"),AssetLogic.BTC,"auto").idr.compareTo(n("910000000"))==0,"older CDN quote cannot replace a newer one and uses mirror");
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
        ok(PriceLogic.wanted(data,new HashSet<>()).equals(new HashSet<>(Arrays.asList("btc","xau","usdidr"))),"all watched sources scheduled");
        ok(!PriceLogic.allowed("https://indodax.com/api/pairs")&&!PriceLogic.allowed("https://indodax.com/api/ticker/btcidr"),"INDODAX routes remain excluded");
        ok(PriceLogic.wanted(data,new HashSet<>(Arrays.asList("xau","btc"))).equals(Collections.singleton("usdidr")),"enabled source switch");
        PriceLogic.child(p,"series").remove("btc");
        PriceLogic.store(p,"btc",new Obs(n("900000000"),now),now);
        ok(AssetLogic.basis(data,"btc|wallet").equals("auto")&&PriceLogic.latest(p,AssetLogic.BTC,"auto")==null,"old spot observation is not shown as Currency API");
        JSONObject manualBtc=PriceLogic.manual(p,"btc",n("900000000"),"Harga manual",LocalDate.parse("2027-01-04"),now);
        ok(PriceLogic.latest(manualBtc,AssetLogic.BTC,"manual").idr.compareTo(n("900000000"))==0,"manual Bitcoin price still values holdings");
        ok(PriceLogic.latest(manualBtc,AssetLogic.BTC,"auto").manual,"manual fallback when no daily quote exists");
        JSONObject none=new JSONObject();Set<String> all=PriceLogic.wanted(data,new HashSet<>());
        ok(PriceLogic.due(none,all,now),"missed day is due");
        ok(PriceLogic.manualWait(now.toEpochMilli()-10000,now)==50000&&PriceLogic.manualWait(now.toEpochMilli()-60000,now)==0&&PriceLogic.manualWait(now.toEpochMilli()+9000000,now)==0,"one manual refresh per 60 seconds, clock changes do not lock it");
        ok(!PriceLogic.allowed("https://indodax.com/api/ticker/ethidr")&&!PriceLogic.allowed("http://api.gold-api.com/price/XAU")&&PriceLogic.link(PriceLogic.LINK_BTC)&&!PriceLogic.link(PriceLogic.LINK_BTC+"?qty=1"),"addresses are fixed");
        for(String u:PriceLogic.URLS)ok(u.startsWith("https://"),"https "+u);
        System.out.println("TOTAL "+count+" passed");
    }
}
