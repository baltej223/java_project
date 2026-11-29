package com.example.chroner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class Task {
    private static final Set<String> ALLOWED_METHODS =
            Set.of("GET", "POST", "PUT", "PATCH", "DELETE");

    private String id;
    private String tenantId;
    private String name = "";
    private String cron = "";
    private String timezone = "UTC";
    private Instant at;
    private Priority priority = Priority.NORMAL;
    private RequestSpec request = new RequestSpec();
    private int timeoutMs;
    private RetryPolicy retry = new RetryPolicy();
    private TaskStatus status = TaskStatus.ACTIVE;
    private TriggerType triggerType = TriggerType.CRON;
    private String afterTaskId;
    private StepType stepType = StepType.HTTP;
    private Map<String, Object> stepConfig = new LinkedHashMap<>();
    private Instant nextRunAt;

    @JsonIgnore
    private String idempotencyKey;

    private int version;
    private Instant createdAt;
    private Instant updatedAt;

    public Task() {
    }

    /** Fills defaults and validates. Call before saving. */
    public void normalize() {
        name = name == null ? "" : name.trim();
        if (name.isEmpty() || name.length() > 255) {
            throw new DomainException("name is required (max 255 chars)");
        }

        if (triggerType == null) {
            triggerType = TriggerType.CRON;
        }
        cron = cron == null ? "" : cron.trim();
        if (!cron.isEmpty() && at != null) {
            throw new DomainException("set cron or at, not both");
        }
        if (triggerType != TriggerType.CRON) {
            if (!cron.isEmpty() || at != null) {
                throw new DomainException(
                        "cron and at are only valid with the cron trigger");
            }
        } else {
            afterTaskId = null;
        }
        if (triggerType == TriggerType.AFTER_TASK) {
            if (afterTaskId == null || afterTaskId.isBlank()) {
                throw new DomainException("after_task trigger requires after_task_id");
            }
            afterTaskId = afterTaskId.trim();
        }

        timezone = timezone == null || timezone.isBlank() ? "UTC" : timezone.trim();
        try {
            ZoneId.of(timezone);
        } catch (RuntimeException ex) {
            throw new DomainException("unknown timezone \"" + timezone + "\"");
        }

        if (!cron.isEmpty()) {
            CronSchedule.validate(cron);
        }

        if (priority == null) {
            priority = Priority.NORMAL;
        }

        if (stepType == null) {
            stepType = StepType.HTTP;
        }
        if (stepConfig == null) {
            stepConfig = new LinkedHashMap<>();
        }
        if (request == null) {
            request = new RequestSpec();
        }
        request.setMethod(request.getMethod() == null
                ? "POST"
                : request.getMethod().trim().toUpperCase(Locale.ROOT));
        if (request.getMethod().isEmpty()) {
            request.setMethod("POST");
        }
        if (!ALLOWED_METHODS.contains(request.getMethod())) {
            throw new DomainException("method \"" + request.getMethod() + "\" not allowed");
        }
        if (request.getHeaders() == null) {
            request.setHeaders(new LinkedHashMap<>());
        }
        if (request.getBody() == null) {
            request.setBody("");
        }

        String url = request.getUrl() == null ? "" : request.getUrl();
        if (stepType == StepType.HTTP) {
            if (url.length() > 2048) {
                throw new DomainException("url must be an absolute http(s) URL");
            }
            try {
                URI uri = new URI(url);
                String scheme = uri.getScheme();
                if (scheme == null
                        || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                        || uri.getHost() == null) {
                    throw new DomainException("url must be an absolute http(s) URL");
                }
            } catch (DomainException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new DomainException("url must be an absolute http(s) URL");
            }
        } else {
            request.setUrl("");
            request.setBody("");
            request.setHeaders(new LinkedHashMap<>());
        }
        validateStepConfig();

        if (timeoutMs == 0) {
            timeoutMs = 10_000;
        }
        if (timeoutMs < 100 || timeoutMs > 300_000) {
            throw new DomainException("timeout_ms must be between 100 and 300000");
        }

        if (retry == null) {
            retry = new RetryPolicy();
        }
        if (retry.getMaxAttempts() == 0) {
            retry.setMaxAttempts(3);
        }
        if (retry.getMaxAttempts() < 1 || retry.getMaxAttempts() > 25) {
            throw new DomainException("retry.max_attempts must be between 1 and 25");
        }
        if (retry.getBackoffMs() == 0) {
            retry.setBackoffMs(1_000);
        }
        if (retry.getBackoffMs() < 100 || retry.getBackoffMs() > 3_600_000) {
            throw new DomainException("retry.backoff_ms must be between 100 and 3600000");
        }
    }

    private void validateStepConfig() {
        switch (stepType) {
            case DELAY:
                if (!(stepConfig.get("delay_ms") instanceof Number)) {
                    throw new DomainException("delay step requires delay_ms");
                }
                long delay = ((Number) stepConfig.get("delay_ms")).longValue();
                if (delay < 0 || delay > 300_000) {
                    throw new DomainException("delay_ms must be between 0 and 300000");
                }
                break;
            case CONDITION:
                if (!(stepConfig.get("path") instanceof String)
                        || ((String) stepConfig.get("path")).isBlank()) {
                    throw new DomainException("condition step requires path");
                }
                if (!stepConfig.containsKey("equals")) {
                    throw new DomainException("condition step requires equals");
                }
                break;
            case SQL:
                if (!(stepConfig.get("sql") instanceof String)
                        || ((String) stepConfig.get("sql")).isBlank()) {
                    throw new DomainException("sql step requires sql");
                }
                break;
            case SHELL:
                if (!(stepConfig.get("command") instanceof String)
                        || ((String) stepConfig.get("command")).isBlank()) {
                    throw new DomainException("shell step requires command");
                }
                break;
            default:
                break;
        }
    }

    /** When the task is first due, given the current time. */
    public Instant firstRun(Instant now) {
        if (triggerType != TriggerType.CRON) {
            return null;
        }
        if (!cron.isEmpty()) {
            return nextAfter(now);
        }
        if (at != null) {
            return at;
        }
        return now;
    }

    /**
     * The run following prev, or null for one-shot tasks. It uses the previous
     * scheduled time, not now, so runs missed during an outage catch up.
     */
    public Instant nextAfter(Instant prev) {
        if (cron.isEmpty()) {
            return null;
        }
        ZoneId zone = ZoneId.of(timezone);
        return CronSchedule.next(cron, zone, prev);
    }

    /**
     * Plans one execution. It copies the request, timeout, retry policy, and
     * priority so later edits never change an existing job.
     */
    public Job newJob(Instant at) {
        Job job = new Job();
        job.setId(UUID.randomUUID().toString());
        job.setTenantId(tenantId);
        job.setTaskId(id);
        job.setScheduledAt(at);
        job.setPriority(priority);
        job.setRequest(request.copy());
        job.setStepType(stepType);
        job.setStepConfig(new LinkedHashMap<>(stepConfig));
        job.setTimeoutMs(timeoutMs);
        job.setRetry(retry.copy());
        job.setStatus(JobStatus.PENDING);
        job.setAttempt(0);
        job.setNextAttemptAt(at);
        job.setCreatedAt(Instant.now());
        return job;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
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

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Instant getAt() {
        return at;
    }

    public void setAt(Instant at) {
        this.at = at;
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

    public void setRetry(RetryPolicy retry) {
        this.retry = retry;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public Instant getNextRunAt() {
        return nextRunAt;
    }

    public void setNextRunAt(Instant nextRunAt) {
        this.nextRunAt = nextRunAt;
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

    @JsonIgnore
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
