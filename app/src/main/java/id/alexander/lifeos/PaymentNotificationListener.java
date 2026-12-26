package id.alexander.lifeos;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.time.*;

/** Reads only explicitly enabled finance apps, stores only sanitized proposed ledger fields, never OTP/raw message. */
public class PaymentNotificationListener extends NotificationListenerService {
    static String value(Bundle b,String key){CharSequence s=b.getCharSequence(key);return s==null?"":s.toString();}
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null||!FinanceInbox.capture(this))return;
        JSONObject source=FinanceInbox.source(this,sbn.getPackageName());if(source==null)return;
        Notification n=sbn.getNotification();if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0||(n.flags&Notification.FLAG_ONGOING_EVENT)!=0)return;
        Bundle b=n.extras;if(b==null)return;
        String title=value(b,Notification.EXTRA_TITLE),message=value(b,Notification.EXTRA_BIG_TEXT);
        if(message.isEmpty())message=value(b,Notification.EXTRA_TEXT);
        if(message.isEmpty()&&title.isEmpty())return;
        if(title.length()+message.length()>4000)return;
        String day=Instant.ofEpochMilli(sbn.getPostTime()).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        JSONObject draft=FinanceLogic.notification(source.optString("label"),source.optString("account"),title,message,day);
        if(draft==null)return;
        // Only an irreversible hash + timestamp are retained for short-window dedup, never original contents or keys.
        String fingerprint=FinanceInbox.hash(sbn.getPackageName()+"|"+sbn.getKey()+"|"+title.trim()+"|"+message.trim());
        FinanceInbox.add(this,draft,fingerprint,true);
    }
}
