package id.alexander.lifeos;
import org.json.*;
import java.time.*;
import java.util.*;
public class FinanceTest {
    static int count=0;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);System.out.println("PASS "+label);count++;}
    static final LocalDate DAY=LocalDate.of(2026,12,26);static final String DATE=DAY.toString();
    static JSONObject notif(String label,String account,String title,String msg){return FinanceLogic.notification(label,account,title,msg,DATE);}
    public static void main(String[] args)throws Exception{
        check(FinanceLogic.parseNominal("Rp25.000,00")==25000,"IDR grouping and cents");
        check(FinanceLogic.parseNominal("IDR1,250.00")==1250,"US formatted IDR");
        check(FinanceLogic.parseNominal("12,5rb")==12500,"decimal shorthand");
        check(FinanceLogic.parseNominal("50k")==50000,"thousand shorthand");
        check(FinanceLogic.parseNominal("Rp25 000")==25000,"space-grouped rupiah");
        check(FinanceLogic.parseNominal("123,50")==0,"non-whole amount not guessed");
        JSONObject q=notif("BRImo","BRI / BRImo","Pembayaran QRIS berhasil","Nominal Rp25.000,00. Saldo akhir Rp1.500.000,00");
        check(q!=null&&q.optLong("amount")==25000&&q.optString("type").equals("expense")&&q.optString("channel").equals("QRIS"),"BRImo QRIS amount, exclude balance");
        check(q.optString("account").equals("BRI / BRImo")&&!q.toString().contains("1.500.000"),"sanitized draft no remaining balance");
        JSONObject dana=notif("DANA","DANA","Top up berhasil","Isi saldo Rp50.000");
        check(dana!=null&&dana.optLong("amount")==50000&&dana.optString("type").equals("transfer")&&dana.optString("dest").equals("DANA")&&dana.optString("account").equals(FinanceLogic.UNKNOWN),"DANA top up treated as transfer into wallet");
        JSONObject incoming=notif("GoPay","GoPay","Transfer masuk berhasil","Kamu menerima uang sebesar Rp75.000");
        check(incoming!=null&&incoming.optString("type").equals("income")&&incoming.optLong("amount")==75000,"GoPay incoming");
        JSONObject sh=notif("Shopee",FinanceLogic.UNKNOWN,"Pembayaran berhasil","Pesanan dibayar Rp150.000");
        check(sh!=null&&sh.optString("account").equals(FinanceLogic.UNKNOWN),"Shopee payment account unknown");
        JSONObject amb=notif("OVO","OVO","Pembayaran berhasil","Total Rp20.000 dan Rp30.000");
        check(amb!=null&&amb.optLong("amount")==0,"ambiguous notification needs manual amount");
        check(notif("BRImo","BRI / BRImo","Kode OTP","OTP 123456 pembayaran berhasil Rp200.000")==null,"OTP discarded");
        check(notif("BRImo","BRI / BRImo","Pembayaran gagal","Rp12.000")==null,"failed payment discarded");
        check(notif("BRImo","BRI / BRImo","Pembayaran tidak berhasil","Rp12.000")==null,"negated success discarded");
        check(notif("GoPay","GoPay","Scan QRIS","Rp15.000")==null,"scan alone is not confirmed payment");
        check(notif("ShopeePay","ShopeePay","Promo pembayaran","Diskon Rp25.000")==null,"promo discarded");
        check(notif("Shopee","ShopeePay","Menunggu pembayaran","Rp100.000")==null,"pending payment discarded");
        JSONObject meal=FinanceLogic.importLine("2026-12-26 makan siang 25rb cash",DAY);
        check(meal!=null&&meal.optLong("amount")==25000&&meal.optString("type").equals("expense")&&meal.optString("meal").equals("Makan siang")&&meal.optString("account").equals("Cash"),"paste lunch with cash");
        JSONObject inc=FinanceLogic.importLine("26/12/2026 pemasukan Rp300.000 BRImo",DAY);
        check(inc!=null&&inc.optLong("amount")==300000&&inc.optString("type").equals("income")&&inc.optString("date").equals(DATE),"paste DMY income");
        JSONObject trans=FinanceLogic.importLine("top up dari BRI ke DANA Rp50.000",DAY);
        check(trans!=null&&trans.optString("type").equals("transfer")&&trans.optString("account").equals("BRI / BRImo")&&trans.optString("dest").equals("DANA"),"paste transfer source and destination");
        check(FinanceLogic.importLine("2027-01-01 makan siang 25rb cash",DAY)==null,"future date rejected");
        check(FinanceLogic.importLine("beli dua transaksi 10000 20000 cash",DAY)==null,"ambiguous amount import rejected");
        check(FinanceLogic.importLine("beli dua transaksi 10000 10000 cash",DAY)==null,"identical multiple bare amounts still ambiguous");
        check(FinanceLogic.importLine("nomor rekening 123456789",DAY)==null,"bare account number not imported");
        check(FinanceLogic.inferAccount("pemasukan dana 100rb cash").equals("Cash"),"generic word dana is not automatically DANA");
        check(FinanceLogic.inferAccount("makan siang 25rb BRI Cash").equals(FinanceLogic.UNKNOWN),"conflicting sources require review");
        check(FinanceLogic.importLine("OTP 100000",DAY)==null,"OTP pasted rejected");
        JSONObject yesterday=FinanceLogic.importLine("kemarin jajan 5000 cash",DAY);
        check(yesterday!=null&&yesterday.optString("date").equals("2026-12-25"),"relative date yesterday");
        JSONArray a=new JSONArray().put(meal).put(inc).put(trans);
        check(FinanceLogic.hasMeal(a,DATE,"Makan siang"),"lunch reminder suppressed for recorded lunch");
        check(!FinanceLogic.hasMeal(a,DATE,"Makan malam"),"dinner remains missing");
        JSONObject old=FinanceLogic.json("type","expense","date",DATE,"amount",9000,"note","Makan malam di rumah");a.put(old);
        check(FinanceLogic.hasMeal(a,DATE,"Makan malam"),"historical explicit dinner note recognized");
        check(!FinanceLogic.hasMeal(new JSONArray().put(FinanceLogic.json("type","expense","date",DATE,"category","Makanan","note","sarapan")),DATE,"Makan siang"),"breakfast not treated as lunch");
        JSONObject opening=FinanceLogic.json("Cash",100000L,"BRI / BRImo",200000L);
        JSONObject data=FinanceLogic.json("opening",300000L,"walletOpening",opening,"transactions",new JSONArray().put(meal).put(trans));
        Map<String,Long> b=FinanceLogic.wallets(data);
        check(b.get("Cash")==75000&&b.get("BRI / BRImo")==150000&&b.get("DANA")==50000,"multi-account transfer balances");
        check(Logic.totals(300000L,data.optJSONArray("transactions"),DATE)[0]==275000,"transfer no net change");
        check(Logic.totals(300000L,data.optJSONArray("transactions"),DATE)[3]==25000,"transfer excluded from expense");
        JSONObject legacy=FinanceLogic.json("opening",123000L,"transactions",new JSONArray());
        check(FinanceLogic.wallets(legacy).get(FinanceLogic.UNKNOWN)==123000,"legacy opening preserved");
        check(FinanceLogic.possibleDuplicate(a,meal),"duplicate check prevents auto-booking matching amount");
        System.out.println("TOTAL "+count+" passed");
    }
}
