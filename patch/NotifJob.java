package com.overdrive.remote.alive;

import android.app.job.JobParameters;
import android.app.job.JobService;

import com.overdrive.remote.CarRepo;

/** Every 15 minutes, or 5 while something is going on: fetch the car's state; Notif then raises any alerts. */
public final class NotifJob extends JobService {
    /** The 5-minute check is running, and whether it wants another after it. Its job can't be replaced until it ends. */
    static volatile boolean soonRunning, again;

    @Override public boolean onStartJob(final JobParameters params) {
        final boolean isSoon = params.getJobId() == Notif.JOB_ID + 1;
        if (isSoon) { again = false; soonRunning = true; }
        new Thread(new Runnable() { public void run() {
            try { CarRepo.INSTANCE.refreshBlocking(NotifJob.this); } catch (Throwable noAnswer) { Notif.unreachable(NotifJob.this); }
            try { Notif.checkSentry(NotifJob.this, 20); } catch (Throwable ignored) {}
            jobFinished(params, false);
            if (isSoon) { soonRunning = false; if (again) Notif.scheduleSoon(NotifJob.this); }
        } }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (params.getJobId() == Notif.JOB_ID + 1) soonRunning = false;
        return true;
    }
}
