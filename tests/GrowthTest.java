package id.alexander.lifeos;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.json.*;
public class GrowthTest {
 static int n;
 static void ok(boolean b){if(!b)throw new AssertionError(n);n++;}
 public static void main(String[] args)throws Exception{
  String f=Files.readString(Path.of("app/src/main/assets/inspirasi.txt"));
  List<String[]> all=Growth.parse(f);LocalDate d=LocalDate.of(2028,2,29);
  ok(all.size()==24);Set<String> unique=new HashSet<>();
  for(int i=0;i<24;i++)unique.add(Growth.daily(all,15,d.plusDays(i))[2]);
  ok(unique.size()==24);
  for(int mask=1;mask<16;mask++)for(int i=0;i<30;i++){
   String[] q=Growth.daily(all,mask,d.plusDays(i));ok((mask&(1<<Arrays.asList(Growth.topics).indexOf(q[0])))!=0);
  }
  try{Growth.parse(f+"a|b|c|d");throw new AssertionError();}catch(IllegalArgumentException expected){ok(true);}
  JSONObject data=BackupTest.ledger().put("interests",5);
  ok(BackupLogic.parse(BackupLogic.archive(data,BackupTest.finance())).ledger.getInt("interests")==5);
  LocalDate day=LocalDate.of(2026,12,26);
  Growth.Stats s=new Growth.Stats(data,day.plusDays(364),365);
  ok(s.spent==2500&&s.active==1&&s.journal==1&&s.biggest==2500);
  ok(new Growth.Stats(data,day.plusDays(365),365).spent==0);
  ok(new Growth.Stats(data,day.minusDays(1),7).active==0);
  data.getJSONArray("transactions").put(new JSONObject().put("date",day.toString()).put("type","transfer").put("amount",9000));
  ok(new Growth.Stats(data,day,7).spent==2500);
  System.out.println("TOTAL "+n+" passed");
 }
}
