package id.alexander.lifeos;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static id.alexander.lifeos.DriveLogic.*;

/** Each instance lives for one operation. Never log tokens, upload URLs or API responses. */
final class DriveApi implements Remote {
    static final String SCOPE="https://www.googleapis.com/auth/drive.appdata";
    private static final String API="https://www.googleapis.com/drive/v3/";
    private final String token;
    final String owner,email;
    DriveApi(String token)throws Exception{
        if(token==null||token.isEmpty())throw new Problem("Sambungkan kembali akun Google.");
        this.token=token;
        JSONObject me=json(API+"about?fields=user(permissionId,emailAddress)").getJSONObject("user");
        email=me.getString("emailAddress");
        owner=me.getString("permissionId");
        if(owner.isEmpty()||email.isEmpty())throw new Problem("Akun Drive tidak dapat diverifikasi.");
    }
    private JSONObject json(String url)throws Exception{
        return new JSONObject(new String(request("GET",url,null,false,1_000_000),UTF_8));
    }
    static byte[] read(InputStream in,int limit)throws IOException{
        try(InputStream stream=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];int n;
            while((n=stream.read(buf))!=-1){
                if(n>limit-out.size())throw new Problem("Ukuran respons Drive melebihi batas.");
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    static Problem failure(int status,String body){
        if(status==401)return new Problem("Sambungkan kembali akun Google.");
        if(status==507||body.contains("storageQuotaExceeded"))return new Problem("Drive penuh. Kosongkan ruang dan coba lagi.");
        if(status==429||status>=500||body.contains("rateLimitExceeded")||body.contains("userRateLimitExceeded"))
            return new Problem("Drive sedang sibuk. Akan dicoba lagi.",true);
        return new Problem("Drive tidak dapat diakses. Periksa izin lalu coba lagi.");
    }
    private byte[] request(String method,String address,byte[] body,boolean start,int limit)throws Exception{
        URL url=new URL(address);
        if(!"https".equals(url.getProtocol())||!"www.googleapis.com".equals(url.getHost())||
           url.getUserInfo()!=null||url.getPort()!=-1)throw new Problem("Alamat Drive tidak valid.");
        HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
        try{
            conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
            conn.setConnectTimeout(15000);conn.setReadTimeout(45000);conn.setRequestMethod(method);
            conn.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){
                conn.setDoOutput(true);conn.setFixedLengthStreamingMode(body.length);
                conn.setRequestProperty("Content-Type",start?"application/json; charset=UTF-8":"application/octet-stream");
                if(start)conn.setRequestProperty("X-Upload-Content-Type","application/octet-stream");
                try(OutputStream os=conn.getOutputStream()){os.write(body);}
            }
            int status=conn.getResponseCode();
            if(status<200||status>=300){
                InputStream err=conn.getErrorStream();
                throw failure(status,err==null?"":new String(read(err,32768),UTF_8));
            }
            if(start){
                String next=conn.getHeaderField("Location");
                if(next==null||!next.startsWith("https://www.googleapis.com/upload/drive/v3/files?"))
                    throw new Problem("Alamat unggahan Drive tidak valid.");
                return next.getBytes(UTF_8);
            }
            return status==204?new byte[0]:read(conn.getInputStream(),limit);
        }finally{conn.disconnect();}
    }
    public List<Revision> list()throws Exception{
        List<Revision> out=new ArrayList<>();
        String page=""; Set<String> seen=new HashSet<>();
        do{
            if(!seen.add(page)||seen.size()>100)throw new Problem("Daftar Drive belum lengkap.");
            JSONObject res=json(API+"files?spaces=appDataFolder&q=trashed%3Dfalse&pageSize=100&fields=nextPageToken,incompleteSearch,files(id,name,createdTime)"+
                (page.isEmpty()?"":"&pageToken="+URLEncoder.encode(page,"UTF-8")));
            if(res.optBoolean("incompleteSearch"))throw new Problem("Daftar Drive belum lengkap.");
            JSONArray files=res.getJSONArray("files");
            for(int i=0;i<files.length();i++){
                JSONObject f=files.getJSONObject(i);
                out.add(new Revision(f.getString("id"),f.getString("name"),f.getString("createdTime")));
            }
            page=res.optString("nextPageToken","");
        }while(!page.isEmpty());
        return out;
    }
    public byte[] download(Revision r)throws Exception{return request("GET",API+"files/"+r.file+"?alt=media",null,false,MAX);}
    public void create(String name,byte[] data)throws Exception{
        JSONObject meta=new JSONObject().put("name",name).put("parents",new JSONArray().put("appDataFolder"));
        String url=new String(request("POST","https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable",
            meta.toString().getBytes(UTF_8),true,0),UTF_8);
        request("PUT",url,data,false,65536);
    }
    public void remove(Revision r)throws Exception{request("DELETE",API+"files/"+r.file,null,false,2048);}
}
