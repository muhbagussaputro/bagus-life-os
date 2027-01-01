package id.alexander.lifeos;

import android.app.job.*;
import java.util.concurrent.ConcurrentHashMap;

public final class DriveJob extends JobService {
    private final ConcurrentHashMap<Integer,JobParameters> active=new ConcurrentHashMap<>();
    @Override public boolean onStartJob(JobParameters p){
        active.put(p.getJobId(),p);
        DriveSync.QUEUE.execute(()->{
            if(active.get(p.getJobId())!=p)return;
            boolean retry=DriveSync.sync(getApplicationContext());
            if(active.remove(p.getJobId(),p))jobFinished(p,retry);
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters p){
        active.remove(p.getJobId(),p);return true;
    }
}
