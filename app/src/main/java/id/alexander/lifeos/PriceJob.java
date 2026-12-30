package id.alexander.lifeos;
import android.app.job.*;
import java.util.concurrent.atomic.AtomicBoolean;
public class PriceJob extends JobService {
    private volatile AtomicBoolean run;
    @Override public boolean onStartJob(JobParameters p){
        if(!PriceStore.online(this))return false;
        AtomicBoolean active=new AtomicBoolean(true);run=active;
        PriceClient.refresh(this,()->{
            if(!active.getAndSet(false))return;
            jobFinished(p,false);PriceClient.schedule(this,true);
        });
        return true;
    }
    // Android stopped the job early. The next one is planned; opening the app also catches up.
    @Override public boolean onStopJob(JobParameters p){
        AtomicBoolean active=run;if(active!=null&&active.getAndSet(false))return true;
        return false;
    }
}
