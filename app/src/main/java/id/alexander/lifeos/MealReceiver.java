package id.alexander.lifeos;
import android.content.*;
public class MealReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        int slot=i.getIntExtra("slot",-1);String day=i.getStringExtra("day");if(slot<0||slot>=2||day==null)return;
        if(MealReminders.ACTION.equals(i.getAction()))MealReminders.fire(c,slot,day);
        else if(MealReminders.SKIP.equals(i.getAction())&&Logic.today().equals(day)){MealReminders.setMarked(c,day,slot,true);Reminders.refresh(c);}
    }
}
