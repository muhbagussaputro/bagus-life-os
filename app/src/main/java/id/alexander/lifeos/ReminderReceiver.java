package id.alexander.lifeos;
import android.content.*;
import android.app.NotificationManager;
public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        String id=i.getStringExtra("id");if(id==null)return;
        if(Reminders.FIRE.equals(i.getAction()))Reminders.fire(c,id);
        else if(Reminders.MARK.equals(i.getAction())){
            Store s=new Store(c);String day=i.getStringExtra("day");
            if(day!=null&&s.habit(id)!=null)s.done(day,id,true);
            c.getSystemService(NotificationManager.class).cancel(id,1);
        }
    }
}
