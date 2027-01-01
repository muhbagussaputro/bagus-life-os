package id.alexander.lifeos;

import org.json.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;

/**
 * Pure asset ledger. Everything lives in the "assets" object of the main JSON,
 * so a purchase and its wallet row are written by one SharedPreferences commit.
 * Prices are read-only here: nothing in this class is changed by a price refresh.
 */
final class AssetLogic {
    private AssetLogic(){}
    static final String ROOT="assets", WEDDING="wedding", TODAY_KIND="setor";
    /** Wallet rows. They are neither income nor spending. */
    static final String BUY="asset_buy", SELL="asset_sell", FEE="asset_fee";
    static final ZoneId WIB=ZoneId.of("Asia/Jakarta");
    static final BigDecimal ZERO=BigDecimal.ZERO;
    static final int LIMIT=25000;

    /** The user must agree to release reserved money or units first. */
    static final class NeedRelease extends Exception {
        NeedRelease(String message){super(message);}
    }

    // ---------------------------------------------------------------- basics
    static LocalDate wib(Instant t){return t.atZone(WIB).toLocalDate();}
    static JSONObject copy(JSONObject o){
        try{return new JSONObject(o.toString());}catch(JSONException e){throw new IllegalArgumentException(e);}
    }
    static JSONObject empty(){
        return FinanceLogic.json("v",1,"tx",new JSONArray(),"allocs",new JSONArray(),"goals",new JSONArray(),
            "insts",new JSONArray(),"locs",new JSONArray(),"basis",new JSONObject(),"watch",new JSONObject(),"main",WEDDING,"blocked",0L);
    }
    /** Read access. Data from versions before 1.9 has no asset section and is left untouched. */
    static JSONObject root(JSONObject data){JSONObject r=data.optJSONObject(ROOT);return r==null?empty():r;}
    static JSONObject attach(JSONObject data){
        JSONObject r=data.optJSONObject(ROOT);
        if(r==null){r=empty();FinanceLogic.put(data,ROOT,r);}
        return r;
    }
    static boolean used(JSONObject data){
        JSONObject r=data.optJSONObject(ROOT);
        return r!=null&&(rows(r,"tx").length()>0||rows(r,"allocs").length()>0||rows(r,"goals").length()>0||rows(r,"insts").length()>0);
    }
    static JSONArray rows(JSONObject r,String key){JSONArray a=r.optJSONArray(key);return a==null?new JSONArray():a;}
    static JSONObject byId(JSONArray a,String id){
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&o.optString("id").equals(id))return o;}
        return null;
    }
    static BigDecimal dec(JSONObject o,String key){
        String s=o.optString(key,"");
        return s.isEmpty()?ZERO:new BigDecimal(s);
    }
    static String plain(BigDecimal v){return v.signum()==0?"0":v.stripTrailingZeros().toPlainString();}

    /**
     * Quantity typed by a person. Comma is the Indonesian decimal mark. A dot is
     * accepted unless it could also be a thousands separator ("1.250").
     */
    static BigDecimal quantity(String raw,int scale)throws Exception{
        String s=raw==null?"":raw.trim().replace(" ","").replace("\u00a0","");
        if(s.isEmpty())throw new Exception("Isi jumlah unit.");
        if(!s.matches("[0-9.,]{1,30}")||!s.matches(".*[0-9].*"))throw new Exception("Jumlah unit hanya boleh berisi angka.");
        int comma=s.lastIndexOf(','),dot=s.lastIndexOf('.');
        String n;
        if(comma>=0&&dot>=0){
            char mark=comma>dot?',':'.';char group=mark==','?'.':',';
            if(s.indexOf(mark)!=s.lastIndexOf(mark))throw new Exception("Periksa tanda ribuan dan desimal.");
            String whole=s.substring(0,Math.max(comma,dot));
            if(!whole.matches("[0-9]{1,3}(["+group+"][0-9]{3})+"))throw new Exception("Periksa tanda ribuan dan desimal.");
            n=whole.replace(String.valueOf(group),"")+"."+s.substring(Math.max(comma,dot)+1);
        }else if(comma>=0){
            if(s.indexOf(',')!=comma)throw new Exception("Gunakan satu koma sebagai tanda desimal.");
            n=s.replace(',','.');
        }else if(dot>=0){
            if(s.indexOf('.')!=dot){
                if(!s.matches("[0-9]{1,3}([.][0-9]{3})+"))throw new Exception("Periksa tanda ribuan dan desimal.");
                n=s.replace(".","");
            }else if(s.matches("[1-9][0-9]{0,2}[.][0-9]{3}"))
                throw new Exception("“"+s+"” bisa berarti "+s.replace(".","")+" atau "+s.replace('.',',')+". Tulis dengan koma untuk desimal, tanpa titik untuk ribuan.");
            else n=s;
        }else n=s;
        if(n.startsWith("."))n="0"+n;
        if(n.endsWith("."))n=n.substring(0,n.length()-1);
        BigDecimal v=new BigDecimal(n);
        if(v.signum()<=0)throw new Exception("Jumlah unit harus lebih dari nol.");
        if(v.stripTrailingZeros().scale()>scale)throw new Exception(scale==0?"Jumlah unit harus bilangan bulat.":"Maksimal "+scale+" angka di belakang koma.");
        if(v.precision()-v.scale()>12)throw new Exception("Jumlah unit terlalu besar.");
        return v;
    }
    static String units(BigDecimal v){
        BigDecimal s=v.signum()==0?ZERO:v.stripTrailingZeros();
        String t=s.toPlainString();int dot=t.indexOf('.');
        String whole=dot<0?t:t.substring(0,dot);boolean minus=whole.startsWith("-");if(minus)whole=whole.substring(1);
        StringBuilder out=new StringBuilder(whole);
        for(int i=whole.length()-3;i>0;i-=3)out.insert(i,'.');
        return (minus?"-":"")+out+(dot<0?"":","+t.substring(dot+1));
    }
    /** Rounded only for display. */
    static long rupiah(BigDecimal v){return v.setScale(0,RoundingMode.HALF_UP).longValueExact();}
    static String money(BigDecimal v){long n=rupiah(v);return n<0?"−"+Logic.money(-n):Logic.money(n);}
    static String changePercent(BigDecimal value,BigDecimal cost){
        if(value==null||cost==null||cost.signum()<=0)return "";
        return value.subtract(cost).movePointRight(2).divide(cost,2,RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString().replace('.',',')+"%";
    }
    static String percent(BigDecimal part,long whole){
        if(whole<=0)return "—";
        return units(part.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(whole),1,RoundingMode.HALF_UP))+"%";
    }

    // ----------------------------------------------------------- instruments
    static final class Inst {
        final String id,cls,name,unit,auto;final int scale;
        Inst(String id,String cls,String name,String unit,int scale,String auto){
            this.id=id;this.cls=cls;this.name=name;this.unit=unit;this.scale=scale;this.auto=auto;
        }
    }
    static final Inst BTC=new Inst("btc","crypto","Bitcoin","BTC",8,"btc");
    static final Inst GOLD=new Inst("gold","gold","Emas","g",4,"gold");
    static List<Inst> insts(JSONObject data){
        List<Inst> out=new ArrayList<>();out.add(BTC);out.add(GOLD);
        JSONArray a=rows(root(data),"insts");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.optJSONObject(i);if(o==null)continue;
            String cls=o.optString("cls");
            out.add(new Inst(o.optString("id"),cls,o.optString("name"),o.optString("unit"),o.optInt("scale"),cls.equals("gold")?"gold":""));
        }
        return out;
    }
    static Inst inst(JSONObject data,String id){for(Inst i:insts(data))if(i.id.equals(id))return i;return null;}
    static final String[][] LOCS={{"indodax","INDODAX"},{"wallet","Dompet kripto pribadi"},{"home","Disimpan sendiri"},{"provider","Penyedia tabungan"}};
    static List<String> locs(JSONObject data){
        List<String> out=new ArrayList<>();for(String[] l:LOCS)out.add(l[0]);
        JSONArray a=rows(root(data),"locs");for(int i=0;i<a.length();i++)out.add(a.optJSONObject(i).optString("id"));
        return out;
    }
    static String locName(JSONObject data,String id){
        for(String[] l:LOCS)if(l[0].equals(id))return l[1];
        JSONObject o=byId(rows(root(data),"locs"),id);return o==null?id:o.optString("name");
    }
    static String cleanName(String raw)throws Exception{
        String n=raw==null?"":raw.trim().replaceAll("\\s+"," ");
        if(n.isEmpty()||n.length()>40||FinanceLogic.has(n,"[\\p{Cc}\\p{Cf}|]"))throw new Exception("Gunakan nama 1–40 karakter tanpa tanda |.");
        return n;
    }
    static String newId(String prefix){return "@"+prefix+"-"+UUID.randomUUID().toString().replace("-","");}
    static JSONObject addInst(JSONObject source,String id,String name,String cls,String unit,int scale)throws Exception{
        name=cleanName(name);unit=cleanName(unit);
        for(Inst i:insts(source)){
            if(i.id.equals(id))return source;
            if(i.name.equalsIgnoreCase(name))throw new Exception("Nama aset sudah dipakai.");
        }
        JSONObject d=copy(source);
        rows2(d,"insts").put(FinanceLogic.json("id",id,"name",name,"cls",cls,"unit",cls.equals("gold")?"g":unit,"scale",cls.equals("gold")?4:scale));
        validate(d);return d;
    }
    static JSONObject addLoc(JSONObject source,String id,String name)throws Exception{
        name=cleanName(name);
        for(String l:locs(source)){if(l.equals(id))return source;if(locName(source,l).equalsIgnoreCase(name))throw new Exception("Nama penyimpanan sudah dipakai.");}
        JSONObject d=copy(source);rows2(d,"locs").put(FinanceLogic.json("id",id,"name",name));validate(d);return d;
    }
    private static JSONArray rows2(JSONObject data,String key){
        JSONObject r=attach(data);JSONArray a=r.optJSONArray(key);
        if(a==null){a=new JSONArray();FinanceLogic.put(r,key,a);}
        return a;
    }
    static String key(String inst,String loc){return inst+"|"+loc;}
    /** One valuation basis per position: "auto" (online reference) or "manual". */
    static String basis(JSONObject data,String key){
        Inst i=inst(data,key.substring(0,key.indexOf('|')));
        if(i==null||i.auto.isEmpty())return "manual";
        JSONObject b=root(data).optJSONObject("basis");
        String saved=b==null?"":b.optString(key);
        return saved.isEmpty()?(i==BTC||i==GOLD?"auto":"manual"):saved;
    }
    static JSONObject setBasis(JSONObject source,String key,String value)throws Exception{
        if(!value.equals("auto")&&!value.equals("manual"))throw new Exception("Dasar harga tidak dikenal.");
        JSONObject d=copy(source),r=attach(d),b=r.optJSONObject("basis");
        if(b==null){b=new JSONObject();FinanceLogic.put(r,"basis",b);}
        FinanceLogic.put(b,key,value);validate(d);return d;
    }
    static boolean watched(JSONObject data,String id){
        JSONObject w=root(data).optJSONObject("watch");
        return w==null||!w.has(id)?id.equals("btc")||id.equals("gold"):w.optBoolean(id);
    }
    static JSONObject setWatch(JSONObject source,String id,boolean on){
        JSONObject d=copy(source),r=attach(d),w=r.optJSONObject("watch");
        if(w==null){w=new JSONObject();FinanceLogic.put(r,"watch",w);}
        FinanceLogic.put(w,id,on);return d;
    }

    // ------------------------------------------------------------- positions
    static final class Pos {
        final Inst inst;final String loc,key;
        BigDecimal qty=ZERO,cost=ZERO,realized=ZERO;
        /** False when some units arrived without a known cost. */
        boolean known=true,realizedKnown=true,sold;
        Pos(Inst i,String l){inst=i;loc=l;key=AssetLogic.key(i.id,l);}
        void clearIfEmpty(){if(qty.signum()==0){qty=ZERO;cost=ZERO;known=true;}}
        BigDecimal take(BigDecimal n){
            BigDecimal c=n.compareTo(qty)==0?cost:cost.multiply(n).divide(qty,10,RoundingMode.HALF_EVEN);
            qty=qty.subtract(n);cost=cost.subtract(c);return c;
        }
    }
    static List<JSONObject> ordered(JSONObject data){
        JSONArray a=rows(root(data),"tx");List<JSONObject> out=new ArrayList<>();
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&!o.optBoolean("void"))out.add(o);}
        // Stable sort: rows entered later on the same instant stay later.
        out.sort((x,y)->{
            int d=x.optString("day").compareTo(y.optString("day"));
            return d!=0?d:Instant.parse(x.optString("at")).compareTo(Instant.parse(y.optString("at")));
        });
        return out;
    }
    static void apply(JSONObject data,Map<String,Pos> book,JSONObject t){
        String kind=t.optString("kind");Inst i=inst(data,t.optString("inst"));
        if(i==null)throw new IllegalArgumentException("Aset tidak ditemukan.");
        Pos p=at(book,i,t.optString("loc"));
        BigDecimal q=dec(t,"qty"),gross=BigDecimal.valueOf(t.optLong("gross")),fee=BigDecimal.valueOf(t.optLong("fee"));
        if(kind.equals("open")){
            p.qty=p.qty.add(q);
            if(t.has("cost"))p.cost=p.cost.add(BigDecimal.valueOf(t.optLong("cost")));else p.known=false;
        }else if(kind.equals("buy")){
            p.qty=p.qty.add(q);p.cost=p.cost.add(gross).add(fee);
        }else{
            if(q.compareTo(p.qty)>0)throw new IllegalArgumentException("Unit "+i.name+" di "+locName(data,p.loc)+" tidak cukup pada "+t.optString("day")+". Tersedia "+units(p.qty)+" "+i.unit+".");
            boolean known=p.known;BigDecimal c=p.take(q);
            if(kind.equals("sell")){
                p.realized=p.realized.add(gross.subtract(fee).subtract(c));p.sold=true;
                if(!known)p.realizedKnown=false;
            }else{
                Pos to=at(book,i,t.optString("toLoc"));
                to.qty=to.qty.add(dec(t,"recv"));to.cost=to.cost.add(c);to.known&=known;
            }
            p.clearIfEmpty();
        }
    }
    private static Pos at(Map<String,Pos> book,Inst i,String loc){
        String k=key(i.id,loc);Pos p=book.get(k);if(p==null){p=new Pos(i,loc);book.put(k,p);}return p;
    }
    static Map<String,Pos> book(JSONObject data,String until){
        Map<String,Pos> out=new LinkedHashMap<>();
        for(JSONObject t:ordered(data)){if(until!=null&&t.optString("day").compareTo(until)>0)break;apply(data,out,t);}
        return out;
    }
    static Map<String,Pos> book(JSONObject data){return book(data,null);}
    static BigDecimal qty(Map<String,Pos> b,String key){Pos p=b.get(key);return p==null?ZERO:p.qty;}

    // ---------------------------------------------------- goals, allocations
    static String cash(String account){return "kas|"+account;}
    static String unit(String posKey){return "unit|"+posKey;}
    static JSONObject wedding(){return FinanceLogic.json("id",WEDDING,"name","Nikah","every","month","day",1);}
    static List<JSONObject> goals(JSONObject data){
        List<JSONObject> out=new ArrayList<>();JSONArray a=rows(root(data),"goals");
        if(byId(a,WEDDING)==null)out.add(fill(data,wedding()));
        for(int i=0;i<a.length();i++)out.add(fill(data,copy(a.optJSONObject(i))));
        return out;
    }
    static JSONObject goal(JSONObject data,String id){for(JSONObject g:goals(data))if(g.optString("id").equals(id))return g;return null;}
    static JSONObject mainGoal(JSONObject data){
        JSONObject g=goal(data,root(data).optString("main",WEDDING));
        return g==null||g.optBoolean("closed")?goal(data,WEDDING):g;
    }
    // The wedding target keeps living in the pre-1.9 fields so both screens agree.
    private static JSONObject fill(JSONObject data,JSONObject g){
        if(WEDDING.equals(g.optString("id"))){
            FinanceLogic.put(g,"target",data.optLong("weddingTarget"));FinanceLogic.put(g,"date",data.optString("weddingDate","2027-12-31"));
        }
        return g;
    }
    static JSONObject saveGoal(JSONObject source,JSONObject goal)throws Exception{
        JSONObject d=copy(source),g=copy(goal);JSONArray a=rows2(d,"goals");String id=g.getString("id");
        FinanceLogic.put(g,"name",cleanName(g.optString("name")));
        for(JSONObject other:goals(source))if(!other.optString("id").equals(id)&&other.optString("name").equalsIgnoreCase(g.optString("name")))
            throw new Exception("Nama tujuan sudah dipakai.");
        if(WEDDING.equals(id)){
            FinanceLogic.put(d,"weddingTarget",g.optLong("target"));FinanceLogic.put(d,"weddingDate",g.optString("date"));
            g.remove("target");g.remove("date");
        }
        boolean found=false;
        for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id"))){a.put(i,g);found=true;}
        if(!found)a.put(g);
        if(g.optBoolean("closed")){
            for(BigDecimal v:reserved(d,id).values())if(v.signum()!=0)throw new Exception("Lepas cadangan tujuan ini dahulu.");
            if(WEDDING.equals(id))throw new Exception("Tujuan nikah tidak bisa ditutup.");
        }
        validate(d);return d;
    }
    static JSONObject setMain(JSONObject source,String id)throws Exception{
        if(goal(source,id)==null)throw new Exception("Tujuan tidak ditemukan.");
        JSONObject d=copy(source);FinanceLogic.put(attach(d),"main",id);return d;
    }
    static JSONObject setBlocked(JSONObject source,long amount)throws Exception{
        if(amount<0||amount>FinanceLogic.MAX)throw new Exception("Nominal tidak valid.");
        JSONObject d=copy(source);FinanceLogic.put(attach(d),"blocked",amount);return d;
    }
    /** Reserved per source for one goal, or for every goal when id is null. */
    static Map<String,BigDecimal> reserved(JSONObject data,String goal){
        Map<String,BigDecimal> out=new LinkedHashMap<>();JSONArray a=rows(root(data),"allocs");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.optJSONObject(i);
            if(goal==null||goal.equals(o.optString("goal")))out.merge(o.optString("src"),dec(o,"delta"),BigDecimal::add);
        }
        out.values().removeIf(v->v.signum()==0);
        return out;
    }
    static BigDecimal reservedAt(JSONObject data,String src){return reserved(data,null).getOrDefault(src,ZERO);}
    static BigDecimal held(JSONObject data,String src){
        String k=src.substring(src.indexOf('|')+1);
        return src.startsWith("kas|")?BigDecimal.valueOf(FinanceLogic.wallets(data).getOrDefault(k,0L)):qty(book(data),k);
    }
    static BigDecimal free(JSONObject data,String src){return held(data,src).subtract(reservedAt(data,src));}
    static String srcName(JSONObject data,String src){
        String k=src.substring(src.indexOf('|')+1);
        if(src.startsWith("kas|"))return FinanceLogic.Catalog.label(data,"account",k);
        int bar=k.indexOf('|');Inst i=inst(data,k.substring(0,bar));
        return (i==null?k.substring(0,bar):i.name)+" · "+locName(data,k.substring(bar+1));
    }
    static String amount(JSONObject data,String src,BigDecimal v){
        if(src.startsWith("kas|"))return money(v);
        String k=src.substring(5);Inst i=inst(data,k.substring(0,k.indexOf('|')));
        return units(v)+" "+(i==null?"unit":i.unit);
    }
    private static void entry(JSONObject data,String id,String goal,String src,BigDecimal delta,Instant now,String why){
        rows2(data,"allocs").put(FinanceLogic.json("id",id,"goal",goal,"src",src,"delta",plain(delta),"at",now.toString(),"day",wib(now).toString(),"why",why));
    }
    /** Reserve (positive) or release (negative). Never touches wallet rows. */
    static JSONObject reserve(JSONObject source,String id,String goal,String src,BigDecimal delta,Instant now)throws Exception{
        if(byId(rows(root(source),"allocs"),id)!=null)return source;
        if(goal(source,goal)==null)throw new Exception("Tujuan tidak ditemukan.");
        if(delta.signum()==0)throw new Exception("Isi jumlah lebih dari nol.");
        if(delta.signum()>0){
            BigDecimal room=free(source,src);
            if(delta.compareTo(room)>0)throw new Exception("Yang bebas di "+srcName(source,src)+" hanya "+amount(source,src,room.max(ZERO))+".");
        }else{
            BigDecimal have=reserved(source,goal).getOrDefault(src,ZERO);
            if(delta.negate().compareTo(have)>0)throw new Exception("Cadangan tujuan ini di "+srcName(source,src)+" hanya "+amount(source,src,have)+".");
        }
        JSONObject d=copy(source);entry(d,id,goal,src,delta,now,delta.signum()>0?TODAY_KIND:"lepas");validate(d);return d;
    }
    static JSONObject reallocate(JSONObject source,String id,String from,String to,String src,BigDecimal n,Instant now)throws Exception{
        if(byId(rows(root(source),"allocs"),id+"-a")!=null)return source;
        if(from.equals(to)||goal(source,to)==null)throw new Exception("Pilih tujuan lain.");
        BigDecimal have=reserved(source,from).getOrDefault(src,ZERO);
        if(n.signum()<=0||n.compareTo(have)>0)throw new Exception("Cadangan yang bisa dipindah "+amount(source,src,have)+".");
        JSONObject d=copy(source);
        entry(d,id+"-a",from,src,n.negate(),now,"pindah tujuan");entry(d,id+"-b",to,src,n,now,"pindah tujuan");
        validate(d);return d;
    }
    /** Sources where past spending left less than what was reserved. */
    static Map<String,BigDecimal> shortages(JSONObject data){
        Map<String,BigDecimal> out=new LinkedHashMap<>();Map<String,Long> w=FinanceLogic.wallets(data);Map<String,Pos> b=book(data);
        for(Map.Entry<String,BigDecimal> e:reserved(data,null).entrySet()){
            String k=e.getKey().substring(e.getKey().indexOf('|')+1);
            BigDecimal have=e.getKey().startsWith("kas|")?BigDecimal.valueOf(w.getOrDefault(k,0L)):qty(b,k);
            if(e.getValue().compareTo(have)>0)out.put(e.getKey(),e.getValue().subtract(have));
        }
        return out;
    }
    // Largest reservation first, so the message and the result are predictable.
    private static Map<String,BigDecimal> holders(JSONObject data,String src,BigDecimal need){
        List<Map.Entry<String,BigDecimal>> all=new ArrayList<>();
        for(JSONObject g:goals(data)){
            BigDecimal v=reserved(data,g.optString("id")).getOrDefault(src,ZERO);
            if(v.signum()>0)all.add(new AbstractMap.SimpleEntry<>(g.optString("id"),v));
        }
        all.sort((x,y)->y.getValue().compareTo(x.getValue()));
        Map<String,BigDecimal> out=new LinkedHashMap<>();
        for(Map.Entry<String,BigDecimal> e:all){
            if(need.signum()<=0)break;
            BigDecimal n=e.getValue().min(need);out.put(e.getKey(),n);need=need.subtract(n);
        }
        return out;
    }

    // -------------------------------------------------------- record, cancel
    static final class Options {
        /** Agreed to release reservations; keep = reserve what was received for the same goals. */
        boolean release,keep;
        /** Existing wallet expense that already recorded this payment. */
        String link="";
        /** Notification draft that this transaction settles. */
        String draft="";
    }
    static long cashAmount(JSONObject t){
        String k=t.optString("kind");long g=t.optLong("gross"),f=t.optLong("fee");
        return k.equals("buy")?g+f:k.equals("sell")?g-f:k.equals("move")?f:0;
    }
    static JSONObject cashRow(JSONObject data,String assetId){
        JSONArray a=data.optJSONArray("transactions");
        for(int i=0;a!=null&&i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&assetId.equals(o.optString("asset")))return o;}
        return null;
    }
    private static void removeCash(JSONObject data,String assetId)throws Exception{
        JSONArray a=data.getJSONArray("transactions"),out=new JSONArray();
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);
            if(!assetId.equals(o.optString("asset"))){out.put(o);continue;}
            JSONObject prior=o.optJSONObject("prior");
            // A linked bank row is real evidence. Cancelling the asset gives it back.
            if(prior!=null){o.put("type",prior.getString("type")).put("category",prior.getString("category"));o.remove("prior");o.remove("asset");out.put(o);}
        }
        data.put("transactions",out);
    }
    /** Expenses that may be the same payment: same wallet and amount, at most one day apart. */
    static List<JSONObject> matches(JSONObject data,String account,long amount,String day){
        List<JSONObject> out=new ArrayList<>();JSONArray a=data.optJSONArray("transactions");LocalDate d=LocalDate.parse(day);
        for(int i=0;a!=null&&i<a.length();i++){
            JSONObject o=a.optJSONObject(i);
            if(o==null||!"expense".equals(o.optString("type"))||o.has("asset")||o.optLong("amount")!=amount||!FinanceLogic.account(o).equals(account))continue;
            if(Math.abs(LocalDate.parse(o.optString("date")).toEpochDay()-d.toEpochDay())<=1)out.add(o);
        }
        return out;
    }
    /** Add a new row, or replace the row with the same id when editing. Returns new data. */
    static JSONObject record(JSONObject source,JSONObject row,boolean edit,Options opt,Instant now)throws Exception{
        JSONObject t=copy(row);String id=t.getString("id"),kind=t.getString("kind");
        JSONArray before=rows(root(source),"tx");JSONObject old=byId(before,id);
        if(old!=null&&!edit)return source; // The same tap, or a replay after the process was killed.
        if(edit&&(old==null||old.optBoolean("void")))throw new Exception("Transaksi sudah tidak tersedia.");
        String proof=t.optString("proof");
        if(!proof.isEmpty())for(int i=0;i<before.length();i++){
            JSONObject o=before.getJSONObject(i);
            if(!o.optBoolean("void")&&!id.equals(o.optString("id"))&&proof.equals(o.optString("proof")))throw new Exception("Bukti ini sudah pernah dicatat.");
        }
        checkRow(source,t);
        if(LocalDate.parse(t.getString("day")).isAfter(wib(now)))throw new Exception("Tanggal transaksi tidak boleh di masa depan.");
        JSONObject d=copy(source);String account=t.optString("account");long amount=cashAmount(t);
        JSONArray tx=rows2(d,"tx");
        if(edit){
            for(int i=0;i<tx.length();i++)if(id.equals(tx.getJSONObject(i).optString("id")))tx.put(i,t.put("edited",now.toString()));
        }else tx.put(t);
        JSONObject wallet=cashRow(d,id);
        if(wallet!=null&&wallet.has("prior")){
            if(wallet.optLong("amount")!=amount||!FinanceLogic.account(wallet).equals(account)||!kind.equals("buy"))
                throw new Exception("Transaksi dompet yang terhubung bernilai "+Logic.money(wallet.optLong("amount"))+". Samakan nominal dan dompet, atau batalkan lalu catat ulang.");
        }else{
            removeCash(d,id);
            if(!opt.link.isEmpty())link(d,opt.link,t,amount);
            else if(!kind.equals("open")&&(amount>0||!kind.equals("move"))){
                if(amount<=0)throw new Exception("Penerimaan setelah biaya harus lebih dari nol.");
                if(!FinanceLogic.Catalog.known(d,"account",account)||FinanceLogic.UNKNOWN.equals(account))throw new Exception("Pilih dompet untuk transaksi ini.");
                JSONObject cash=FinanceLogic.json("id",id+"-kas","type",kind.equals("buy")?BUY:kind.equals("sell")?SELL:FEE,"amount",amount,"date",t.getString("day"),
                    "note",(kind.equals("buy")?"Beli ":kind.equals("sell")?"Jual ":"Biaya pindah ")+inst(d,t.getString("inst")).name,"category","Tabungan","account",account,
                    "dest",FinanceLogic.UNKNOWN,"channel","Manual","source","Aset","originId",opt.draft,"asset",id);
                if(!opt.draft.isEmpty())cash.put("parser",2).put("prior",FinanceLogic.json("type","expense","category","Umum"));
                if(!opt.draft.isEmpty()&&!kind.equals("buy"))throw new Exception("Usulan notifikasi hanya bisa dihubungkan ke pembelian.");
                d.getJSONArray("transactions").put(cash);
            }
        }
        book(d); // Rejects overselling, including rows that were edited in the past.
        if(kind.equals("move")&&!edit)follow(d,t,now);
        Map<String,BigDecimal> cashGoals=settleCash(source,d,id,opt,now,!edit);
        Map<String,BigDecimal> unitGoals=settleUnits(d,id,opt,now);
        if(opt.keep&&!edit)keep(d,t,id,cashGoals,unitGoals,amount,now);
        guard(source,d,account,old==null?"":old.optString("account"));
        validate(d);return d;
    }
    private static void link(JSONObject d,String linkId,JSONObject t,long amount)throws Exception{
        JSONObject o=byId(d.getJSONArray("transactions"),linkId);
        if(o==null||!"expense".equals(o.optString("type"))||o.has("asset"))throw new Exception("Transaksi dompet sudah berubah. Pilih ulang.");
        if(!"buy".equals(t.optString("kind"))||o.optLong("amount")!=amount||!FinanceLogic.account(o).equals(t.optString("account")))
            throw new Exception("Nominal, dompet atau waktu tidak cocok dengan transaksi tersebut.");
        if(Math.abs(LocalDate.parse(o.getString("date")).toEpochDay()-LocalDate.parse(t.getString("day")).toEpochDay())>1)
            throw new Exception("Tanggal terlalu jauh dari transaksi dompet.");
        o.put("prior",FinanceLogic.json("type","expense","category",o.optString("category","Umum"))).put("type",BUY).put("category","Tabungan").put("asset",t.getString("id"));
    }
    // A reservation follows its units to the new storage.
    private static void follow(JSONObject d,JSONObject t,Instant now){
        String from=unit(key(t.optString("inst"),t.optString("loc"))),to=unit(key(t.optString("inst"),t.optString("toLoc")));
        BigDecimal over=reservedAt(d,from).subtract(held(d,from));
        if(over.signum()<=0)return;
        BigDecimal room=dec(t,"recv");int n=0;
        for(Map.Entry<String,BigDecimal> e:holders(d,from,over).entrySet()){
            BigDecimal moved=e.getValue().min(room);room=room.subtract(moved);
            entry(d,t.optString("id")+"-p"+n,e.getKey(),from,e.getValue().negate(),now,"pindah penyimpanan");
            if(moved.signum()>0)entry(d,t.optString("id")+"-q"+n,e.getKey(),to,moved,now,"pindah penyimpanan");
            n++;
        }
    }
    private static Map<String,BigDecimal> settleCash(JSONObject source,JSONObject d,String id,Options opt,Instant now,boolean strict)throws Exception{
        Map<String,Long> was=FinanceLogic.wallets(source),is=FinanceLogic.wallets(d);Map<String,BigDecimal> out=new LinkedHashMap<>();
        for(String a:is.keySet()){
            long drop=was.getOrDefault(a,0L)-is.get(a);if(drop<=0)continue;
            if(strict&&is.get(a)<0)throw new Exception("Saldo "+FinanceLogic.Catalog.label(d,"account",a)+" tidak cukup. Tersedia "+Logic.money(Math.max(0,was.get(a)))+".");
            BigDecimal need=reservedAt(d,cash(a)).subtract(BigDecimal.valueOf(Math.max(0,is.get(a)))).min(BigDecimal.valueOf(drop));
            if(need.signum()<=0)continue;
            Map<String,BigDecimal> plan=holders(d,cash(a),need);
            if(!opt.release)throw new NeedRelease(describe(d,cash(a),plan));
            int n=0;for(Map.Entry<String,BigDecimal> e:plan.entrySet()){entry(d,id+"-c"+now.toEpochMilli()+n++,e.getKey(),cash(a),e.getValue().negate(),now,"dipakai transaksi aset");out.merge(e.getKey(),e.getValue(),BigDecimal::add);}
        }
        return out;
    }
    private static Map<String,BigDecimal> settleUnits(JSONObject d,String id,Options opt,Instant now)throws Exception{
        Map<String,BigDecimal> out=new LinkedHashMap<>();
        for(Map.Entry<String,BigDecimal> s:shortages(d).entrySet()){
            if(!s.getKey().startsWith("unit|"))continue;
            Map<String,BigDecimal> plan=holders(d,s.getKey(),s.getValue());
            if(!opt.release)throw new NeedRelease(describe(d,s.getKey(),plan));
            int n=0;for(Map.Entry<String,BigDecimal> e:plan.entrySet()){entry(d,id+"-u"+now.toEpochMilli()+n++,e.getKey(),s.getKey(),e.getValue().negate(),now,"dipakai transaksi aset");out.merge(e.getKey(),e.getValue(),BigDecimal::add);}
        }
        return out;
    }
    private static String describe(JSONObject d,String src,Map<String,BigDecimal> plan){
        StringBuilder s=new StringBuilder("Sebagian "+srcName(d,src)+" sudah dicadangkan. Yang perlu dilepas:");
        for(Map.Entry<String,BigDecimal> e:plan.entrySet())s.append("\n• ").append(goal(d,e.getKey()).optString("name")).append(" ").append(amount(d,src,e.getValue()));
        return s.toString();
    }
    // Keep the purpose: money spent becomes reserved units, units sold become reserved cash.
    private static void keep(JSONObject d,JSONObject t,String id,Map<String,BigDecimal> cashGoals,Map<String,BigDecimal> unitGoals,long amount,Instant now){
        boolean buy=t.optString("kind").equals("buy");
        Map<String,BigDecimal> from=buy?cashGoals:unitGoals;if(from.isEmpty()||t.optString("kind").equals("move"))return;
        BigDecimal paid=buy?BigDecimal.valueOf(amount):dec(t,"qty"),got=buy?dec(t,"qty"):BigDecimal.valueOf(amount);
        String src=buy?unit(key(t.optString("inst"),t.optString("loc"))):cash(t.optString("account"));
        int scale=buy?inst(d,t.optString("inst")).scale:0,n=0;
        for(Map.Entry<String,BigDecimal> e:from.entrySet()){
            BigDecimal share=got.multiply(e.getValue()).divide(paid,scale,RoundingMode.DOWN).min(free(d,src).max(ZERO));
            if(share.signum()>0)entry(d,id+"-k"+n++,e.getKey(),src,share,now,"pindah bentuk");
        }
    }
    static JSONObject cancel(JSONObject source,String id,Options opt,Instant now)throws Exception{
        JSONObject d=copy(source),t=byId(rows2(d,"tx"),id);
        if(t==null)throw new Exception("Transaksi sudah tidak tersedia.");
        if(t.optBoolean("void"))return source;
        t.put("void",true).put("voided",now.toString());removeCash(d,id);
        book(d);
        settleCash(source,d,id,opt,now,false);settleUnits(d,id,opt,now);
        guard(source,d,t.optString("account"),"");validate(d);return d;
    }
    /** No asset operation may change an unrelated wallet, row or journal. */
    private static void guard(JSONObject before,JSONObject after,String a,String b){
        Map<String,Long> x=FinanceLogic.wallets(before),y=FinanceLogic.wallets(after);
        for(String k:x.keySet())if(!k.equals(a)&&!k.equals(b)&&!x.get(k).equals(y.get(k)))throw new IllegalStateException("Saldo dompet lain ikut berubah. Operasi dibatalkan.");
        int diff=after.optJSONArray("transactions").length()-before.optJSONArray("transactions").length();
        if(diff < -1||diff>1)throw new IllegalStateException("Jumlah transaksi tidak cocok. Operasi dibatalkan.");
    }

    // ------------------------------------------------------------ validation
    static void checkRow(JSONObject data,JSONObject t)throws Exception{
        String kind=t.getString("kind");Inst i=inst(data,t.getString("inst"));
        if(t.getString("id").isEmpty()||t.getString("id").length()>100||!kind.matches("open|buy|sell|move"))throw new Exception("Transaksi aset tidak valid.");
        if(i==null)throw new Exception("Aset tidak ditemukan.");
        if(!locs(data).contains(t.getString("loc")))throw new Exception("Pilih tempat penyimpanan.");
        positive(t,"qty",i.scale);
        for(String k:new String[]{"gross","fee","cost"})if(t.has(k)){long n=t.getLong(k);if(n<0||n>FinanceLogic.MAX)throw new Exception("Nominal tidak valid.");}
        if((kind.equals("buy")||kind.equals("sell"))&&t.getLong("gross")<=0)throw new Exception("Isi nilai transaksi dalam rupiah.");
        if(kind.equals("move")){
            positive(t,"recv",i.scale);
            if(!locs(data).contains(t.getString("toLoc"))||t.getString("toLoc").equals(t.getString("loc")))throw new Exception("Pilih penyimpanan tujuan yang berbeda.");
            if(dec(t,"recv").compareTo(dec(t,"qty"))>0)throw new Exception("Unit diterima tidak boleh melebihi unit dikirim.");
        }
        LocalDate.parse(t.getString("day"));
        if(!wib(Instant.parse(t.getString("at"))).toString().equals(t.getString("day")))throw new Exception("Tanggal dan waktu transaksi tidak sama.");
        if(t.optString("note").length()>200)throw new Exception("Catatan maksimal 200 karakter.");
    }
    private static void positive(JSONObject t,String key,int scale)throws Exception{
        BigDecimal q;try{q=new BigDecimal(t.getString(key));}catch(NumberFormatException e){throw new Exception("Jumlah unit tidak valid.");}
        if(q.signum()<=0||q.stripTrailingZeros().scale()>scale||q.precision()-q.scale()>12)throw new Exception("Jumlah unit tidak valid.");
    }
    static boolean cashType(String type){return BUY.equals(type)||SELL.equals(type)||FEE.equals(type);}
    static void validate(JSONObject data)throws Exception{
        JSONArray cash=data.getJSONArray("transactions");Set<String> linked=new HashSet<>();
        JSONObject r=data.optJSONObject(ROOT);JSONArray tx=r==null?new JSONArray():rows(r,"tx");
        for(int i=0;i<cash.length();i++){
            JSONObject o=cash.getJSONObject(i);String type=o.optString("type");
            if(!cashType(type)){if(o.has("asset"))throw new Exception("Kaitan aset tidak valid.");continue;}
            JSONObject t=byId(tx,o.optString("asset"));
            if(t==null||t.optBoolean("void")||!linked.add(t.getString("id"))||cashAmount(t)!=o.getLong("amount")||!t.optString("account").equals(FinanceLogic.account(o))
                ||!type.equals(t.getString("kind").equals("buy")?BUY:t.getString("kind").equals("sell")?SELL:FEE))throw new Exception("Kaitan transaksi aset dan dompet tidak cocok.");
            JSONObject prior=o.optJSONObject("prior");
            if(prior!=null&&(!"expense".equals(prior.getString("type"))||prior.getString("category").isEmpty()))throw new Exception("Kaitan transaksi tidak valid.");
        }
        if(r==null)return;
        if(r.getInt("v")!=1)throw new Exception("Versi data aset tidak didukung.");
        for(String k:new String[]{"tx","allocs","goals","insts","locs"})if(r.getJSONArray(k).length()>LIMIT)throw new Exception("Data aset terlalu besar.");
        Set<String> ids=new HashSet<>();JSONArray a=r.getJSONArray("insts");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);int scale=o.getInt("scale");
            if(!o.getString("id").matches("@inst-[a-f0-9]{32}")||!ids.add(o.getString("id"))||!cleanName(o.getString("name")).equals(o.getString("name"))
                ||!o.getString("cls").matches("gold|crypto|stock|fund|other")||scale<0||scale>8||!cleanName(o.getString("unit")).equals(o.getString("unit")))throw new Exception("Aset tidak valid.");
        }
        a=r.getJSONArray("locs");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);
            if(!o.getString("id").matches("@loc-[a-f0-9]{32}")||!ids.add(o.getString("id"))||!cleanName(o.getString("name")).equals(o.getString("name")))throw new Exception("Penyimpanan tidak valid.");
        }
        ids.clear();
        for(int i=0;i<tx.length();i++){
            JSONObject t=tx.getJSONObject(i);checkRow(data,t);
            if(!ids.add(t.getString("id")))throw new Exception("ID transaksi aset ganda.");
            if(t.has("void")&&!t.getBoolean("void"))throw new Exception("Status pembatalan tidak valid.");
            if(!t.optBoolean("void")&&cashAmount(t)>0&&!linked.contains(t.getString("id")))throw new Exception("Transaksi aset tidak punya catatan dompet.");
        }
        book(data);
        a=r.getJSONArray("goals");ids.clear();
        for(int i=0;i<a.length();i++){
            JSONObject g=fill(data,copy(a.getJSONObject(i)));
            if(!g.getString("id").matches("wedding|@goal-[a-f0-9]{32}")||!ids.add(g.getString("id"))||!cleanName(g.getString("name")).equals(g.getString("name")))throw new Exception("Tujuan tidak valid.");
            long n=g.getLong("target");int day=g.getInt("day");LocalDate.parse(g.getString("date"));if(g.has("alt"))LocalDate.parse(g.getString("alt"));
            if(n<0||n>FinanceLogic.MAX||!g.getString("every").matches("month|week")||day<1||day>(g.getString("every").equals("week")?7:31))throw new Exception("Target atau jadwal tujuan tidak valid.");
        }
        ids.add(WEDDING);Set<String> seen=new HashSet<>();a=r.getJSONArray("allocs");
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);String src=o.getString("src");
            if(!seen.add(o.getString("id"))||!ids.contains(o.getString("goal"))||!src.matches("kas\\|[^|]+|unit\\|[^|]+\\|[^|]+"))throw new Exception("Alokasi tidak valid.");
            BigDecimal delta;try{delta=new BigDecimal(o.getString("delta"));}catch(NumberFormatException e){throw new Exception("Alokasi tidak valid.");}
            if(delta.signum()==0||delta.precision()-delta.scale()>13||(src.startsWith("kas|")&&delta.stripTrailingZeros().scale()>0))throw new Exception("Alokasi tidak valid.");
            Instant.parse(o.getString("at"));LocalDate.parse(o.getString("day"));o.getString("why");
        }
        for(String g:ids)for(BigDecimal v:reserved(data,g).values())if(v.signum()<0)throw new Exception("Cadangan tujuan negatif.");
        long blocked=r.optLong("blocked");if(blocked<0||blocked>FinanceLogic.MAX)throw new Exception("Nominal tagihan tidak valid.");
        JSONObject b=r.optJSONObject("basis");if(b!=null)for(Iterator<String> it=b.keys();it.hasNext();)if(!b.getString(it.next()).matches("auto|manual"))throw new Exception("Dasar harga tidak valid.");
    }

    // --------------------------------------------------------------- summary
    static final class Summary {
        long cash,reservedCash,free;BigDecimal value=ZERO;int unpriced;
        final List<Pos> positions=new ArrayList<>();final Map<String,BigDecimal> values=new LinkedHashMap<>();
        BigDecimal total(){return value.add(BigDecimal.valueOf(cash));}
        String label(){return unpriced==0?"Total aset tercatat":"Subtotal · "+unpriced+" aset belum dinilai";}
    }
    static Summary summary(JSONObject data,JSONObject prices){
        Summary s=new Summary();long[] t=Logic.totals(data.optLong("opening"),data.optJSONArray("transactions"),"");
        s.cash=t[0]+t[1];BigDecimal kas=ZERO;
        for(Map.Entry<String,BigDecimal> e:reserved(data,null).entrySet())if(e.getKey().startsWith("kas|"))kas=kas.add(e.getValue());
        s.reservedCash=t[1]+kas.longValueExact();
        s.free=s.cash-s.reservedCash-root(data).optLong("blocked");
        for(Pos p:book(data).values()){
            if(p.qty.signum()==0)continue;
            s.positions.add(p);PriceLogic.Quote q=PriceLogic.latest(prices,p.inst,basis(data,p.key));
            if(q==null){s.unpriced++;continue;}
            BigDecimal v=q.idr.multiply(p.qty);s.values.put(p.key,v);s.value=s.value.add(v);
        }
        return s;
    }
    static final class Plan {
        long target,cash;BigDecimal estimate=ZERO;int unpriced,left;boolean overdue,deposited;
        LocalDate date;
        BigDecimal withUnits(){return estimate.add(BigDecimal.valueOf(cash));}
        long shortCash(){return Math.max(0,target-cash);}
        long shortAll(){return Math.max(0,BigDecimal.valueOf(target).subtract(withUnits()).setScale(0,RoundingMode.CEILING).longValue());}
        long each(long missing){return left<=0?0:(missing+left-1)/left;}
    }
    static Plan plan(JSONObject data,JSONObject prices,JSONObject goal,LocalDate deadline,LocalDate today){
        Plan p=new Plan();String id=goal.optString("id");p.target=goal.optLong("target");p.date=deadline;
        if(WEDDING.equals(id))p.cash=Logic.totals(0,data.optJSONArray("transactions"),"")[1];
        for(Map.Entry<String,BigDecimal> e:reserved(data,id).entrySet()){
            if(e.getKey().startsWith("kas|")){p.cash+=e.getValue().longValueExact();continue;}
            String k=e.getKey().substring(5);Inst i=inst(data,k.substring(0,k.indexOf('|')));
            PriceLogic.Quote q=i==null?null:PriceLogic.latest(prices,i,basis(data,k));
            if(q==null)p.unpriced++;else p.estimate=p.estimate.add(q.idr.multiply(e.getValue()));
        }
        p.deposited=deposited(data,id,goal.optString("every"),today);
        p.overdue=deadline.isBefore(today);
        p.left=p.overdue?0:schedule(goal.optString("every"),goal.optInt("day",1),today,deadline,p.deposited);
        return p;
    }
    private static LocalDate period(String every,LocalDate d){return "week".equals(every)?d.with(DayOfWeek.MONDAY):d.withDayOfMonth(1);}
    static boolean deposited(JSONObject data,String goal,String every,LocalDate today){
        LocalDate start=period(every,today);
        if(WEDDING.equals(goal)){
            JSONArray a=data.optJSONArray("transactions");
            for(int i=0;a!=null&&i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&"save".equals(o.optString("type"))&&within(o.optString("date"),start,today))return true;}
        }
        JSONArray a=rows(root(data),"allocs");
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(goal.equals(o.optString("goal"))&&TODAY_KIND.equals(o.optString("why"))&&within(o.optString("day"),start,today))return true;}
        return false;
    }
    private static boolean within(String day,LocalDate lo,LocalDate hi){return day.compareTo(lo.toString())>=0&&day.compareTo(hi.toString())<=0;}
    /** Real deposit dates from this period to the deadline. A late one this period still counts until it is paid. */
    static int schedule(String every,int day,LocalDate today,LocalDate deadline,boolean paid){
        int n=0;boolean week="week".equals(every);
        for(LocalDate s=period(every,today);!s.isAfter(deadline);s=week?s.plusWeeks(1):s.plusMonths(1)){
            LocalDate due=week?s.plusDays(day-1):s.withDayOfMonth(Math.min(day,s.lengthOfMonth()));
            boolean current=s.equals(period(every,today));
            if(current?!paid:!due.isAfter(deadline))n++;
        }
        return n;
    }

    // --------------------------------------------------- history and results
    static final class Point {
        final String day;final BigDecimal value;final boolean estimated,temporary;
        Point(String d,BigDecimal v,boolean e,boolean t){day=d;value=v;estimated=e;temporary=t;}
    }
    /** One point per WIB day that has a price. Days without a price stay missing, never zero. */
    static List<Point> history(JSONObject data,JSONObject prices,String key,LocalDate from,LocalDate today){
        List<Point> out=new ArrayList<>();List<JSONObject> rows=ordered(data);Map<String,Pos> b=new LinkedHashMap<>();int n=0;
        Inst inst=inst(data,key.substring(0,key.indexOf('|')));String basis=basis(data,key);
        LocalDate first=null;
        for(JSONObject t:rows)if(key.equals(key(t.optString("inst"),t.optString("loc")))||key.equals(key(t.optString("inst"),t.optString("toLoc")))){first=LocalDate.parse(t.optString("day"));break;}
        if(first==null)return out;
        for(LocalDate d=first;!d.isAfter(today);d=d.plusDays(1)){
            while(n<rows.size()&&rows.get(n).optString("day").compareTo(d.toString())<=0)apply(data,b,rows.get(n++));
            if(from!=null&&d.isBefore(from))continue;
            BigDecimal q=qty(b,key);if(q.signum()==0)continue;
            PriceLogic.Quote p=PriceLogic.on(prices,inst,basis,d);if(p==null)continue;
            out.add(new Point(d.toString(),p.idr.multiply(q),p.copied,d.equals(today)));
        }
        return out;
    }
    static final class Result {
        String start,end;BigDecimal change,deposits,gain,fees;boolean openings;
    }
    private static BigDecimal valueOn(JSONObject data,JSONObject prices,LocalDate day){
        BigDecimal sum=ZERO;
        for(Pos p:book(data,day.toString()).values()){
            if(p.qty.signum()==0)continue;
            PriceLogic.Quote q=PriceLogic.on(prices,p.inst,basis(data,p.key),day);if(q==null)return null;
            sum=sum.add(q.idr.multiply(p.qty));
        }
        return sum;
    }
    /**
     * Gain = end − start − deposits + withdrawals, on one boundary: every asset together.
     * Returns null when either side cannot be valued or an opening balance sits inside the period.
     */
    static Result result(JSONObject data,JSONObject prices,LocalDate start,LocalDate end){
        BigDecimal a=valueOn(data,prices,start),b=valueOn(data,prices,end);if(a==null||b==null)return null;
        BigDecimal in=ZERO,fees=ZERO;boolean any=false;
        for(JSONObject t:ordered(data)){
            String day=t.optString("day");if(day.compareTo(start.toString())<=0||day.compareTo(end.toString())>0)continue;
            String k=t.optString("kind");if(k.equals("open"))return null;
            any=true;fees=fees.add(BigDecimal.valueOf(t.optLong("fee")));
            BigDecimal cash=BigDecimal.valueOf(cashAmount(t));in=k.equals("sell")?in.subtract(cash):in.add(cash);
        }
        if(!any&&a.signum()==0)return null;
        Result r=new Result();r.start=start.toString();r.end=end.toString();r.change=b.subtract(a);r.deposits=in;r.gain=r.change.subtract(in);r.fees=fees;return r;
    }
    /** Longest complete period inside the last n days. */
    static Result recent(JSONObject data,JSONObject prices,LocalDate today,int days){
        if(rows(root(data),"tx").length()==0)return null;
        for(LocalDate s=today.minusDays(days);s.isBefore(today);s=s.plusDays(1)){Result r=result(data,prices,s,today);if(r!=null)return r;}
        return null;
    }

    // ------------------------------------------------------------ paste proof
    /** Reads one executed order. Uncertain numbers are left out instead of guessed. */
    static JSONObject proof(String raw){
        if(raw==null||raw.length()>4000)return null;
        String s=FinanceLogic.normalize(raw);
        if(s.isEmpty()||FinanceLogic.rejected(s))return null;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?<![\\p{L}\\d.,])(\\d+(?:[.,]\\d+)*)\\s*(btc|gram|gr|g)\\b").matcher(s);
        Set<String> found=new LinkedHashSet<>();String unit="";
        while(m.find()){found.add(m.group(1));unit=m.group(2);}
        JSONObject out=new JSONObject();
        FinanceLogic.put(out,"kind",FinanceLogic.has(s,"\\b(jual|sell|penjualan)\\b")&&!FinanceLogic.has(s,"\\b(beli|buy|pembelian)\\b")?"sell":"buy");
        if(!unit.isEmpty())FinanceLogic.put(out,"inst",unit.equals("btc")?"btc":"gold");
        if(found.size()==1)FinanceLogic.put(out,"qtyText",found.iterator().next());
        long fee=labelled(s,"(?:biaya(?: transaksi| layanan| admin)?|fee)"),gross=labelled(s,"(?:nilai(?: transaksi| pembelian| penjualan)?|subtotal|jumlah pembelian)"),total=labelled(s,"(?:total(?: bayar| pembayaran| dibayar)?)");
        if(gross==0&&total>0)gross=total-fee;
        if(gross>0)FinanceLogic.put(out,"gross",gross);
        if(fee>0)FinanceLogic.put(out,"fee",fee);
        if(!out.has("qtyText")&&gross==0)return null;
        FinanceLogic.put(out,"proof",hash(s));return out;
    }
    private static long labelled(String s,String label){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\b"+label+"\\s*[:=]?\\s*(?:rp|idr)\\.?\\s*([0-9]+(?:[.,][0-9]+)*)").matcher(s);
        long v=0;while(m.find()){long n=FinanceLogic.parseNominal(m.group(1));if(v!=0&&v!=n)return 0;v=n;}return v;
    }
    private static String hash(String s){
        try{
            byte[] b=java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder h=new StringBuilder();for(byte x:b)h.append(String.format(Locale.ROOT,"%02x",x&255));return h.toString();
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
}
