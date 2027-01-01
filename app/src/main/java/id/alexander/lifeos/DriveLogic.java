package id.alexander.lifeos;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** No Android dependencies. Remote files are immutable revisions, never overwritten. */
final class DriveLogic {
    static final int MAX=BackupLogic.LIMIT+96;
    static final SecureRandom RNG=new SecureRandom();
    static final String ROOT="root";
    static final class Problem extends IOException {
        final boolean retry;
        Problem(String message){this(message,false);}
        Problem(String message,boolean retry){super(message);this.retry=retry;}
    }
    static byte[] random(int n){byte[] a=new byte[n];RNG.nextBytes(a);return a;}
    static String encode(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] code(String text)throws Problem{
        try{
            String s=text.trim();byte[] k=Base64.getUrlDecoder().decode(s);
            if(k.length==32&&s.equals(encode(k)))return k;
        }catch(IllegalArgumentException ignored){}
        throw new Problem("Periksa kode pemulihan 43 karakter.");
    }
    static byte[] payload(JSONObject ledger,JSONObject finance,JSONObject prices)throws Exception{
        JSONObject safe=BackupLogic.copyFields(finance,"mealTime0","mealEnabled0","mealTime1","mealEnabled1","mealNoCost","sources");
        safe.put("drafts",new JSONArray());
        JSONObject doc=BackupLogic.archive(ledger,safe,prices);
        doc.remove("created"); // Repeated reads of unchanged user data must not schedule uploads.
        byte[] b=doc.toString().getBytes(UTF_8);
        if(b.length>BackupLogic.LIMIT)throw new Problem("Data melebihi batas 8 MB. Tidak ada yang dipotong.");
        return b;
    }
    static String hash(byte[] b)throws Exception{return encode(MessageDigest.getInstance("SHA-256").digest(b));}
    static byte[] seal(SecretKey key,String aad,byte[] value)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key);
        byte[] iv=c.getIV();if(iv.length!=12)throw new GeneralSecurityException();
        c.updateAAD(aad.getBytes(UTF_8));
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(iv);out.write(c.doFinal(value));return out.toByteArray();
    }
    static byte[] open(SecretKey key,String aad,byte[] value)throws Exception{
        if(value.length<28||value.length>MAX)throw new GeneralSecurityException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,value,0,12));
        c.updateAAD(aad.getBytes(UTF_8));return c.doFinal(value,12,value.length-12);
    }
    static String binding(String owner,String name){return "lifeos/1/"+owner+"/"+name;}
    static byte[] encrypt(byte[] recovery,String owner,String name,byte[] data)throws Exception{
        if(data.length>BackupLogic.LIMIT||recovery.length!=32)throw new GeneralSecurityException();
        byte[] key=random(32);
        String aad=binding(owner,name);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(seal(new SecretKeySpec(recovery,"AES"),"wrap/"+aad,key));
        out.write(seal(new SecretKeySpec(key,"AES"),aad,data));return out.toByteArray();
    }
    static BackupLogic.Data decrypt(byte[] recovery,String owner,String name,byte[] file)throws Problem{
        try{
            if(file.length<88||file.length>MAX||recovery.length!=32)throw new GeneralSecurityException();
            String aad=binding(owner,name);
            byte[] key=open(new SecretKeySpec(recovery,"AES"),"wrap/"+aad,Arrays.copyOf(file,60));
            byte[] plain=open(new SecretKeySpec(key,"AES"),aad,Arrays.copyOfRange(file,60,file.length));
            if(plain.length>BackupLogic.LIMIT)throw new GeneralSecurityException();
            JSONObject doc=new JSONObject(new String(plain,UTF_8));
            if(!doc.has("format")||doc.getJSONObject("finance").getJSONArray("drafts").length()!=0)
                throw new GeneralSecurityException();
            return BackupLogic.parse(doc);
        }catch(Exception e){throw new Problem("Kode tidak cocok atau salinan tidak valid. Pilih versi lain.");}
    }

    static final class Revision {
        final String file,name,id,parent,date;
        Revision(String file,String name,String date)throws Problem{
            if(!file.matches("[A-Za-z0-9_-]+")||!name.matches("bl1[.][a-f0-9]{32}[.](root|[a-f0-9]{32})"))
                throw new Problem("Versi Drive tidak dikenal. Periksa pembaruan aplikasi.");
            try{java.time.Instant.parse(date);}catch(Exception e){throw new Problem("Tanggal salinan Drive tidak valid.");}
            this.file=file;this.name=name;this.date=date;
            String[] parts=name.split("[.]");id=parts[1];parent=parts[2];
        }
    }
    // Only a single unbroken chain can advance. Neither client clocks nor list order decide.
    static List<Revision> chain(List<Revision> all)throws Problem{
        Map<String,Revision> index=new HashMap<>();
        Set<String> parents=new HashSet<>();
        Problem conflict=new Problem("Riwayat Drive bercabang. Pencadangan dijeda agar kedua versi tetap aman.");
        for(Revision r:all)if(index.put(r.id,r)!=null||!parents.add(r.parent))throw conflict;
        List<Revision> out=new ArrayList<>();
        for(Revision r:all)if(!parents.contains(r.id)){
            if(!out.isEmpty())throw conflict;
            while(r!=null){
                if(out.size()>=all.size())throw conflict;
                out.add(r);r=index.get(r.parent);
            }
        }
        if(out.size()!=all.size())throw conflict;
        return out;
    }
    static String head(List<Revision> ordered){return ordered.isEmpty()?ROOT:ordered.get(0).id;}
    static void guard(String bound,String actual,String previous,List<Revision> ordered)throws Problem{
        if(actual.isEmpty()||!actual.equals(bound))throw new Problem("Akun Drive berbeda. Sambungkan akun asal.");
        if(!head(ordered).equals(previous))throw new Problem("Versi Drive berubah atau hilang. Periksa cadangan sebelum melanjutkan.");
    }
    interface Remote {
        List<Revision> list()throws Exception;
        byte[] download(Revision r)throws Exception;
        void create(String name,byte[] data)throws Exception;
        void remove(Revision r)throws Exception;
    }
    static String publish(Remote remote,String owner,String expected,byte[] code,byte[] data)throws Exception{
        List<Revision> before=chain(remote.list());
        if(owner.isEmpty()||!head(before).equals(expected))throw new Problem("Perubahan di Drive terdeteksi. Unggahan dihentikan.");
        if(!before.isEmpty()){
            Revision prev=before.get(0);
            decrypt(code,owner,prev.name,remote.download(prev));
        }
        String id=UUID.randomUUID().toString().replace("-","");
        String name="bl1."+id+"."+expected;
        byte[] encrypted=encrypt(code,owner,name,data);
        remote.create(name,encrypted);
        List<Revision> after=chain(remote.list());
        if(!id.equals(head(after))||after.size()!=before.size()+1)
            throw new Problem("Unggahan belum terverifikasi. Periksa Drive.");
        Revision newest=after.get(0);
        byte[] check=remote.download(newest);
        if(!Arrays.equals(encrypted,check))throw new Problem("Verifikasi unggahan gagal.");
        decrypt(code,owner,newest.name,check);
        for(int j=after.size()-1;j>=7;j--){
            try{
                List<Revision> still=chain(remote.list());
                if(!head(still).equals(id)||still.size()<=7||!still.get(still.size()-1).file.equals(after.get(j).file))break;
                remote.remove(after.get(j));
            }catch(Exception ignored){break;} // cleanup cannot invalidate a verified backup
        }
        return id;
    }
}
