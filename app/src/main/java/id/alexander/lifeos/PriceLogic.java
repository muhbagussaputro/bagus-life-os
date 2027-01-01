package id.alexander.lifeos;

import org.json.*;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;

/**
 * Price parsing, checks, daily points and the refresh policy. No Android and no
 * ledger access, so a refresh cannot reach wallet or asset transactions.
 */
final class PriceLogic {
    private PriceLogic(){}
    /** Grams in one troy ounce. */
    static final BigDecimal OUNCE=new BigDecimal("31.1034768");
    static final String B="btc",X="xau",F="usdidr";
    static final String[] SOURCES={B,X,F};
    static final String[] NAMES={"Currency API · BTC/IDR harian","Gold API · XAU/USD","Frankfurter · USD/IDR"};
    static final String[] SHORT={"Currency API","Gold API","Frankfurter"};
    static final String BTC_MIRROR="https://latest.currency-api.pages.dev/v1/currencies/btc.min.json";
    static final String[] URLS={"https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/btc.min.json","https://api.gold-api.com/price/XAU","https://api.frankfurter.dev/v2/rate/USD/IDR"};
    /** Unit sanity: a value outside these bounds means a wrong pair, currency or unit. */
    static final String[][] BOUNDS={{"10000000","100000000000"},{"200","50000"},{"5000","100000"}};
    static final int[] JUMP={30,12,8};
    static final int KEEP_DAYS=2200,DAILY_LIMIT=24;
    static final long MANUAL_GAP=60_000L,AUTO_GAP=15*60_000L;

    static int index(String key){for(int i=0;i<SOURCES.length;i++)if(SOURCES[i].equals(key))return i;throw new IllegalArgumentException(key);}
    static boolean allowed(String url){return BTC_MIRROR.equals(url)||Arrays.asList(URLS).contains(url);}
    /** Links the user can open. No holdings are ever added to them. */
    static final String LINK_BTC="https://www.tradingview.com/symbols/BTCUSD/",
        LINK_GOLD="https://www.tradingview.com/symbols/XAUUSD/",LINK_BUYBACK="https://www.logammulia.com/id/sell/gold";
    static boolean link(String url){return LINK_BTC.equals(url)||LINK_GOLD.equals(url)||LINK_BUYBACK.equals(url);}

    static final class Bad extends Exception { Bad(String m){super(m);} }
    static final class Obs {
        final BigDecimal value;final String eff;final LocalDate day;final Instant at;
        Obs(BigDecimal v,Instant t){value=v;at=t;eff=t.toString();day=AssetLogic.wib(t);}
        Obs(BigDecimal v,LocalDate d){value=v;at=null;eff=d.toString();day=d;}
    }

    // --------------------------------------------------------------- parsing
    private static BigDecimal number(Object raw)throws Bad{
        try{
            if(!(raw instanceof String)&&!(raw instanceof Number))throw new NumberFormatException();
            return new BigDecimal(raw.toString());
        }catch(NumberFormatException e){throw new Bad("Format harga berubah.");}
    }
    private static JSONObject json(String body)throws Bad{
        try{return new JSONObject(body);}catch(JSONException e){throw new Bad("Respons bukan format yang dikenal.");}
    }

    static Obs parse(String key,String body,Instant now)throws Bad{
        JSONObject o=json(body);
        try{
            Obs r;
            if(key.equals(B)){
                LocalDate day=LocalDate.parse(o.getString("date")), today=now.atZone(ZoneOffset.UTC).toLocalDate();
                if(day.isAfter(today))throw new Bad("Tanggal acuan Bitcoin ada di masa depan.");
                if(day.isBefore(today.minusDays(2)))throw new Bad("Acuan harian Bitcoin terlalu lama.");
                r=new Obs(number(o.getJSONObject("btc").get("idr")),day);
            }else if(key.equals(X)){
                if(!"XAU".equals(o.getString("symbol"))||!"USD".equals(o.optString("currency","USD")))throw new Bad("Simbol atau mata uang emas tidak cocok.");
                r=new Obs(number(o.get("price")),Instant.parse(o.getString("updatedAt")));
            }else{
                if(!"USD".equals(o.getString("base"))||!"IDR".equals(o.getString("quote")))throw new Bad("Pasangan kurs tidak cocok.");
                r=new Obs(number(o.get("rate")),LocalDate.parse(o.getString("date")));
            }
            String[] b=BOUNDS[index(key)];
            if(r.value.signum()<=0)throw new Bad("Harga nol atau negatif ditolak.");
            if(r.value.compareTo(new BigDecimal(b[0]))<0||r.value.compareTo(new BigDecimal(b[1]))>0)throw new Bad("Satuan harga tidak masuk akal.");
            if(r.at!=null?r.at.isAfter(now.plusSeconds(600)):r.day.isAfter(AssetLogic.wib(now).plusDays(1)))throw new Bad("Waktu harga ada di masa depan.");
            return r;
        }catch(JSONException|DateTimeException|ArithmeticException e){throw new Bad("Format harga berubah.");}
    }
    static BigDecimal gram(BigDecimal usdPerOunce,BigDecimal idrPerUsd){
        return usdPerOunce.multiply(idrPerUsd).divide(OUNCE,MathContext.DECIMAL64);
    }

