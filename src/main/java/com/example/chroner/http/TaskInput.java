package com.example.chroner.http;

import com.example.chroner.domain.Priority;
import com.example.chroner.domain.RequestSpec;
import com.example.chroner.domain.RetryPolicy;
import com.example.chroner.domain.StepType;
import com.example.chroner.domain.Task;
import com.example.chroner.domain.TriggerType;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** The JSON body of POST/PUT /tasks. */
public class TaskInput {
    private String name;
    private String cron;
    private Instant at;
    private String timezone = "UTC";
    private Priority priority = Priority.NORMAL;
    private RequestSpec request = new RequestSpec();
    private int timeoutMs;
    private RetryPolicy retry = new RetryPolicy();
    private boolean preserveSecrets;
    private TriggerType triggerType = TriggerType.CRON;
    private String afterTaskId;
    private StepType stepType = StepType.HTTP;
    private Map<String, Object> stepConfig = new LinkedHashMap<>();

    public Task toTask() {
        Task task = new Task();
        task.setName(name);
        task.setCron(cron == null ? "" : cron);
        task.setAt(at);
        task.setTimezone(timezone);
        task.setPriority(priority);
        task.setRequest(request);
        task.setTimeoutMs(timeoutMs);
        task.setRetry(retry);
        task.setTriggerType(triggerType);
        task.setAfterTaskId(afterTaskId);
        task.setStepType(stepType);
        task.setStepConfig(stepConfig);
        return task;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCron() {
        return cron;
    }

    public void setCron(String cron) {
        this.cron = cron;
    }

    public Instant getAt() {
        return at;
    }

    public void setAt(Instant at) {
        this.at = at;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public RequestSpec getRequest() {
        return request;
    }

    public void setRequest(RequestSpec request) {
        this.request = request;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public RetryPolicy getRetry() {
        return retry;
    }

    public boolean isPreserveSecrets() {
        return preserveSecrets;
    }

    public void setPreserveSecrets(boolean preserveSecrets) {
        this.preserveSecrets = preserveSecrets;
    }

    public TriggerType getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(TriggerType triggerType) {
        this.triggerType = triggerType;
    }

    public String getAfterTaskId() {
        return afterTaskId;
    }

    public void setAfterTaskId(String afterTaskId) {
        this.afterTaskId = afterTaskId;
    }

    public StepType getStepType() {
        return stepType;
    }

    public void setStepType(StepType stepType) {
        this.stepType = stepType;
    }

    public Map<String, Object> getStepConfig() {
        return stepConfig;
    }

    public void setStepConfig(Map<String, Object> stepConfig) {
        this.stepConfig = stepConfig == null ? new LinkedHashMap<>() : stepConfig;
    }

    public void setRetry(RetryPolicy retry) {
        this.retry = retry;
    }
}
