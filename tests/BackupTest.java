package id.alexander.lifeos;
import org.json.*;
import id.alexander.lifeos.FinanceLogic.Catalog;
public class BackupTest {
    static int count=0;
    static void ok(boolean v,String title){if(!v)throw new AssertionError(title);System.out.println("PASS "+title);count++;}
    interface Run{void run()throws Exception;}
    static void rejects(Run f,String title){try{f.run();throw new AssertionError("Accepted: "+title);}catch(Exception good){ok(true,title);}}
    static JSONObject ledger()throws Exception{
        return new JSONObject().put("schema",1).put("name","Contoh").put("nameMigration",true)
          .put("opening",10000).put("walletOpening",new JSONObject().put("Cash",10000))
          .put("weddingTarget",0).put("weddingDate","2028-12-31").put("incomeGoal",0).put("wake","07:00").put("bed","23:00")
          .put("habits",new JSONArray().put(new JSONObject().put("id","h1").put("title","Rapikan kasur").put("category","Pagi").put("time","07:15").put("days","1111111").put("notify",true)))
          .put("transactions",new JSONArray().put(new JSONObject().put("id","t1").put("type","expense").put("amount",2500).put("date","2026-12-26").put("note","Makan").put("category","Makanan").put("account","Cash").put("meal","Makan siang")))
          .put("sleep",new JSONArray()).put("dayDone",new JSONObject().put("2026-12-26",new JSONObject().put("h1",true)))
          .put("journal",new JSONObject().put("2026-12-26","Catatan contoh")).put("readiness",new JSONObject().put("0",true));
    }
    static JSONObject finance()throws Exception{
        JSONObject src=new JSONObject().put("package","id.dana").put("label","DANA").put("account","DANA").put("enabled",true);
        JSONObject draft=FinanceLogic.json("id","d1","type","review","amount",0,"account",FinanceLogic.UNKNOWN,"dest",FinanceLogic.UNKNOWN,"date","2026-12-26","note","Uji","meal","Tidak terkait","source","Impor teks","category","Lainnya","channel","Manual");
        return new JSONObject().put("sources",new JSONArray().put(src)).put("drafts",new JSONArray().put(draft))
          .put("mealNoCost",new JSONObject().put("2026-12-26:0",true))
          .put("mealTime0","13:30").put("mealTime1","19:00").put("mealEnabled0",true).put("mealEnabled1",false);
    }
    public static void main(String[] a)throws Exception{
        {
        JSONObject planned=ledger();
        Logic.planSleep(planned,null,"sleep-id",java.time.LocalDateTime.parse("2026-12-26T23:00"),"Tidur malam");
        JSONObject copy=BackupLogic.parse(BackupLogic.archive(planned,finance())).ledger;
        ok(copy.getJSONObject(Logic.SESSION).getString("start").equals("2026-12-26 23:00"),"restore pending sleep");
        copy.getJSONObject(Logic.SESSION).put("type","invalid");
        rejects(()->BackupLogic.validateLedger(copy),"invalid sleep type");
        copy.getJSONObject(Logic.SESSION).put("type","Tidur siang").put("start","2026-02-30 00:00");
        rejects(()->BackupLogic.validateLedger(copy),"invalid sleep date");
        }
        JSONObject l=ledger(),f=finance();
        JSONObject plan=new JSONObject().put("fund",500000).put("fixed",100000).put("day",25).put("cap",false)
            .put("start","2027-01-01").put("end","2027-01-31").put("reserves",new JSONObject());
        JSONObject budgetBackup=BackupLogic.archive(ledger().put("dailyBudget",plan),finance());
        ok(budgetBackup.getInt("version")==4&&BackupLogic.parse(budgetBackup).ledger.getJSONObject("dailyBudget").getLong("fund")==500000,"budget backup preserved");
        rejects(()->BackupLogic.archive(ledger().put("dailyBudget",plan.put("day",32)),finance()),"invalid payday");
        JSONObject doc=BackupLogic.archive(l,f);BackupLogic.Data d=BackupLogic.parse(new JSONObject(doc.toString()));
        ok(!d.legacy&&d.ledger.getJSONArray("transactions").length()==1,"transaction round trip");
        ok(d.ledger.getJSONObject("walletOpening").getLong("Cash")==10000,"opening per wallet preserved");
        ok(d.ledger.getJSONObject("readiness").getBoolean("0"),"readiness preserved");
        ok(d.ledger.getJSONObject("dayDone").getJSONObject("2026-12-26").getBoolean("h1"),"habit history preserved");
        ok(d.ledger.getJSONObject("journal").getString("2026-12-26").equals("Catatan contoh"),"journal preserved");
        ok(d.finance.getJSONArray("drafts").getJSONObject(0).getLong("amount")==0,"draft zero remains review");
        ok(d.finance.getJSONObject("mealNoCost").getBoolean("2026-12-26:0"),"meal no-cost history preserved");
        ok(d.finance.getString("mealTime0").equals("13:30")&&!d.finance.getBoolean("mealEnabled1"),"meal reminders preserved");
        ok(d.finance.getJSONArray("sources").getJSONObject(0).getString("package").equals("id.dana"),"source preserved");
        ok(BackupLogic.parse(l).legacy,"legacy backup supported");
        JSONObject extra=BackupLogic.archive(l.put("token_enc","fake"),f.put("seen",new JSONObject()).put("capture",true).put("token","fake"));
        ok(!extra.toString().contains("fake")&&!extra.getJSONObject("finance").has("capture")&&!extra.getJSONObject("finance").has("seen"),"omit credentials, permissions, fingerprints");
        rejects(()->BackupLogic.parse(new JSONObject(doc.toString()).put("version",99)),"unknown backup version rejected");
        rejects(()->BackupLogic.archive(ledger().put("opening",20),finance()),"inconsistent opening rejected");
        rejects(()->BackupLogic.archive(ledger(),finance().put("mealTime0","25:00")),"invalid reminder time rejected");
        rejects(()->BackupLogic.archive(ledger(),finance().put("sources",new JSONArray().put(new JSONObject().put("package","id.alexander.lifeos").put("label","Self").put("account","Cash").put("enabled",true)))),"reject self-notification source");
        rejects(()->BackupLogic.archive(ledger(),finance().put("mealNoCost",new JSONObject().put("not-date",true))),"invalid marked date rejected");
        rejects(()->BackupLogic.parse(new JSONObject()),"corrupt or incomplete backup rejected");
        JSONObject book=ledger(),preferences=finance();
        String bank=Catalog.save(book,"account",null,"  Bank   Baru ",false);
        String cat=Catalog.save(book,"category",null,"Hobi",false);
        String method=Catalog.save(book,"channel",null,"Debit NFC",false);
        ok(Catalog.label(book,"account",bank).equals("Bank Baru"),"tidy wallet names");
        ok(Catalog.ids(book,"account",false).contains(bank),"new wallet available");
        rejects(()->Catalog.save(book,"account",null,"bank baru",false),"wallet duplicate");
        rejects(()->Catalog.save(book,"channel",null,"QRIS",false),"duplicate built-in");
        rejects(()->Catalog.save(book,"category",null,"  ",false),"no empty category");
        rejects(()->Catalog.save(book,"account",FinanceLogic.UNKNOWN,"Other",false),"retain unknown bucket");
        Catalog.setOpening(book,bank,20000);
        ok(book.getLong("opening")==30000,"custom wallet opening");
        rejects(()->Catalog.setOpening(book,bank,-50),"no negative opening");
        rejects(()->Catalog.delete(book,"account",bank),"wallet opening retained");
        rejects(()->Catalog.save(book,"account",bank,"Bank Baru",true),"archive nonempty wallet denied");
        JSONArray tx=book.getJSONArray("transactions");
        tx.put(FinanceLogic.json("id","t2","type","transfer","date","2026-12-26","note","top up","amount",10000,"account",bank,"dest","Cash","category","Umum"));
        tx.put(FinanceLogic.json("id","t3","type","expense","date","2026-12-26","note","hobi","amount",10000,"account",bank,"category",cat,"channel",method));
        ok(FinanceLogic.wallets(book).get(bank)==0&&FinanceLogic.wallets(book).get("Cash")==17500,"custom outgoing transfer and expense");
        Catalog.save(book,"account",bank,"Liburan",false);
        Catalog.save(book,"category",cat,"Lukisan",false);
        Catalog.save(book,"channel",method,"NFC",false);
        ok(FinanceLogic.account(tx.getJSONObject(1)).equals(bank)&&Catalog.label(book,"account",bank).equals("Liburan"),"stable transaction keys");
        ok(new Growth.Stats(book,java.time.LocalDate.parse("2026-12-26"),7).category.equals("Lukisan"),"report uses renamed category");
        rejects(()->Catalog.delete(book,"category",cat),"retain historical category");
        rejects(()->Catalog.delete(book,"channel",method),"retain historical method");
        Catalog.save(book,"account",bank,"Liburan",true);
        Catalog.save(book,"category",cat,"Lukisan",true);
        Catalog.save(book,"channel",method,"NFC",true);
        ok(!Catalog.ids(book,"account",false).contains(bank)&&Catalog.ids(book,"account",true).contains(bank),"hide and retain archived wallet");
        JSONObject detected=FinanceLogic.notification("ShopeePay",bank,"Pembayaran berhasil","Rp12.500 ke toko","2026-12-26");
        ok(bank.equals(detected.getString("account")),"notification mapped to custom wallet");
        JSONObject recharge=FinanceLogic.notification("ShopeePay",bank,"Top up berhasil","Isi saldo Rp10.000","2026-12-26");
        ok(bank.equals(recharge.getString("dest"))&&FinanceLogic.UNKNOWN.equals(recharge.getString("account")),"custom wallet top up destination");
        preferences.getJSONArray("sources").getJSONObject(0).put("account",bank);
        JSONObject restored=BackupLogic.parse(new JSONObject(BackupLogic.archive(book,preferences).toString())).ledger;
        ok(Catalog.hidden(restored,"category",cat)&&Catalog.hidden(restored,"channel",method),"archive flags preserved");
        ok(Catalog.label(restored,"channel",method).equals("NFC"),"method preserved");
        ok(FinanceLogic.wallets(restored).get(bank)==0&&FinanceLogic.wallets(restored).get("Cash")==17500,"wallet balances preserved");
        Catalog.save(restored,"account",bank,"Liburan",false);
        ok(Catalog.ids(restored,"account",false).contains(bank),"restore archived wallet");
        restored.getJSONArray("transactions").put(FinanceLogic.json("id","t4","type","transfer","amount",400,"date","2026-12-26","category","Umum","note","","account","Cash","dest",bank));
        ok(FinanceLogic.wallets(restored).get(bank)==400,"custom destination balance");
        ok(Logic.totals(restored.getLong("opening"),restored.getJSONArray("transactions"),"2026-12-26")[0]==17500,"total preserved on transfer");
        for(String group:Catalog.GROUPS){
            String key=Catalog.save(book,group,null,"Tes",false);
            Catalog.delete(book,group,key);
            ok(!Catalog.known(book,group,key),"remove unused "+group);
        }
        rejects(()->BackupLogic.archive(ledger(),preferences),"source references missing wallet");
        restored.getJSONObject("catalog").getJSONObject("category").remove(cat);
        rejects(()->BackupLogic.archive(restored,preferences),"missing category reference");
        Catalog.save(book,"account","Cash","Tunai",false);
        ok(FinanceLogic.wallets(book).get("Cash")==17500&&Catalog.label(book,"account","Cash").equals("Tunai"),"built-in rename preserves balance");
        book.getJSONObject("catalog").getJSONObject("account").remove(bank);
        rejects(()->BackupLogic.archive(book,preferences),"missing custom wallet");
        System.out.println("TOTAL "+count+" passed");
    }
}
