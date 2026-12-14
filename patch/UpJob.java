package com.overdrive.remote.alive;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** The once-a-day update check. */
public final class UpJob extends JobService {
    @Override public boolean onStartJob(final JobParameters params) {
        Tr.init(this);
        new Thread(new Runnable() { public void run() {
            try { Up.backgroundCheck(UpJob.this); } catch (Throwable ignored) {}
            jobFinished(params, false);
        } }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
