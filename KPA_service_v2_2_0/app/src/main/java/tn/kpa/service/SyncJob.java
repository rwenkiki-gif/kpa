package tn.kpa.service;

import android.app.job.*;
import android.content.*;

/** مزامنة دورية حتى والتطبيق مسكر (تقريبا كل ربع ساعة، حسب النظام). */
public class SyncJob extends JobService {
  static void schedule(Context c) {
    JobScheduler s = c.getSystemService(JobScheduler.class);
    if (s.getPendingJob(1) != null) return;
    s.schedule(new JobInfo.Builder(1, new ComponentName(c, SyncJob.class))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60 * 1000).setPersisted(true).build());
  }
  @Override public boolean onStartJob(JobParameters j) {
    Sync.run(getApplicationContext(), false);
    new android.os.Handler(getMainLooper()).postDelayed(() -> jobFinished(j, false), 30000);
    return true;
  }
  @Override public boolean onStopJob(JobParameters j) { return false; }
}
