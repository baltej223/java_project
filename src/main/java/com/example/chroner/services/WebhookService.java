package com.example.chroner.services;

import com.example.chroner.db.TaskStore;
import com.example.chroner.domain.Job;
import com.example.chroner.domain.NotFoundException;
import com.example.chroner.domain.Task;
import com.example.chroner.domain.TaskStatus;
import com.example.chroner.domain.TriggerType;
import com.example.chroner.domain.UnauthorizedException;
import com.example.chroner.security.WebhookSigner;

import java.time.Instant;

/** Verifies a webhook signature and creates one job for the task. */
public class WebhookService {
    private final TaskStore tasks;
    private final WebhookSigner signer;

    public WebhookService(TaskStore tasks, WebhookSigner signer) {
        this.tasks = tasks;
        this.signer = signer;
    }

    public WebhookResult trigger(String taskId, byte[] body, String signature) {
        Task task;
        try {
            task = tasks.getById(taskId);
        } catch (NotFoundException ex) {
            throw new NotFoundException("webhook not found");
        }
        if (task.getTriggerType() != TriggerType.WEBHOOK
                || task.getStatus() != TaskStatus.ACTIVE) {
            throw new NotFoundException("webhook not found");
        }
        if (!signer.verify(signer.secret(task.getId()), body, signature)) {
            throw new UnauthorizedException("invalid webhook signature");
        }
        Job job = task.newJob(Instant.now());
        job.setPayload(new String(body, java.nio.charset.StandardCharsets.UTF_8));
        tasks.enqueueJob(task, job);
        return new WebhookResult(job.getId(), task.getId());
    }
}
