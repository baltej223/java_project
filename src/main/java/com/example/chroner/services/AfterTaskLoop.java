package com.example.chroner.services;

import com.example.chroner.db.JobStore;
import com.example.chroner.db.TaskStore;
import com.example.chroner.domain.Job;

import java.time.Instant;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Turns a succeeded parent job into jobs for after_task children. */
public class AfterTaskLoop implements Runnable {
    private static final Logger LOG = Logger.getLogger(AfterTaskLoop.class.getName());

    private final JobStore jobs;
    private final TaskStore tasks;
    private final long intervalMs;
    private final int batch;

    public AfterTaskLoop(JobStore jobs, TaskStore tasks, long intervalMs, int batch) {
        this.jobs = jobs;
        this.tasks = tasks;
        this.intervalMs = intervalMs;
        this.batch = batch;
    }

    public int tick() {
        List<Job> succeeded = jobs.listSucceededUnprocessed(batch);
        int created = 0;
        for (Job job : succeeded) {
            created += tasks.enqueueAfterTasks(job.getTaskId(), job.getId(), Instant.now());
            jobs.markSuccessorsEnqueued(job);
        }
        return created;
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                int created = tick();
                if (created > 0) {
                    LOG.info("after-task jobs=" + created);
                }
                if (created < batch) {
                    Thread.sleep(intervalMs);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException ex) {
                LOG.log(Level.SEVERE, "after-task tick failed", ex);
                try {
                    Thread.sleep(intervalMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
