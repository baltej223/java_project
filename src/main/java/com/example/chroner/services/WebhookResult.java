package com.example.chroner.services;

public class WebhookResult {
    private final String jobId;
    private final String taskId;

    public WebhookResult(String jobId, String taskId) {
        this.jobId = jobId;
        this.taskId = taskId;
    }

    public String getJobId() {
        return jobId;
    }

    public String getTaskId() {
        return taskId;
    }
}
