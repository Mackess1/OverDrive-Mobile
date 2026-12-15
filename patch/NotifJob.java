package com.overdrive.remote.alive;

import android.app.job.JobParameters;
import android.app.job.JobService;

import com.overdrive.remote.CarRepo;

/** Every 15 minutes: fetch the car's state; Notif.onSnapshot then raises any alerts. */
public final class NotifJob extends JobService {
    @Override public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() { public void run() {
            try { CarRepo.INSTANCE.refreshBlocking(NotifJob.this); } catch (Throwable ignored) {}
            jobFinished(params, false);
        } }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