    // ---------------------------------------------------------------- storage
    static JSONObject child(JSONObject o,String k){JSONObject c=o.optJSONObject(k);if(c==null){c=new JSONObject();FinanceLogic.put(o,k,c);}return c;}
    private static JSONObject days(JSONObject prices,String key){JSONObject s=prices.optJSONObject("series");return s==null?null:s.optJSONObject(key);}
    private static String lastKey(JSONObject o){String best=null;if(o!=null)for(Iterator<String> it=o.keys();it.hasNext();){String k=it.next();if(best==null||k.compareTo(best)>0)best=k;}return best;}
    private static String floorKey(JSONObject o,String max){String best=null;if(o!=null)for(Iterator<String> it=o.keys();it.hasNext();){String k=it.next();if(k.compareTo(max)<=0&&(best==null||k.compareTo(best)>0))best=k;}return best;}
    static JSONObject last(JSONObject prices,String key){JSONObject d=days(prices,key);String k=lastKey(d);return k==null?null:d.optJSONObject(k);}
    static LocalDate effDay(String eff){return eff.length()==10?LocalDate.parse(eff):AssetLogic.wib(Instant.parse(eff));}
    private static int compareEff(String a,String b){
        return a.length()==10||b.length()==10?effDay(a).compareTo(effDay(b)):Instant.parse(a).compareTo(Instant.parse(b));
    }
    /** True when a big move needs a second look before it is stored. */
    static boolean extreme(JSONObject prices,String key,Obs o){
        JSONObject p=last(prices,key);if(p==null)return false;
        BigDecimal old=new BigDecimal(p.optString("v"));
        BigDecimal pct=o.value.subtract(old).abs().multiply(BigDecimal.valueOf(100)).divide(old,4,RoundingMode.HALF_UP);
        long gap=Math.max(0,o.day.toEpochDay()-effDay(p.optString("eff")).toEpochDay());
        return pct.compareTo(BigDecimal.valueOf(JUMP[index(key)]*(gap>30?3L:gap>7?2L:1L)))>0;
    }
    static boolean confirms(Obs a,Obs b){
        return a.value.subtract(b.value).abs().multiply(BigDecimal.valueOf(100)).compareTo(a.value.multiply(BigDecimal.valueOf(2)))<=0;
    }
    /** One point per WIB day of the check. The observation keeps its own time. */
    static void store(JSONObject prices,String key,Obs o,Instant now)throws Bad{
        JSONObject p=last(prices,key);
        if(p!=null&&compareEff(o.eff,p.optString("eff"))<0)throw new Bad("Data penyedia lebih lama dari yang tersimpan.");
        JSONObject d=child(child(prices,"series"),key);
        FinanceLogic.put(d,AssetLogic.wib(now).toString(),FinanceLogic.json("v",AssetLogic.plain(o.value),"eff",o.eff,"at",now.toString()));
        while(d.length()>KEEP_DAYS){String first=null;for(Iterator<String> it=d.keys();it.hasNext();){String k=it.next();if(first==null||k.compareTo(first)<0)first=k;}d.remove(first);}
    }
    static final String[] MANUAL={"Buyback","Harga jual kembali penyedia","NAB per unit","Harga per lembar","Harga manual"};
    /** A manual price has its own store and is never replaced by an online price. */
    static JSONObject manual(JSONObject prices,String inst,BigDecimal value,String kind,LocalDate day,Instant now)throws Exception{
        if(value.signum()<=0||value.compareTo(BigDecimal.valueOf(FinanceLogic.MAX))>0)throw new Exception("Harga harus lebih dari nol.");
        if(day.isAfter(AssetLogic.wib(now)))throw new Exception("Tanggal berlaku tidak boleh di masa depan.");
        if(!Arrays.asList(MANUAL).contains(kind))throw new Exception("Jenis harga tidak dikenal.");
        JSONObject out=AssetLogic.copy(prices),d=child(child(out,"manual"),inst),old=d.optJSONObject(day.toString());
        JSONObject row=FinanceLogic.json("v",AssetLogic.plain(value),"kind",kind,"at",now.toString());
        if(old!=null&&new BigDecimal(old.optString("v")).compareTo(value)!=0)FinanceLogic.put(row,"was",old.optString("v"));
        FinanceLogic.put(d,day.toString(),row);return out;
    }

