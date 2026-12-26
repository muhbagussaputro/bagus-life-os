package id.alexander.lifeos;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){Reminders.scheduleAll(c,new Store(c));MealReminders.scheduleAll(c);}
}
