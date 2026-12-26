package id.alexander.lifeos;
import android.content.*;

public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        String id=i.getStringExtra("id");
        if(id!=null)Reminders.handle(c,i.getAction(),id,i.getStringExtra("day"));
    }
}