    // ----------------------------------------------------------------- quotes
    static final class Quote {
        BigDecimal idr;
        /** Observation time or date, the exchange-rate date for gold, and when the phone checked it. */
        String eff,fxDay,at,source,kind,was;
        boolean manual,copied;
        boolean stale(Instant now){
            if(manual)return false;
            boolean spot=eff.length()>10&&Duration.between(Instant.parse(eff),now).toHours()>=24&&Duration.between(Instant.parse(eff),now).compareTo(Duration.ofHours(24))>0;
            return spot||(eff.length()==10&&"Acuan harian".equals(kind)&&now.atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()-LocalDate.parse(eff).toEpochDay()>2)||(fxDay!=null&&AssetLogic.wib(now).toEpochDay()-LocalDate.parse(fxDay).toEpochDay()>4);
        }
    }
    private static Quote online(JSONObject prices,AssetLogic.Inst inst,String day,boolean exact){
        JSONObject a=days(prices,inst.auto.equals("btc")?B:X);
        String k=exact?(a!=null&&a.has(day)?day:null):floorKey(a,day);if(k==null)return null;
        JSONObject r=a.optJSONObject(k);Quote q=new Quote();q.eff=r.optString("eff");q.at=r.optString("at");
        q.copied=exact&&!effDay(q.eff).toString().equals(day);
        if(inst.auto.equals("btc")){
            if(q.eff.length()!=10)return null; // Do not relabel a legacy spot observation as Currency API.
            q.idr=new BigDecimal(r.optString("v"));q.source=SHORT[0];q.kind="Acuan harian";return q;
        }
        JSONObject f=days(prices,F);String fk=floorKey(f,day);if(fk==null)return null;
        // A day point may borrow a recent rate, but it is then marked as an estimate.
        if(exact&&!fk.equals(day)){if(LocalDate.parse(day).toEpochDay()-LocalDate.parse(fk).toEpochDay()>4)return null;q.copied=true;}
        JSONObject x=f.optJSONObject(fk);q.fxDay=effDay(x.optString("eff")).toString();
        q.idr=gram(new BigDecimal(r.optString("v")),new BigDecimal(x.optString("v")));q.source=SHORT[1]+" + "+SHORT[2];q.kind="Spot emas murni";return q;
    }
    private static Quote byHand(JSONObject prices,AssetLogic.Inst inst,String day){
        JSONObject m=prices.optJSONObject("manual"),d=m==null?null:m.optJSONObject(inst.id);String k=floorKey(d,day);if(k==null)return null;
        JSONObject r=d.optJSONObject(k);Quote q=new Quote();q.idr=new BigDecimal(r.optString("v"));q.eff=k;q.at=r.optString("at");q.source="Dicatat sendiri";
        q.kind=r.optString("kind");q.manual=true;q.copied=!k.equals(day);if(r.has("was"))q.was=r.optString("was");return q;
    }
    /** Last valid price, whatever its age. The caller shows its date. */
    static Quote latest(JSONObject prices,AssetLogic.Inst inst,String basis){
        if(basis.equals("manual"))return byHand(prices,inst,"9999-12-31");
        Quote q=inst.auto.isEmpty()?null:online(prices,inst,"9999-12-31",false);
        if(inst==AssetLogic.BTC&&(q==null||q.stale(Instant.now()))){
            Quote manual=byHand(prices,inst,"9999-12-31");if(manual!=null)return manual;
        }
        return q;
    }
    /** Price for one day of history; null leaves a visible gap. */
    static Quote on(JSONObject prices,AssetLogic.Inst inst,String basis,LocalDate day){
        if(basis.equals("manual"))return byHand(prices,inst,day.toString());
        Quote q=inst.auto.isEmpty()?null:online(prices,inst,day.toString(),true);
        return q==null&&inst==AssetLogic.BTC?byHand(prices,inst,day.toString()):q;
    }

    // ---------------------------------------------------------------- refresh
    static final class Resp {final int status;final String body,retryAfter;Resp(int s,String b,String r){status=s;body=b;retryAfter=r;}}
    interface Net {Resp get(String url)throws java.io.IOException;}
    interface Pause {void sleep(long ms)throws InterruptedException;}
    interface Clock {Instant now();}

