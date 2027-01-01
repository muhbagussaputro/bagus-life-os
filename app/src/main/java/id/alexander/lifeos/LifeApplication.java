package id.alexander.lifeos;

import android.app.Application;
import android.content.SharedPreferences;

public final class LifeApplication extends Application {
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(p,k)->{
        if("data".equals(k)||"sources".equals(k)||(k!=null&&k.startsWith("meal")))DriveSync.changed(this);
    };
    @Override public void onCreate(){
        super.onCreate();
        if(DriveSync.prefs(this).getBoolean("restoring",false)){
            DriveSync.pause(this);
            try{
                BackupStore.rollback(this);
                DriveSync.prefs(this).edit().remove("restoring").putString("status","Pemulihan terputus. Data sebelumnya dikembalikan.").commit();
            }catch(Exception e){
                DriveSync.prefs(this).edit().putString("status","Pemulihan terputus. Periksa salinan sebelum impor.").commit();
            }
        }
        getSharedPreferences("lifeos",0).registerOnSharedPreferenceChangeListener(changed);
        FinanceInbox.prefs(this).registerOnSharedPreferenceChangeListener(changed);
        PriceStore.prefs(this).registerOnSharedPreferenceChangeListener(changed);
    }
}
