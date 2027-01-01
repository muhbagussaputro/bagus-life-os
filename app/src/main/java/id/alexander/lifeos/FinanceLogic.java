package id.alexander.lifeos;

import org.json.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Pure, local parsing and ledger helpers. No raw notification text is persisted by the listener. */
public final class FinanceLogic {
    static final String UNKNOWN="Belum ditentukan";
    static final String[] ACCOUNTS={UNKNOWN,"Cash","BRI / BRImo","ShopeePay","DANA","GoPay","OVO","LinkAja","BCA","Mandiri","BNI","Bank lain","E-wallet lain"};
    static final String[] MEALS={"Tidak terkait","Makan siang","Makan malam","Sarapan","Jajan / camilan"};
    static final String[] PKGS={"id.co.bri.brimo","com.shopee.id","com.shopeepay.id","id.dana","com.gojek.gopay","ovo.id","com.telkom.mwallet","com.gojek.app"};
    static final String[] APP_LABELS={"BRImo","Shopee","ShopeePay","DANA","GoPay","OVO","LinkAja","Gojek"};
    static final String[] APP_ACCOUNTS={"BRI / BRImo",UNKNOWN,"ShopeePay","DANA","GoPay","OVO","LinkAja",UNKNOWN};
    static final long MAX=1000000000000L;
    private static final Pattern CURRENCY=Pattern.compile("(?i)(?:\\b(?:rp|idr)\\.?\\s*)([0-9]+(?:[.,][0-9]+|[ \u00a0]\\d{3}(?!\\d))*(?:\\s*(?:ribu|rb|k)\\b)?)|(?<![\\p{L}\\d])([0-9]+(?:[.,][0-9]+)*\\s*(?:ribu|rb|k))\\b");
    private static final Pattern ISO=Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern DMY=Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})/(\\d{4})\\b");
    private static final Pattern TIME=Pattern.compile("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b");
    static JSONObject json(Object... args){JSONObject o=new JSONObject();try{for(int i=0;i<args.length;i+=2)o.put((String)args[i],args[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return o;}
    static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException e){throw new IllegalArgumentException(e);}}
    static boolean has(String s,String regex){return Pattern.compile(regex,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(s).find();}
    static String lower(String s){return s==null?"":s.toLowerCase(Locale.ROOT).trim();}
    // Stored keys never change when the user edits a label. Existing built-in keys
    // remain readable by import rules and by records from versions before 1.6.
    static final class Catalog {
        static final String WALLET="account", CATEGORY="category", METHOD="channel";
        static final String[] GROUPS={WALLET,CATEGORY,METHOD};
        static final String[] CATS={"Umum","Gaji / Upah","Bisnis / Jasa","Makanan","Transportasi","Tempat tinggal","Tagihan","Keluarga","Ibadah / Sedekah","Kesehatan","Hiburan","Tabungan","Lainnya"};
        static final String[] METHODS={"Manual","QRIS","Notifikasi","Transfer bank","Kartu"};
        static String[] defaults(String kind){
            if(WALLET.equals(kind))return ACCOUNTS;
            if(CATEGORY.equals(kind))return CATS;
            if(METHOD.equals(kind))return METHODS;
            throw new IllegalArgumentException("Daftar tidak dikenal.");
        }
        static boolean custom(String kind,String id){
            return id!=null&&id.startsWith("@"+kind+"-")&&id.substring(kind.length()+2).matches("[a-f0-9]{32}");
        }
        static JSONObject group(JSONObject data,String kind){
            JSONObject c=data.optJSONObject("catalog");
            return c==null?null:c.optJSONObject(kind);
        }
        static String label(JSONObject data,String kind,String id){
            JSONObject g=group(data,kind),row=g==null?null:g.optJSONObject(id);
            return row==null?id:row.optString("name",id);
        }
        static boolean hidden(JSONObject data,String kind,String id){
            JSONObject g=group(data,kind),row=g==null?null:g.optJSONObject(id);
            return row!=null&&row.optBoolean("hidden");
        }
        static boolean known(JSONObject data,String kind,String id){
            if(Arrays.asList(defaults(kind)).contains(id))return true;
            JSONObject g=group(data,kind);
            return custom(kind,id)&&g!=null&&g.optJSONObject(id)!=null;
        }
        static List<String> ids(JSONObject data,String kind,boolean all){
            List<String> out=new ArrayList<>();
            JSONObject g=group(data,kind);
            if(g!=null){
                Iterator<String> it=g.keys();
                while(it.hasNext()){
                    String key=it.next();
                    if(key.startsWith("@")&&(all||!hidden(data,kind,key)))out.add(key);
                }
                out.sort((a,b)->label(data,kind,a).compareToIgnoreCase(label(data,kind,b)));
            }
            for(String key:defaults(kind))if(all||!hidden(data,kind,key))out.add(key);
            return out;
        }
        static String normalized(String value){
            String s=value.trim().replaceAll("\\s+"," ");
            if(s.isEmpty()||s.length()>40||has(s,"[\\p{Cc}\\p{Cf}]")||s.startsWith("@"))
                throw new IllegalArgumentException("Gunakan nama 1–40 karakter tanpa simbol @ di awal.");
            return s;
        }
        static String save(JSONObject data,String kind,String id,String raw,boolean archive){
            String name=normalized(raw);
            boolean create=id==null;
            if(!create&&(!known(data,kind,id)||UNKNOWN.equals(id)))throw new IllegalArgumentException("Pilihan tidak valid.");
            List<String> keys=ids(data,kind,true);
            if(create&&keys.size()>=defaults(kind).length+75)throw new IllegalArgumentException("Maksimal 75 pilihan tambahan.");
            for(String key:keys)if(!key.equals(id)&&name.equalsIgnoreCase(label(data,kind,key)))
                throw new IllegalArgumentException("Nama sudah dipakai. Periksa juga arsip.");
            if(create)id="@"+kind+"-"+UUID.randomUUID().toString().replace("-","");
            if(archive&&WALLET.equals(kind)&&wallets(data).getOrDefault(id,0L)!=0)
                throw new IllegalArgumentException("Pindahkan sisa saldo atau koreksi saldo awal sebelum mengarsipkan.");
            if(archive&&!hidden(data,kind,id)&&ids(data,kind,false).size()<=(WALLET.equals(kind)?2:1))
                throw new IllegalArgumentException("Sisakan minimal satu pilihan aktif.");
            JSONObject c=data.optJSONObject("catalog");
            if(c==null){c=new JSONObject();put(data,"catalog",c);}
            JSONObject g=c.optJSONObject(kind);
            if(g==null){g=new JSONObject();put(c,kind,g);}
            put(g,id,json("name",name,"hidden",archive));
            return id;
        }
        static boolean used(JSONObject data,String kind,String id){
            JSONObject cfg=data.optJSONObject("dailyBudget");
            if(kind.equals("category")&&cfg!=null&&cfg.optJSONObject("reserves")!=null&&cfg.optJSONObject("reserves").has(id))return true;
            if(WALLET.equals(kind)&&openings(data).optLong(id)!=0)return true;
            JSONArray rows=data.optJSONArray("transactions");
            for(int i=0;rows!=null&&i<rows.length();i++){
                JSONObject tx=rows.optJSONObject(i);
                if(id.equals(tx.optString(kind))||(WALLET.equals(kind)&&id.equals(tx.optString("dest"))))return true;
            }
            return false;
        }
        static void delete(JSONObject data,String kind,String id){
            if(!custom(kind,id)||!known(data,kind,id)||used(data,kind,id))
                throw new IllegalArgumentException("Pilihan yang sudah digunakan bisa diarsipkan.");
            if(!hidden(data,kind,id)&&ids(data,kind,false).size()<=(WALLET.equals(kind)?2:1))
                throw new IllegalArgumentException("Sisakan minimal satu pilihan aktif.");
            group(data,kind).remove(id);
            if(WALLET.equals(kind))openings(data).remove(id);
        }
        static void setOpening(JSONObject data,String id,long amount){
            if(!known(data,WALLET,id)||amount<0||amount>MAX)throw new IllegalArgumentException("Saldo awal tidak valid.");
            JSONObject w=openings(data);
            long total=openingTotal(w)-w.optLong(id)+amount;
            if(total>100000000000000L)throw new IllegalArgumentException("Total saldo awal terlalu besar.");
            put(w,id,amount);put(data,"opening",total);put(data,"walletOpening",w);
        }
        static void validate(JSONObject data)throws Exception{
            if(!data.has("catalog"))return;
            JSONObject c=data.getJSONObject("catalog");
            Iterator<String> groups=c.keys();
            while(groups.hasNext()){
                String kind=groups.next();JSONObject g=c.getJSONObject(kind);
                if(g.length()>defaults(kind).length+75)throw new Exception("Daftar terlalu panjang.");
                Iterator<String> it=g.keys();int count=0;
                while(it.hasNext()){
                    String id=it.next();
                    if(custom(kind,id))count++;
                    JSONObject o=g.getJSONObject(id);String name=o.getString("name");
                    if(UNKNOWN.equals(id)||!known(data,kind,id)||!normalized(name).equals(name)||count>75||
                       o.length()!=2||!(o.get("hidden") instanceof Boolean))throw new Exception("Pilihan tidak valid.");
                }
                Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for(String id:ids(data,kind,true))if(!names.add(label(data,kind,id)))throw new Exception("Nama ganda.");
                if(ids(data,kind,false).size()<(WALLET.equals(kind)?2:1))throw new Exception("Pilihan kosong.");
            }
        }
    }
    static boolean validAccount(String a){return Arrays.asList(ACCOUNTS).contains(a)||Catalog.custom("account",a);}
    static boolean validMeal(String a){return Arrays.asList(MEALS).contains(a);}
    static String account(JSONObject tx){String a=tx.optString("account",UNKNOWN);return validAccount(a)?a:UNKNOWN;}
    public static long parseNominal(String raw){
        String s=lower(raw).replace("rp","").replace("idr","").replaceAll("\\s+","").replace("\u00a0","");
        boolean thousand=s.matches(".*(?:ribu|rb|k)$");s=s.replaceFirst("(?:ribu|rb|k)$","");
        try{
            if(thousand){
                // Decimal shorthand (12,5rb or 12.5k) is allowed; grouped thousands remain grouped.
                if(s.matches("\\d{1,3}([.,]\\d{3})+"))s=s.replaceAll("[.,]","");
                else s=s.replace(',','.');
                java.math.BigDecimal v=new java.math.BigDecimal(s).multiply(java.math.BigDecimal.valueOf(1000));
                long n=v.longValueExact();return n>0&&n<=MAX?n:0;
            }
            if(s.matches("\\d+")){long n=Long.parseLong(s);return n>0&&n<=MAX?n:0;}
            // Indonesian format with optional zero cents, or standard US thousands + zero cents.
            if(s.matches("\\d{1,3}(\\.\\d{3})+(,0{1,2})?")) s=s.split(",")[0].replace(".","");
            else if(s.matches("\\d{1,3}(,\\d{3})+(\\.0{1,2})?"))s=s.split("\\.")[0].replace(",","");
            else if(s.matches("\\d+[.,]0{1,2}"))s=s.split("[.,]")[0];
            else return 0;
            long n=Long.parseLong(s);return n>0&&n<=MAX?n:0;
        }catch(Exception e){return 0;}
    }
    static boolean secretOrUnsafe(String s){
        return has(s,"\\b(otp|pin|mpin|m-pin|passkey|password|passcode|cvv|cvc|verifikasi|verification|kode keamanan|kode rahasia|kode akses|kode masuk|security code|authentication code|one.time|login|masuk akun|kata sandi|jangan bagikan)\\b");
    }
    static List<Long> currencyAmounts(String s){
        Matcher m=CURRENCY.matcher(s);List<Long> a=new ArrayList<>();
        while(m.find()){
            String group=m.group(1)!=null?m.group(1):m.group(2);
            String before=lower(s.substring(Math.max(0,m.start()-55),m.start()));
            // Exclude clearly labeled remaining balances/fees, not a standalone number.
            if(has(before,"(?:saldo(?:\\s+(?:akhir|tersisa|saat ini|anda|kamu|tersedia|sekarang|terakhir))?|sisa saldo|remaining balance|balance|biaya (?:admin(?:istrasi)?|layanan|transaksi|transfer)|admin(?: fee)?|fee|cashback|ongkir|diskon)(?:\\s+sebesar)?\\s*[:=]?\\s*$")
                    &&!has(before,"(?:isi|top[ -]?up) saldo\\s*[:=]?\\s*$"))continue;
            long n=parseNominal(group);
            a.add(n);
        }
        return a;
    }
    static long singleAmount(List<Long> a){if(a.isEmpty())return 0;long value=a.get(0);for(long n:a)if(n!=value)return 0;return value;}
    static String mealFrom(String s){
        s=lower(s);if(has(s,"makan siang|lunch"))return "Makan siang";if(has(s,"makan malam|dinner"))return "Makan malam";
        if(has(s,"sarapan|makan pagi|breakfast"))return "Sarapan";if(has(s,"jajan|camilan|snack|ngopi|kopi"))return "Jajan / camilan";return MEALS[0];
    }
    static String categoryFrom(String s){
        if(!mealFrom(s).equals(MEALS[0])||has(s,"\\b(makan|minum|resto|warung|nasi|food)\\b"))return "Makanan";
        if(has(s,"\\b(bensin|parkir|ojek|transportasi|bus|kereta)\\b"))return "Transportasi";
        if(has(s,"\\b(gaji|upah|salary)\\b"))return "Gaji / Upah";
        if(has(s,"\\b(pulsa|tagihan|listrik|internet)\\b"))return "Tagihan";
        if(has(s,"\\b(sedekah|zakat|donasi)\\b"))return "Ibadah / Sedekah";
        return "Umum";
    }
    static String inferAccount(String value){
        String s=lower(value);ArrayList<String> matches=new ArrayList<>();
        if(has(s,"shopee\\s*pay"))matches.add("ShopeePay");
        if(has(s,"\\b(brimo|bri)\\b"))matches.add("BRI / BRImo");
        if(has(s,"\\bgo\\s*pay\\b"))matches.add("GoPay");
        if(Pattern.compile("\\bDANA\\b").matcher(value==null?"":value).find()||has(s,"(?:via|pakai|dari|ke|akun|e-wallet)\\s+dana\\b|\\bdana\\s*$"))matches.add("DANA");
        if(has(s,"\\bovo\\b"))matches.add("OVO");
        if(has(s,"link\\s*aja"))matches.add("LinkAja");
        if(has(s,"\\bcash\\b|\\btunai\\b"))matches.add("Cash");
        if(has(s,"\\bbca\\b"))matches.add("BCA");
        if(has(s,"\\bmandiri\\b|livin"))matches.add("Mandiri");
        if(has(s,"\\bbni\\b|wondr"))matches.add("BNI");
        return matches.size()==1?matches.get(0):UNKNOWN;
    }
    static String inferType(String s){
        s=lower(s);if(has(s,"pindah saldo|transfer (?:antar|dari).*?(?:ke |→)|top[ -]?up|isi saldo|tarik tunai|setor tunai|transfer keluar"))return "transfer";
        if(has(s,"\\b(pemasukan|income|gaji|upah|pendapatan|refund|uang masuk|transfer masuk|saldo bertambah|menerima uang|menerima transfer|ditransfer masuk|kredit masuk|received money)\\b")||s.startsWith("+"))return "income";
        if(has(s,"\\b(pengeluaran|expense|keluar|bayar|pembayaran|paid|beli|belanja|jajan|makan|sarapan|ngopi|bensin|parkir|qris|debit|purchase|biaya|tagihan)\\b")||s.startsWith("-"))return "expense";
        return "review";
    }
    static String normalize(String text){
        return lower(text).replace('\u00a0',' ').replace('\u202f',' ').replaceAll("\\s+"," ");
    }
    static boolean rejected(String s){
        return secretOrUnsafe(s)||has(s,"\\b(gagal|pending|menunggu|sedang diproses|dalam proses|akan diproses|diproses lebih lanjut|processing|on hold|belum (?:dibayar|berhasil|sukses|selesai|lunas)|tidak (?:berhasil|sukses|dapat diproses)|dibatalkan|ditolak|batal|kedaluwarsa|expired|failed|declined|cancelled|canceled|unpaid|unsuccessful|not (?:successful|paid|completed)|permintaan|promo|voucher|flash sale|diskon|pesanan dikirim|paket tiba|akan jatuh tempo|tagihan baru|ingat bayar|segera bayar|bayar sekarang)\\b");
    }
    static boolean repeat(JSONObject seen,String fingerprint,long now){
        if(fingerprint==null||!seen.has(fingerprint))return false;
        long age=now-seen.optLong(fingerprint);
        return age>=0&&age<600000L;
    }
    // The marketplace also sends shipping notices. Restrict wallet wording to the wallet context.
    static boolean walletTransfer(String provider,String s){
        if(!"ShopeePay".equals(provider)&&!("Shopee".equals(provider)&&has(s,"\\bshopee\\s*pay\\b")))return false;
        if(has(s,"\\b(paket|barang|pesanan|pengiriman barang|resi|cod|hadiah|bonus|cashback|undang|klaim|dapatkan|kesempatan|berkesempatan|promo|poin|koin|gratis|minta|tagih|yuk|akan|belum|jika|tidak|jangan|segera|silakan|coba|diproses|tertunda|dijadwalkan|dikembalikan|dibatalkan|permintaan)\\b"))return false;
        String money="(?:rp\\.?|idr)\\s*\\d";
        return has(s,"\\b(?:berhasil|sukses|telah|sudah) (?:kirim|mengirim(?:kan)?|mentransfer|transfer|terkirim|dikirim(?:kan)?)(?: (?:uang|dana|saldo))?(?: (?:sebesar|senilai|sejumlah))? "+money)
            ||has(s,"\\b(?:kamu|anda|telah|sudah|berhasil) (?:terima|menerima|mendapat kiriman)(?: (?:uang|saldo|dana|transfer|shopeepay))?(?: (?:sebesar|senilai|sejumlah))? "+money)
            ||has(s,"\\b(?:transfer|kiriman uang|saldo shopeepay|dana|uang)\\b.{0,100}\\b(?:diterima|masuk|terkirim|bertambah|sukses|berhasil)\\b")
            ||has(s,"\\b(?:mengirimkan|mengirim|mentransfer) (?:kamu |anda )?"+money+"[^\\n]{0,55}\\bke (?:kamu|anda|akunmu|shopeepaymu)\\b")
            ||has(s,"\\b(?:berhasil|sukses) (?:kirim uang|mengirim uang|mentransfer|transfer)\\b");
    }
    static JSONObject replayCandidate(String provider,String account,String title,String message,String day){
        String s=normalize(title+" "+message);
        if(s.length()>4000||rejected(s)||has(s,"\\b(akan|belum|jika|tidak|batal|diproses|tertunda|dijadwalkan|pengiriman|promo|diskon|hadiah|bonus|cashback|tagihan|minta|permintaan|klaim|paket|pesanan|scan|pindai|kode|verifikasi|gratis|yuk|segera|jangan|silakan|coba|warning|waspada|biaya admin|pengingat)\\b"))return null;
        if(!has(s,"\\b(transfer|kirim uang|terima uang|menerima|diterima|mengirimkan|terkirim|mengirim|dikirim|kredit|debit|debet|didebet|dikreditkan|didebit|pemasukan|pengeluaran|uang masuk|saldo masuk|saldo keluar)\\b"))return null;
        List<Long> a=currencyAmounts(s);
        if(a.size()!=1||a.get(0)<=0)return null;
        return json("parser",2,"type","review","amount",a.get(0),"account",validAccount(account)?account:UNKNOWN,
            "dest",UNKNOWN,"category","Umum","meal",MEALS[0],"note","Periksa mutasi asli","date",day,"source",provider,"channel","Notifikasi");
    }
    static boolean recentNotification(long posted,long now){
        return posted>0&&posted<=now&&now-posted<86400000L;
    }
    static JSONObject notification(String provider,String defaultAccount,String title,String message,String day){
        String s=normalize((title==null?"":title)+" "+(message==null?"":message));
        if(s.length()>4000||rejected(s))return null;
        boolean wallet=walletTransfer(provider,s);
        if(has(s,"\\b(?:transfer|kirim|terima|mengirim|menerima|dikirim|uang|saldo)\\b")&&
            has(s,"\\b(?:belum|tidak|akan|jika|tertunda|dijadwalkan|diproses|ditangguhkan|gagal|dibatalkan)\\b"))return null;
        boolean credited=has(s,"\\b(telah|sudah|berhasil) dikredit(?:kan)?\\b");
        boolean debited=has(s,"\\b(telah|sudah|berhasil) (?:didebet|didebit)(?:kan)?\\b");
        boolean incoming=has(s,"\\b(uang masuk|transfer masuk|dana masuk|saldo bertambah|payment received|received money|menerima (?:transfer|uang|pembayaran)|pembayaran masuk|pengembalian dana berhasil|refund berhasil)\\b");
        boolean completed=has(s,"\\b(berhasil|sukses|success(?:ful(?:ly)?)?|completed|paid|telah dibayar|sudah dibayar|pembayaran (?:qris )?(?:telah |sudah )?diterima)\\b");
        if(!wallet&&!incoming&&!credited&&!debited&&!completed)return null;
        if(has(s,"\\b(belum|tidak|bukan|akan|jika|bila) (?:ada )?(?:menerima|diterima|dikreditkan|didebet|didebit|transfer masuk|uang masuk|saldo bertambah|pembayaran berhasil)\\b"))return null;
        if(!wallet&&!incoming&&!credited&&!debited&&!has(s,"\\b(transaksi|pembayaran|bayar|qris|transfer|top[ -]?up|isi saldo|tarik tunai|uang masuk|dibayar|debit|debet|payment|refund|received money|pemasukan|purchase)\\b"))return null;
        if(has(s,"\\b(scan|pindai|memindai)\\b")&&!has(s,"\\b(pembayaran|bayar|dibayar|paid|payment)\\b"))return null;
        String type=inferType(s);
        boolean topUp=has(s,"\\b(top[ -]?up|isi saldo)\\b");
        if(topUp||has(s,"\\b(tarik tunai|pindah saldo|transfer antar rekening)\\b"))type="transfer";
        else if((incoming||credited)&&debited)type="review";
        else if(incoming||credited)type="income";
        // A merchant may be acknowledging the user's purchase. Direction needs a human.
        else if(has(s,"\\bpembayaran (?:qris )?(?:telah |sudah )?diterima\\b"))type="review";
        else if(has(s,"\\btransfer\\b")&&!has(s,"pembayaran|bayar|qris|purchase"))type="transfer";
        else if(debited||has(s,"\\b(dibayar|payment successful|payment completed|debet)\\b"))type="expense";
        if(wallet&&!topUp&&!has(s,"\\b(qris|pembayaran|bayar|tarik tunai)\\b")){
            // A transfer may be between the user's own accounts. Do not infer income/expense.
            type="review";
        }
        String inferred=defaultAccount;
        if(UNKNOWN.equals(defaultAccount)&&has(s,"shopee\\s*pay"))inferred="ShopeePay";
        if("Gojek".equals(provider)&&UNKNOWN.equals(defaultAccount)&&has(s,"\\bgo\\s*pay\\b"))inferred="GoPay";
        if(!validAccount(inferred))inferred=UNKNOWN;
        String note=wallet&&type.equals("review")?"Transfer ShopeePay":type.equals("review")?"Periksa jenis transaksi":has(s,"\\bqris\\b")?"Pembayaran QRIS":type.equals("transfer")?"Transfer / top up":type.equals("income")?"Pemasukan terdeteksi":"Transaksi terdeteksi";
        if(provider.equals("Shopee")&&UNKNOWN.equals(defaultAccount)&&!has(s,"shopee\\s*pay"))inferred=UNKNOWN;
        List<Long> amounts=currencyAmounts(s);
        // A reference without a nominal, or a balance alone, is not a payment amount.
        if(amounts.isEmpty())return null;
        long n=singleAmount(amounts);String destination=UNKNOWN;
        // A wallet's own top-up success usually indicates the destination wallet, not the debit account.
        if(type.equals("transfer")&&has(s,"top[ -]?up|isi saldo")&&(Arrays.asList("ShopeePay","DANA","GoPay","OVO","LinkAja").contains(defaultAccount)||
                (Catalog.custom("account",defaultAccount)&&Arrays.asList("ShopeePay","DANA","GoPay","OVO","LinkAja").contains(provider)))){destination=defaultAccount;inferred=UNKNOWN;}
        return json("parser",2,"type",type,"amount",n,"account",inferred,"dest",destination,"category",categoryFrom(s),"meal",mealFrom(s),"note",note,"date",day,"source",provider,"channel",has(s,"\\bqris\\b")?"QRIS":"Notifikasi");
    }
    // One user-supplied receipt, possibly multiline. Never put the raw text, a
    // reference number, or the recipient's name in the ledger. Require direction.
    static JSONObject receipt(String raw,LocalDate today){
        if(raw==null||raw.length()>4000)return null;
        String s=normalize(raw);
        if(s.isEmpty()||rejected(s)||has(s,"\\b(tertunda|dijadwalkan|diproses|belum|akan|dibatalkan|menanti|reversal|permohonan)\\b"))return null;
        if(has(s,"(?:[.,][0-9]+){16}"))return null;
        List<Long> values=currencyAmounts(s);
        long n=singleAmount(values);
        // A single amount pasted without text is fine. Do not infer a payment
        // from bare digits in a receipt (e.g. a phone, account or reference).
        if(values.isEmpty()&&s.matches("[0-9]{1,3}(?:[.]\\d{3})+|[0-9]{1,9}"))n=parseNominal(s);
        if(values.isEmpty()&&n==0&&!has(s,"\\b(transfer|transaksi|kirim uang|pembayaran|qris|top[ -]?up|diterima|berhasil)\\b"))return null;
        LocalDate date=today;
        try{
            Matcher iso=ISO.matcher(s),dmy=DMY.matcher(s);
            if(iso.find())date=LocalDate.parse(iso.group(1));
            else if(dmy.find())date=LocalDate.of(Integer.parseInt(dmy.group(3)),Integer.parseInt(dmy.group(2)),Integer.parseInt(dmy.group(1)));
            else if(has(s,"\\bkemarin\\b"))date=today.minusDays(1);
            if(date.isAfter(today))return null;
        }catch(DateTimeException ex){return null;}
        String method=has(s,"\\bqris\\b")?"QRIS":has(s,"\\b(bi.fast|transfer bank|bank transfer)\\b")?"Transfer bank":"Manual";
        return json("parser",2,"source","Bukti transaksi","type","review","amount",n,"date",date.toString(),
            "account",UNKNOWN,"dest",UNKNOWN,"channel",method,"category","Umum","note","");
    }
    static JSONObject importLine(String line,LocalDate today){
        if(line==null||line.trim().isEmpty()||secretOrUnsafe(line))return null;
        String s=line.trim();if(s.length()>500)return null;String day=today.toString();
        try{
            Matcher iso=ISO.matcher(s),dmy=DMY.matcher(s);
            if(iso.find())day=LocalDate.parse(iso.group(1)).toString();
            else if(dmy.find())day=LocalDate.of(Integer.parseInt(dmy.group(3)),Integer.parseInt(dmy.group(2)),Integer.parseInt(dmy.group(1))).toString();
            else if(has(s,"\\bkemarin\\b"))day=today.minusDays(1).toString();
            if(LocalDate.parse(day).isAfter(today))return null;
        }catch(Exception e){return null;}
        String cleaned=TIME.matcher(DMY.matcher(ISO.matcher(s).replaceAll(" ")).replaceAll(" ")).replaceAll(" ");
        List<Long> a=currencyAmounts(cleaned);long n=a.size()==1?a.get(0):0;
        if(a.isEmpty()){
            if(CURRENCY.matcher(cleaned).find())return null;
            if(has(cleaned,"nomor rekening|no\\.? rekening|nomor kartu|account number|nomor referensi"))return null;
            Matcher bare=Pattern.compile("(?<![\\p{L}\\d/])\\d+(?:[.,]\\d+)*(?![\\p{L}\\d/])").matcher(cleaned);
            List<Long> candidates=new ArrayList<>();
            while(bare.find()){candidates.add(parseNominal(bare.group()));}
            n=candidates.size()==1?candidates.get(0):0;
        }
        if(n<=0)return null;
        String type=inferType(cleaned);String acct=inferAccount(cleaned),dest=UNKNOWN;
        if(type.equals("transfer")){
            Matcher t=Pattern.compile("(?i)(?:dari\\s+)?(.+?)\\s*(?:\\bke\\b|→)\\s*(.+)").matcher(cleaned);
            if(t.find()){acct=inferAccount(t.group(1));dest=inferAccount(t.group(2));}
        }
        String note=cleaned.replaceAll("\\s+"," ").trim();if(note.length()>180)note=note.substring(0,180);
        return json("parser",2,"type",type,"amount",n,"account",acct,"dest",dest,"category",categoryFrom(cleaned),"meal",mealFrom(cleaned),"date",day,"note",note,"source","Impor teks","channel",has(cleaned,"\\bqris\\b")?"QRIS":"Manual");
    }
    static boolean hasMeal(JSONArray tx,String day,String meal){
        for(int i=0;i<tx.length();i++){JSONObject t=tx.optJSONObject(i);if(t==null||!"expense".equals(t.optString("type"))||!day.equals(t.optString("date")))continue;
            if(meal.equals(t.optString("meal"))||meal.equals(mealFrom(t.optString("note"))))return true;
        }return false;
    }
    static JSONObject openings(JSONObject data){
        JSONObject existing=data.optJSONObject("walletOpening");if(existing!=null)return existing;
        JSONObject o=new JSONObject();for(String a:ACCOUNTS)put(o,a,UNKNOWN.equals(a)?data.optLong("opening"):0L);return o;
    }
    static long openingTotal(JSONObject w){long sum=0;Iterator<String> it=w.keys();while(it.hasNext()){String k=it.next();if(validAccount(k))sum+=w.optLong(k);}return sum;}
    static Map<String,Long> wallets(JSONObject data){
        Map<String,Long> result=new LinkedHashMap<>();JSONObject w=openings(data);
        for(String a:Catalog.ids(data,"account",true))result.put(a,w.optLong(a,0));
        JSONArray tx=data.optJSONArray("transactions");if(tx==null)return result;
        for(int i=0;i<tx.length();i++){JSONObject t=tx.optJSONObject(i);if(t==null)continue;String a=account(t);long n=t.optLong("amount");String type=t.optString("type");
            if(type.equals("income")||type.equals("withdraw")||type.equals(AssetLogic.SELL))result.put(a,result.get(a)+n);
            if(type.equals("expense")||type.equals("save")||type.equals("transfer")||type.equals(AssetLogic.BUY)||type.equals(AssetLogic.FEE))result.put(a,result.get(a)-n);
            if(type.equals("transfer")){String dest=t.optString("dest",UNKNOWN);if(!validAccount(dest))dest=UNKNOWN;result.put(dest,result.get(dest)+n);}
        }return result;
    }
    static boolean exactDuplicate(JSONArray tx,JSONObject d){
        for(int i=0;i<tx.length();i++){JSONObject t=tx.optJSONObject(i);if(t==null)continue;if(t.optString("date").equals(d.optString("date"))&&t.optLong("amount")==d.optLong("amount")&&t.optString("type").equals(d.optString("type"))&&account(t).equals(account(d))&&t.optString("note").equals(d.optString("note")))return true;}
        return false;
    }
    static boolean possibleDuplicate(JSONArray tx,JSONObject d){
        if(d.optLong("amount")==0)return false;
        for(int i=0;i<tx.length();i++){JSONObject t=tx.optJSONObject(i);if(t!=null&&t.optString("date").equals(d.optString("date"))&&t.optLong("amount")==d.optLong("amount")&&sameFlow(t.optString("type"),d.optString("type")))return true;}
        return false;
    }
    // A bank notice for an asset purchase arrives as spending or as a transfer.
    static boolean sameFlow(String saved,String next){
        if(saved.equals(next))return true;
        if(saved.equals(AssetLogic.BUY)||saved.equals(AssetLogic.FEE))return next.equals("expense")||next.equals("transfer");
        return saved.equals(AssetLogic.SELL)&&next.equals("income");
    }
}
