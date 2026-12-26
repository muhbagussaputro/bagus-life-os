package id.alexander.lifeos;
import android.app.job.*;
import java.util.concurrent.atomic.AtomicBoolean;
public class UpdateJob extends JobService {
    private volatile AtomicBoolean run;
    @Override public boolean onStartJob(JobParameters p){
        AtomicBoolean active=new AtomicBoolean(true);run=active;
        new Thread(()->{
            try{if(UpdateClient.auto(this)){UpdateLogic.Release r=UpdateClient.check(this);if(active.get())UpdateClient.notifyAvailable(this,r);}}
            catch(Exception ignored){}
            finally{if(active.getAndSet(false))jobFinished(p,false);}
        },"lifeos-auto-update").start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){if(run!=null)run.set(false);return false;}
}
