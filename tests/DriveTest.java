package id.alexander.lifeos;

import java.io.*;
import java.util.*;
import org.json.*;
import static id.alexander.lifeos.DriveLogic.*;

public class DriveTest {
    static int n;
    /** Exercise the Android HTTP adapter on the JVM. This test process never opens a socket. */
    static class HttpDouble extends javax.net.ssl.HttpsURLConnection {
        static String name,mode="";
        static byte[] upload;
        static final java.util.List<String> calls=new ArrayList<>();
        final ByteArrayOutputStream request=new ByteArrayOutputStream();
        HttpDouble(java.net.URL u){super(u);}
        public void connect(){}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public String getCipherSuite(){return "test";}
        public java.security.cert.Certificate[] getLocalCertificates(){return null;}
        public java.security.cert.Certificate[] getServerCertificates(){return null;}
        public OutputStream getOutputStream(){return request;}
        public String getHeaderField(String key){
            return mode.equals("redirect")?"https://other.invalid/upload":"https://www.googleapis.com/upload/drive/v3/files?upload_id=test";
        }
        public int getResponseCode(){
            if(!"www.googleapis.com".equals(url.getHost())||!"Bearer fake".equals(getRequestProperty("Authorization"))||
               getInstanceFollowRedirects())throw new AssertionError("Wrong host, token or redirect policy");
            calls.add(method+" "+url.getPath());
            if(method.equals("POST")){
                JSONObject metadata=new JSONObject(new String(request.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                if(!metadata.getJSONArray("parents").getString(0).equals("appDataFolder"))throw new AssertionError();
                name=metadata.getString("name");
            }
            if(method.equals("PUT"))upload=request.toByteArray();
            return 200;
        }
        public InputStream getInputStream(){
            String response="{}";
            if(url.getPath().endsWith("/about"))response="{\"user\":{\"permissionId\":\"A\",\"emailAddress\":\"a@example.invalid\"}}";
            else if(url.getPath().endsWith("/f1"))return new ByteArrayInputStream(upload);
            else if(method.equals("GET")){
                if(!url.getQuery().contains("spaces=appDataFolder"))throw new AssertionError();
                if(mode.equals("incomplete"))response="{\"incompleteSearch\":true,\"files\":[]}";
                else if(!url.getQuery().contains("pageToken="))response="{\"nextPageToken\":\"next+token\",\"files\":[]}";
                else if(upload==null)response="{\"files\":[]}";
                else response="{\"files\":[{\"id\":\"f1\",\"createdTime\":\"2027-01-01T00:00:00Z\",\"name\":\""+name+"\"}]}";
            }
            return new ByteArrayInputStream(response.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
    static void http(byte[] data,byte[] k)throws Exception{
        java.net.URL.setURLStreamHandlerFactory(protocol->{
            if(!protocol.equals("https"))return null;
            return new java.net.URLStreamHandler(){
                protected java.net.URLConnection openConnection(java.net.URL url){return new HttpDouble(url);}
            };
        });
        DriveApi drive=new DriveApi("fake");
        ok(drive.owner.equals("A"),"account from Drive about");
        HttpDouble.mode="incomplete";
        fails(()->drive.list(),"partial list blocked");
        HttpDouble.mode="redirect";
        fails(()->drive.create("test",data),"reject upload outside Drive");
        HttpDouble.mode="";
        String id=publish(drive,drive.owner,ROOT,k,data);
        Revision saved=drive.list().get(0);
        ok(saved.id.equals(id),"second page reached");
        ok(decrypt(k,"A",saved.name,drive.download(saved)).ledger.has("dailyBudget"),"HTTP simulation upload verify restore");
        ok(HttpDouble.calls.contains("PUT /upload/drive/v3/files"),"upload PUT");
    }
    static void ok(boolean pass,String msg){
        if(!pass)throw new AssertionError(msg);
        n++;System.out.println("PASS "+msg);
    }
    interface Attempt {void run()throws Exception;}
    static void fails(Attempt a,String label)throws Exception{
        try{a.run();throw new AssertionError(label);}catch(Problem expected){ok(true,label);}
    }
    static class Fake implements Remote {
        List<Revision> rows=new ArrayList<>();
        Map<String,byte[]> bytes=new HashMap<>();
        boolean broken,offline,fork,badRead;
        int removed;
        public List<Revision> list()throws Exception{
            if(offline)throw new IOException();
            List<Revision> copy=new ArrayList<>(rows);Collections.reverse(copy);return copy;
        }
        public byte[] download(Revision r){
            byte[] out=bytes.get(r.file).clone();
            if(badRead)out[0]^=1;
            return out;
        }
        public void create(String name,byte[] data)throws Exception{
            String id=UUID.randomUUID().toString();
            Revision rev=new Revision(id,name,"2027-01-01T00:00:00Z");rows.add(rev);
            bytes.put(id,data.clone());
            if(broken)bytes.get(id)[0]^=1;
            if(fork)rows.add(new Revision("other","bl1.ffffffffffffffffffffffffffffffff."+rev.parent,rev.date));
        }
        public void remove(Revision r){rows.remove(r);bytes.remove(r.file);removed++;}
    }
    public static void main(String[] args)throws Exception{
        JSONObject ledger=BackupTest.ledger(),finance=BackupTest.finance();
        ledger.put("dailyBudget",new JSONObject().put("fund",2000000).put("day",1)
            .put("start","2027-01-01").put("end","2027-01-29").put("cap",false)
            .put("fixed",0).put("reserves",new JSONObject()));
        ledger.put("password","DONOTUPLOAD");finance.put("authToken","DONOTUPLOAD");
        byte[] data=payload(ledger,finance,null);String plain=new String(data,"UTF-8");
        ok(!plain.contains("DONOTUPLOAD")&&!plain.contains("Impor teks"),"no drafts or local credentials");
        ok(finance.getJSONArray("drafts").length()==1,"original drafts untouched");
        ok(Arrays.equals(data,payload(ledger,finance,null)),"stable snapshot");
        byte[] k=random(32);ok(Arrays.equals(k,code(encode(k))),"recovery code round trip");
        fails(()->code("abc"),"short code");
        fails(()->code("!"),"invalid alphabet");
        String owner="testA",name="bl1.11111111111111111111111111111111.root";
        byte[] cipher=encrypt(k,owner,name,data);
        ok(!new String(cipher,"UTF-8").contains("Catatan contoh"),"journal not exposed");
        ok(!Arrays.equals(cipher,encrypt(k,owner,name,data)),"fresh encryption");
        BackupLogic.Data restored=decrypt(k,owner,name,cipher);
        ok(restored.ledger.has("dailyBudget"),"v4 budget restored");
        ok(restored.finance.getJSONArray("drafts").length()==0,"drafts not restored");
        ok(restored.ledger.getJSONArray("transactions").getJSONObject(0).getInt("amount")==2500,"expense restored");
        ok(restored.ledger.getJSONObject("journal").getString("2026-12-26").equals("Catatan contoh"),"journal restored");
        ok(restored.finance.getString("mealTime1").equals("19:00"),"meal reminder restored");
        fails(()->decrypt(random(32),owner,name,cipher),"wrong recovery code");
        fails(()->decrypt(k,"testB",name,cipher),"foreign account");
        fails(()->decrypt(k,owner,name+"a",cipher),"renamed revision");
        for(int i:new int[]{0,12,59,60,72,cipher.length-1}){
            byte[] edit=cipher.clone();edit[i]^=1;
            fails(()->decrypt(k,owner,name,edit),"reject tampering "+i);
        }
        fails(()->decrypt(k,owner,name,new byte[0]),"empty file");
        fails(()->decrypt(k,owner,name,new byte[MAX+1]),"oversized file");
        fails(()->DriveApi.read(new ByteArrayInputStream(data),data.length-1),"bounded download");
        ok(DriveApi.read(new ByteArrayInputStream(data),data.length).length==data.length,"allowed size");
        ok(DriveApi.failure(503,"").retry&&DriveApi.failure(429,"").retry,"retry temporary failures");
        ok(!DriveApi.failure(401,"").retry&&!DriveApi.failure(403,"storageQuotaExceeded").retry,"stop on revoked or full");
        Fake remote=new Fake();
        String parent=ROOT;
        for(int i=0;i<11;i++)parent=publish(remote,owner,parent,k,data);
        ok(remote.rows.size()==7&&remote.removed==4,"retain seven copies");
        ok(head(chain(remote.list())).equals(parent),"clock independent head");
        fails(()->guard(owner,"testB",ROOT,new ArrayList<>()),"account switch");
        fails(()->publish(remote,owner,ROOT,k,data),"empty install never overwrites history");
        fails(()->publish(remote,owner,"stale",k,data),"outdated phone cannot write");
        fails(()->publish(new Fake(),owner,"lost",k,data),"missing history is not first run");
        String prior=parent;
        remote.badRead=true;
        fails(()->publish(remote,owner,prior,k,data),"corrupt previous head");
        remote.badRead=false;remote.broken=true;
        fails(()->publish(remote,owner,prior,k,data),"unverified upload");
        ok(remote.removed==4&&remote.rows.size()==8,"keep old history on invalid upload");
        Fake both=new Fake();both.fork=true;
        fails(()->publish(both,owner,ROOT,k,data),"concurrent writers");
        ok(both.rows.size()==2&&both.removed==0,"conflict preserves both");
        fails(()->new Revision("../","evil",""),"reject invalid path");
        fails(()->new Revision("file","bl2.11111111111111111111111111111111.root",""),"reject future format");
        Fake offline=new Fake();offline.offline=true;
        try{publish(offline,owner,ROOT,k,data);throw new AssertionError();}catch(IOException e){ok(offline.rows.isEmpty(),"offline is not empty");}
        http(data,k);
        System.out.println("TOTAL "+n+" passed");
    }
}
