package id.alexander.lifeos;
import android.content.*;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        Reminders.scheduleAll(c,new Store(c));MealReminders.scheduleAll(c);
        AssetReminder.schedule(c);PriceClient.schedule(c,true);
        if(!FocusService.enabled(c))return;
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){
            if(Settings.canDrawOverlays(c))FocusService.enable(c);
            else FocusService.disable(c);
        }
    }
}
