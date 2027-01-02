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
        {
        JSONObject receipt=FinanceLogic.receipt("ShopeePay\nTransfer Berhasil\n25/12/2026\nNominal Rp25.000\nBiaya admin Rp1.000\nSaldo akhir Rp500.000\nNo referensi 1234567890",DAY);
        check(receipt.getLong("amount")==25000,"multiline transfer ignores fees, balance and reference");
        check(receipt.getString("type").equals("review")&&receipt.getString("account").equals(FinanceLogic.UNKNOWN),"no inferred ownership or direction");
        check(receipt.getString("date").equals("2026-12-25"),"receipt date");
        check(!receipt.toString().contains("1234567890")&&receipt.getString("note").isEmpty(),"no raw receipt persisted");
        check(FinanceLogic.receipt("Transfer Rp25.000 total Rp26.000",DAY).getLong("amount")==0,"ambiguous total requires input");
        check(FinanceLogic.receipt("Transfer berhasil No rek 100000000123",DAY).getLong("amount")==0,"account is not amount");
        check(FinanceLogic.receipt("Transfer berhasil Rp45.000\nNominal Rp45.000",DAY).getLong("amount")==45000,"repeated nominal");
        check(FinanceLogic.receipt("25000",DAY).getLong("amount")==25000,"manual nominal");
        check(FinanceLogic.receipt("Pembayaran QRIS IDR 1,250.00",DAY).getString("channel").equals("QRIS"),"QRIS method");
        check(FinanceLogic.receipt("Transfer bank Rp1.000,00",DAY).getString("channel").equals("Transfer bank"),"bank transfer method");
        for(String raw:new String[]{"Transfer gagal Rp1.000","OTP transfer Rp500","Pending Rp2.000","Transfer dijadwalkan Rp2.000","27/12/2026 Rp10.000","2026-02-30 Rp2.000","PIN 0000","detail pembayaran belum tersedia","", "081234567890"})
            check(FinanceLogic.receipt(raw,DAY)==null,"unsafe, failed or invalid receipt");
        }
        check(FinanceLogic.parseNominal("Rp25.000,00")==25000,"IDR grouping and cents");
        check(FinanceLogic.parseNominal("IDR1,250.00")==1250,"US formatted IDR");
        check(FinanceLogic.parseNominal("12,5rb")==12500,"decimal shorthand");
        check(FinanceLogic.parseNominal("50k")==50000,"thousand shorthand");
        check(FinanceLogic.parseNominal("Rp25 000")==25000,"space-grouped rupiah");
        check(FinanceLogic.parseNominal("123,50")==0,"non-whole amount not guessed");
        JSONObject q=notif("BRImo","BRI / BRImo","Pembayaran QRIS berhasil","Nominal Rp25.000,00. Saldo akhir Rp1.500.000,00");
        check(q!=null&&q.optLong("amount")==25000&&q.optString("type").equals("expense")&&q.optString("channel").equals("QRIS"),"BRImo QRIS amount, exclude balance");
        check(q.optString("account").equals("BRI / BRImo")&&!q.toString().contains("1.500.000"),"sanitized draft no remaining balance");
        JSONObject linked=notif("ShopeePay","ShopeePay","Successful Payment to Demo Store","A payment of Rp34.500 has been paid to your linked account.");
        check(linked!=null&&linked.optLong("amount")==34500&&"expense".equals(linked.optString("type")),"English linked merchant payment");
        check(!linked.toString().contains("Demo Store")&&"ShopeePay".equals(linked.optString("account")),"no merchant identity in draft");
        check(!FinanceLogic.hasMeal(new JSONArray().put(linked),DATE,"Makan siang"),"purchase alone is not a lunch");
        check(notif("ShopeePay","ShopeePay","Successful Payment to Demo Store","Payment failed Rp34.500")==null,"ignore contradictory failure");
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
        for(String trailing:new String[]{"ke warung","Ke Budi","kopi","kamu","kartu","KFC","ketika makan"}){
            JSONObject row=notif("BRImo","BRI / BRImo","Pembayaran QRIS berhasil","Rp15.000 "+trailing);
            check(row!=null&&row.optLong("amount")==15000,"currency suffix boundary "+trailing);
        }
        check(FinanceLogic.importLine("bayar Rp15.000 ke warung cash",DAY).optLong("amount")==15000,"pasted currency followed by ke");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp25k ke toko").optLong("amount")==25000,"abbreviated amount");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp25 ribu ke toko").optLong("amount")==25000,"abbreviated amount in words");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp25.000. Saldo Rp400.000").optLong("amount")==25000,"plain saldo");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp25.000. Biaya layanan Rp500").optLong("amount")==25000,"service fee");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp25.000. Cashback Rp500").optLong("amount")==25000,"cashback amount");
        check(notif("DANA","DANA","Pembayaran berhasil","Saldo akhir Rp400.000")==null,"balance only");
        check(notif("GoPay","GoPay","Pembayaran berhasil","Saldo Rp0. Nominal Rp30.000").optLong("amount")==30000,"ignore zero balance");
        check(notif("Shopee",FinanceLogic.UNKNOWN,"Pembayaran diterima","Rp15.000").optString("type").equals("review"),"ambiguous direction");
        check(notif("Shopee",FinanceLogic.UNKNOWN,"Pembayaran QRIS berhasil","Rp15.000 via ShopeePay").optString("account").equals("ShopeePay"),"ShopeePay inside Shopee");
        check(notif("GoPay","GoPay","Pembayaran masuk","Kamu menerima pembayaran Rp25.000").optString("type").equals("income"),"explicit income");
        check(notif("BRImo","BRI / BRImo","Rekening Anda telah didebet","Rp50.000").optString("type").equals("expense"),"debit");
        check(notif("BRImo","BRI / BRImo","Rekening telah dikreditkan","Rp50.000").optString("type").equals("income"),"credit");
        check(notif("OVO","OVO","Payment received","IDR 25,000").optString("type").equals("income"),"English receipt");
        check(notif("DANA","DANA","Top up berhasil","Saldo bertambah Rp30.000").optString("type").equals("transfer"),"top up before income");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp12.000 sedang diproses")==null,"in process");
        check(notif("DANA","DANA","Pembayaran berhasil","Rp12.000 ditolak")==null,"declined");
        check(notif("DANA","DANA","Scan QRIS berhasil","Rp12.000")==null,"scan success is not payment");
        check(notif("DANA","DANA","Pembayaran berhasil","Kode akses Rp12.000")==null,"access code");
        check(notif("DANA","DANA","Pembayaran berhasil","Referensi 1234567")==null,"reference only");
        check(notif("DANA","DANA","Belum menerima uang","Rp50.000")==null,"negated incoming");
        check(notif("Gojek",FinanceLogic.UNKNOWN,"Pembayaran berhasil","Rp14.000 via GoPay").optString("account").equals("GoPay"),"explicit GoPay in Gojek");
        check(notif("Shopee",FinanceLogic.UNKNOWN,"Pembayaran telah diterima","Rp25.000").optString("type").equals("review"),"ambiguous acknowledgment");
        for(String msg:new String[]{"Kamu berhasil mengirim Rp15.000 ke Budi","Kamu menerima Rp15.000 dari Budi","Transfer berhasil Rp15.000 ke Budi","Saldo ShopeePay bertambah Rp15.000","Transfer Rp15.000 telah diterima","Berhasil kirim uang sebesar Rp15.000","Kamu menerima transfer sebesar Rp15.000"}){
            JSONObject entry=notif("ShopeePay","ShopeePay","ShopeePay",msg);
            check(entry!=null&&entry.optLong("amount")==15000&&"review".equals(entry.optString("type"))&&!entry.toString().contains("Budi"),"ShopeePay sanitized review "+msg);
        }
        check(notif("Shopee",FinanceLogic.UNKNOWN,"ShopeePay","Kamu menerima Rp15.000 dari Budi").optString("account").equals("ShopeePay"),"Shopee wallet");
        for(String msg:new String[]{"OTP transfer berhasil Rp15.000","Transfer tertunda Rp15.000","Transfer gagal Rp15.000","Transfer belum berhasil Rp15.000","Pesanan dikirim Rp15.000","Promo transfer Rp15.000","Permintaan transfer Rp15.000","Transfer sedang diproses Rp15.000","Transfer dijadwalkan Rp15.000","Transfer dibatalkan Rp15.000"}){
            check(notif("ShopeePay","ShopeePay","",msg)==null&&FinanceLogic.replayCandidate("ShopeePay","ShopeePay","",msg,DATE)==null,"ignore "+msg);
        }
        check(FinanceLogic.replayCandidate("ShopeePay","ShopeePay","Transfer","Rp15.000",DATE).optString("type").equals("review"),"manual recovery needs review");
        check(FinanceLogic.replayCandidate("ShopeePay","ShopeePay","Transfer","Rp15.000 dan Rp25.000",DATE)==null,"multiple amounts not recovered");
        check(FinanceLogic.recentNotification(1,86400000)&&!FinanceLogic.recentNotification(1,86400001)&&!FinanceLogic.recentNotification(7,6),"24h scan cutoff");
        JSONObject simulated=notif("Simulasi",FinanceLogic.UNKNOWN,"Simulasi Life OS • QRIS berhasil","Rp12.500 ke warung • Hanya uji, tanpa perubahan saldo");
        check(simulated!=null&&simulated.optLong("amount")==12500&&simulated.optString("type").equals("expense")&&simulated.optString("channel").equals("QRIS"),"local probe payload");
        JSONObject seen=new JSONObject().put("f",1000);
        check(FinanceLogic.repeat(seen,"f",600999),"same notification within ten minutes");
        check(!FinanceLogic.repeat(seen,"f",601000),"deduplication window ends");
        check(!FinanceLogic.repeat(seen,"f",999),"clock changed");
        check(!FinanceLogic.repeat(seen,"other",2000),"different transaction");
        check(!FinanceLogic.repeat(seen,null,2000),"pasted drafts skip fingerprint");
        check(FinanceLogic.normalize("  Rp12.500   KE\nWarung ").equals("rp12.500 ke warung"),"notification whitespace normalization");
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
