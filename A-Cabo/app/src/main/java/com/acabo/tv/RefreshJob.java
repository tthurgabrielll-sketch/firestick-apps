package com.acabo.tv;
import android.app.job.*;
import android.content.*;
import java.util.concurrent.*;

public final class RefreshJob extends JobService {
    static final int ID=501;
    private ExecutorService executor;
    private Future<?> task;
    static void schedule(Context c){
        JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(js==null)return;
        for(JobInfo j:js.getAllPendingJobs())if(j.getId()==ID)return;
        js.schedule(new JobInfo.Builder(ID,new ComponentName(c,RefreshJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(8*60*60*1000L).setPersisted(true).build());
    }
    @Override public boolean onStartJob(JobParameters p){
        executor=Executors.newSingleThreadExecutor();
        task=executor.submit(()->{boolean retry=false;try {
            Hub hub=new Hub(this);hub.refresh(true);hub.check(true);Catalog c=new Catalog(this);c.paths(true);
            String last=c.lastPath();c.load(last,true);
            if(!last.equals("countries/br.m3u"))c.load("countries/br.m3u",true);
            if(!last.equals("index.m3u"))c.load("index.m3u",true);
        }catch(Exception e){retry=true;}finally{jobFinished(p,retry);executor.shutdown();}});
        return true;
    }
    @Override public boolean onStopJob(JobParameters p){if(task!=null)task.cancel(true);if(executor!=null)executor.shutdownNow();return true;}
}
