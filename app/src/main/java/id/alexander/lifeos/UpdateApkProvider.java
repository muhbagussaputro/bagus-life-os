package id.alexander.lifeos;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public class UpdateApkProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File file(Uri u){
        if(!"/update.apk".equals(u.getPath())||u.getQuery()!=null)throw new SecurityException("Invalid update URI");
        return UpdateClient.readyFile(getContext());
    }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new SecurityException("Read-only");
        File f=file(u);try{UpdateClient.verify(getContext(),f,null);}catch(Exception e){throw new FileNotFoundException("APK verification failed");}
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri u){file(u);return "application/vnd.android.package-archive";}
    @Override public Cursor query(Uri u,String[] projection,String s,String[] args,String sort){File f=file(u);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] v=new Object[cols.length];for(int n=0;n<cols.length;n++){if(OpenableColumns.DISPLAY_NAME.equals(cols[n]))v[n]="Bagus-Life-OS-update.apk";else if(OpenableColumns.SIZE.equals(cols[n]))v[n]=f.length();}c.addRow(v);return c;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
