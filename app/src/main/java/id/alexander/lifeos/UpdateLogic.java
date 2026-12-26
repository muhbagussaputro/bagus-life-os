package id.alexander.lifeos;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.*;

final class UpdateLogic {
    static final String REPO="muhbagussaputro/bagus-life-os";
    static final String API="https://api.github.com/repos/"+REPO;
    static final long MAX_APK=50L*1024*1024;
    static final class Release {
        final String version,notes,digest;
        final long id,size;
        Release(String v,String n,String d,long i,long s){version=v;notes=n;digest=d;id=i;size=s;}
        String assetUrl(){return API+"/releases/assets/"+id;}
    }
    static int[] version(String value) {
        Matcher m=Pattern.compile("^v?(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})$").matcher(value==null?"":value);
        if(!m.matches())throw new IllegalArgumentException("Versi rilis tidak valid.");
        return new int[]{Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3))};
    }
    static int compare(String a,String b){int[] x=version(a),y=version(b);for(int i=0;i<3;i++)if(x[i]!=y[i])return Integer.compare(x[i],y[i]);return 0;}
    static Release parse(JSONObject data,String installed) throws Exception {
        if(data.optBoolean("draft")||data.optBoolean("prerelease"))return null;
        String tag=data.getString("tag_name");if(compare(tag,installed)<=0)return null;
        String ver=tag.startsWith("v")?tag.substring(1):tag;
        JSONArray assets=data.getJSONArray("assets");Release chosen=null;
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);
            if(!("Bagus-Life-OS-v"+ver+".apk").equals(a.optString("name")))continue;
            if(chosen!=null)throw new Exception("Aset rilis ganda.");
            long id=a.optLong("id"),size=a.optLong("size");
            String digest=a.optString("digest","");
            if("null".equals(digest))digest="";
            if(id<=0||size<=0||size>MAX_APK||!"uploaded".equals(a.optString("state")))throw new Exception("Aset APK belum siap atau terlalu besar.");
            if(!digest.isEmpty()&&!digest.matches("sha256:[a-fA-F0-9]{64}"))throw new Exception("Checksum rilis tidak valid.");
            String notes=data.optString("body","");
            if(notes.length()>1500)notes=notes.substring(0,1500)+"…";
            chosen=new Release(ver,notes,digest.toLowerCase(Locale.ROOT),id,size);
        }
        if(chosen==null)throw new Exception("Rilis belum berisi APK Bagus Life OS yang sesuai.");
        return chosen;
    }
    static boolean allowed(String url){
        try{
            URI u=new URI(url);String host=u.getHost();
            return "https".equalsIgnoreCase(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&host!=null&&
                (host.equalsIgnoreCase("api.github.com")||host.equalsIgnoreCase("github.com")||host.toLowerCase(Locale.ROOT).endsWith(".githubusercontent.com"));
        }catch(Exception e){return false;}
    }
    static boolean sendToken(String url){
        try{URI u=new URI(url);return allowed(url)&&"api.github.com".equalsIgnoreCase(u.getHost())&&u.getPath().startsWith("/repos/"+REPO+"/")&&u.getRawQuery()==null;}
        catch(Exception e){return false;}
    }
    static boolean shaMatches(String digest,String actual){return digest.isEmpty()||digest.equalsIgnoreCase("sha256:"+actual);}
}
