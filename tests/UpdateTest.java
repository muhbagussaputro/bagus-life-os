package id.alexander.lifeos;
import org.json.*;
public class UpdateTest {
    static int count=0;
    static void ok(boolean v,String title){if(!v)throw new AssertionError(title);System.out.println("PASS "+title);count++;}
    interface Call{void run()throws Exception;}
    static void rejects(Call f,String title){try{f.run();throw new AssertionError("Accepted: "+title);}catch(Exception expected){ok(true,title);}}
    static JSONObject asset(String ver)throws Exception{return new JSONObject().put("id",123).put("size",64000).put("name","Bagus-Life-OS-v"+ver+".apk").put("state","uploaded").put("digest","sha256:"+"a".repeat(64));}
    static JSONObject release(String ver)throws Exception{return new JSONObject().put("tag_name","v"+ver).put("draft",false).put("prerelease",false).put("body","Changes").put("assets",new JSONArray().put(asset(ver)));}
    public static void main(String[] args)throws Exception{
        ok(UpdateLogic.compare("1.10.0","1.2.0")>0,"numeric semver");
        ok(UpdateLogic.compare("v1.2.0","1.2.0")==0,"v tag");
        rejects(()->UpdateLogic.version("1.2.0-beta"),"reject prerelease tag");
        rejects(()->UpdateLogic.version("1.02.0"),"reject noncanonical tag");
        UpdateLogic.Release r=UpdateLogic.parse(release("1.3.0"),"1.2.0");
        ok(r!=null&&r.version.equals("1.3.0")&&r.assetUrl().endsWith("/releases/assets/123"),"select exact release asset via fixed repo");
        ok(UpdateLogic.parse(release("1.2.0"),"1.2.0")==null,"same version");
        ok(UpdateLogic.parse(release("1.1.0"),"1.2.0")==null,"reject downgrade");
        ok(UpdateLogic.parse(release("1.3.0").put("draft",true),"1.2.0")==null,"ignore draft");
        ok(UpdateLogic.parse(release("1.3.0").put("prerelease",true),"1.2.0")==null,"ignore prerelease");
        rejects(()->UpdateLogic.parse(release("1.3.0").put("assets",new JSONArray()),"1.2.0"),"missing release APK");
        rejects(()->UpdateLogic.parse(release("1.3.0").put("assets",new JSONArray().put(asset("1.3.0")).put(asset("1.3.0"))),"1.2.0"),"duplicate assets");
        rejects(()->UpdateLogic.parse(release("1.3.0").put("assets",new JSONArray().put(asset("1.3.0").put("size",UpdateLogic.MAX_APK+1))),"1.2.0"),"reject oversized APK");
        rejects(()->UpdateLogic.parse(release("1.3.0").put("assets",new JSONArray().put(asset("1.3.0").put("digest","sha256:foo"))),"1.2.0"),"reject invalid digest");
        ok(UpdateLogic.allowed("https://release-assets.githubusercontent.com/path"),"allow GitHub content host");
        ok(!UpdateLogic.allowed("http://api.github.com/x"),"reject plaintext");
        ok(!UpdateLogic.allowed("https://api.github.com.evil.com/x"),"reject spoofed hostname");
        ok(!UpdateLogic.allowed("https://api.github.com@evil.com/x"),"reject userinfo spoof");
        ok(!UpdateLogic.allowed("https://api.github.com:8080/x"),"reject nonstandard port");
        ok(UpdateLogic.sendToken(UpdateLogic.API+"/releases/latest"),"token only to configured API");
        ok(!UpdateLogic.sendToken("https://release-assets.githubusercontent.com/path"),"no token on CDN redirect");
        ok(!UpdateLogic.sendToken("https://api.github.com/repos/other/repo/releases/latest"),"no token to other repo");
        ok(!UpdateLogic.sendToken(UpdateLogic.API+"/releases/latest?x=1"),"no token on API with query");
        ok(UpdateLogic.shaMatches(r.digest,"a".repeat(64)),"allow matching digest");
        ok(!UpdateLogic.shaMatches(r.digest,"b".repeat(64)),"reject checksum mismatch");
        System.out.println("TOTAL "+count+" passed");
    }
}