    /** Sources needed by watched or held instruments, minus the ones switched off. */
    static Set<String> wanted(JSONObject data,Set<String> off){
        Set<String> out=new LinkedHashSet<>();Map<String,AssetLogic.Pos> book=AssetLogic.book(data);
        for(AssetLogic.Inst i:AssetLogic.insts(data)){
            if(i.auto.isEmpty())continue;boolean need=AssetLogic.watched(data,i.id);
            for(AssetLogic.Pos p:book.values())if(p.inst.id.equals(i.id)&&p.qty.signum()>0)need=true;
            if(need){if(i.auto.equals("btc"))out.add(B);else{out.add(X);out.add(F);}}
        }
        out.removeAll(off);return out;
    }
    static JSONObject status(JSONObject prices,String key){JSONObject s=prices.optJSONObject("status");JSONObject r=s==null?null:s.optJSONObject(key);return r==null?new JSONObject():r;}
    /** Has today's WIB check been missed? */
    static boolean due(JSONObject prices,Set<String> wanted,Instant now){
        String today=AssetLogic.wib(now).toString();
        for(String k:wanted){
            JSONObject d=days(prices,k),s=status(prices,k);
            if((d==null||!d.has(today))&&ready(s,now)&&now.toEpochMilli()-s.optLong("tried")>=AUTO_GAP)return true;
        }
        return false;
    }
    static boolean ready(JSONObject s,Instant now){
        return now.toEpochMilli()>=s.optLong("next")&&(!AssetLogic.wib(now).toString().equals(s.optString("day"))||s.optInt("count")<DAILY_LIMIT);
    }
    static long manualWait(long lastManual,Instant now){long left=lastManual+MANUAL_GAP-now.toEpochMilli();return left>MANUAL_GAP?0:Math.max(0,left);}
    /** Seconds or an HTTP date. Never shorter than a minute, never longer than a day. */
    static long retryAfter(String header,Instant now){
        long ms=15*60_000L;
        if(header!=null)try{
            String h=header.trim();
            ms=h.matches("\\d{1,9}")?Long.parseLong(h)*1000:ZonedDateTime.parse(h,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-now.toEpochMilli();
        }catch(DateTimeException ignored){}
        return Math.max(60_000L,Math.min(86400_000L,ms));
    }
    /**
     * One round. Each source succeeds or fails on its own, network trouble and 5xx
     * are retried at most twice, and a failure keeps the last valid price.
     */
    static JSONObject refresh(JSONObject before,Set<String> wanted,Net net,Pause pause,Clock clock)throws InterruptedException{
        JSONObject p=AssetLogic.copy(before);
        for(String key:SOURCES){
            if(!wanted.contains(key))continue;
            JSONObject s=child(child(p,"status"),key);Instant start=clock.now();String today=AssetLogic.wib(start).toString();
            if(!today.equals(s.optString("day"))){FinanceLogic.put(s,"day",today);FinanceLogic.put(s,"count",0);}
            if(!ready(s,start))continue;
            FinanceLogic.put(s,"tried",start.toEpochMilli());
            try{
                Obs o=fetch(key,p,s,net,pause,clock);
                if(extreme(p,key,o)){
                    pause.sleep(3000);Obs again=fetch(key,p,s,net,pause,clock);
                    if(!confirms(o,again))throw new Bad("Lonjakan harga tidak terkonfirmasi.");
                    o=again;
                }
                store(p,key,o,clock.now());FinanceLogic.put(s,"ok",clock.now().toEpochMilli());s.remove("error");s.remove("next");
            }catch(Bad e){FinanceLogic.put(s,"error",e.getMessage());}
        }
        return p;
    }
    private static Obs fetch(String key,JSONObject p,JSONObject s,Net net,Pause pause,Clock clock)throws Bad,InterruptedException{
        try{
            Obs o=parse(key,call(URLS[index(key)],s,net,pause,clock),clock.now());JSONObject previous=last(p,key);
            if(key.equals(B)&&previous!=null&&compareEff(o.eff,previous.optString("eff"))<0)throw new Bad("Acuan Bitcoin lebih lama dari yang tersimpan.");
            return o;
        }
        catch(Bad e){
            if(!key.equals(B)||!ready(s,clock.now()))throw e;
            return parse(key,call(BTC_MIRROR,s,net,pause,clock),clock.now());
        }
    }
    private static String call(String url,JSONObject s,Net net,Pause pause,Clock clock)throws Bad,InterruptedException{
        if(!allowed(url))throw new Bad("Alamat harga tidak diizinkan.");
        for(int attempt=0;;attempt++){
            if(s.optInt("count")>=DAILY_LIMIT)throw new Bad("Batas pemeriksaan hari ini tercapai.");
            FinanceLogic.put(s,"count",s.optInt("count")+1);
            String problem;
            try{
                Resp r=net.get(url);
                if(r.status==200){if(r.body==null||r.body.isEmpty())throw new Bad("Respons kosong.");return r.body;}
                if(r.status==429){
                    FinanceLogic.put(s,"next",clock.now().toEpochMilli()+retryAfter(r.retryAfter,clock.now()));
                    throw new Bad("Penyedia meminta jeda. Dicoba lagi nanti.");
                }
                if(r.status<500)throw new Bad("Penyedia menolak permintaan ("+r.status+").");
                problem="Penyedia sedang bermasalah ("+r.status+").";
            }catch(java.io.IOException e){problem="Tidak ada koneksi ke penyedia.";}
            if(attempt==2)throw new Bad(problem);
            pause.sleep(attempt==0?2000:6000);
        }
    }
    /** Keep manual prices written while a refresh was running. */
    static JSONObject merge(JSONObject current,JSONObject refreshed){
        JSONObject out=AssetLogic.copy(refreshed);
        if(current.has("manual"))FinanceLogic.put(out,"manual",AssetLogic.copy(current).optJSONObject("manual"));else out.remove("manual");
        return out;
    }
    /** Milliseconds until the next 08.00 in Jakarta, independent of the phone's zone. */
    static long untilMorning(Instant now){
        ZonedDateTime n=now.atZone(AssetLogic.WIB),t=n.toLocalDate().atTime(8,0).atZone(AssetLogic.WIB);
        if(!t.isAfter(n))t=t.plusDays(1);return Duration.between(n,t).toMillis();
    }

    // ----------------------------------------------------------------- backup
    static boolean hasData(JSONObject p){return p!=null&&((p.optJSONObject("series")!=null&&p.optJSONObject("series").length()>0)||(p.optJSONObject("manual")!=null&&p.optJSONObject("manual").length()>0));}
    /** Prices only: no switches, attempts or errors. */
    static JSONObject clean(JSONObject p,JSONObject ledger)throws Exception{
        JSONObject out=new JSONObject(),series=new JSONObject(),manual=new JSONObject();
        JSONObject s=p==null?null:p.optJSONObject("series"),m=p==null?null:p.optJSONObject("manual");
        if(s!=null)for(Iterator<String> it=s.keys();it.hasNext();){
            String k=it.next();int i;try{i=index(k);}catch(IllegalArgumentException e){throw new Exception("Sumber harga cadangan tidak dikenal.");}
            JSONObject in=s.getJSONObject(k),d=new JSONObject();if(in.length()>KEEP_DAYS)throw new Exception("Riwayat harga terlalu panjang.");
            for(Iterator<String> x=in.keys();x.hasNext();){
                String day=x.next();LocalDate.parse(day);JSONObject r=in.getJSONObject(day);BigDecimal v=decimal(r.getString("v"));
                if(v.compareTo(new BigDecimal(BOUNDS[i][0]))<0||v.compareTo(new BigDecimal(BOUNDS[i][1]))>0)throw new Exception("Harga cadangan tidak valid.");
                effDay(r.getString("eff"));Instant.parse(r.getString("at"));d.put(day,BackupLogic.copyFields(r,"v","eff","at"));
            }
            series.put(k,d);
        }
        if(m!=null)for(Iterator<String> it=m.keys();it.hasNext();){
            String k=it.next();if(AssetLogic.inst(ledger,k)==null)throw new Exception("Harga untuk aset yang tidak dikenal.");
            JSONObject in=m.getJSONObject(k),d=new JSONObject();if(in.length()>KEEP_DAYS)throw new Exception("Riwayat harga terlalu panjang.");
            for(Iterator<String> x=in.keys();x.hasNext();){
                String day=x.next();LocalDate.parse(day);JSONObject r=in.getJSONObject(day);BigDecimal v=decimal(r.getString("v"));
                if(v.signum()<=0||v.compareTo(BigDecimal.valueOf(FinanceLogic.MAX))>0||!Arrays.asList(MANUAL).contains(r.getString("kind")))throw new Exception("Harga manual tidak valid.");
                if(r.has("was"))decimal(r.getString("was"));Instant.parse(r.getString("at"));d.put(day,BackupLogic.copyFields(r,"v","kind","at","was"));
            }
            manual.put(k,d);
        }
        return out.put("series",series).put("manual",manual);
    }
    private static BigDecimal decimal(String s)throws Exception{if(s.length()>40)throw new Exception("Harga tidak valid.");try{return new BigDecimal(s);}catch(NumberFormatException e){throw new Exception("Harga tidak valid.");}}
}
