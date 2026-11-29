package com.example.chroner.db;

import com.example.chroner.config.Config;
import com.example.chroner.domain.Job;
import com.example.chroner.domain.Result;
import com.example.chroner.domain.RetryPolicy;
import com.example.chroner.domain.Task;
import com.example.chroner.domain.TriggerType;
import com.example.chroner.domain.UnauthorizedException;
import com.example.chroner.security.WebhookSigner;
import com.example.chroner.services.TaskService;
import com.example.chroner.services.WebhookService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@EnabledIfEnvironmentVariable(named = "RUN_DB_TESTS", matches = "1")
class TriggerIntegrationTest {
    private static Database database;
    private static SecretsCipher cipher;
    private static TaskStore tasks;
    private static JobStore jobs;
    private static TaskService taskService;
    private static WebhookSigner signer;
    private static WebhookService webhooks;
    private static String tenant;

    @BeforeAll
    static void setup() {
        Config config = new Config();
        database = new Database(config);
        database.ping();
        cipher = new SecretsCipher(config.requireSecretsKey());
        signer = new WebhookSigner(config.requireSecretsKey());
        tasks = new TaskStore(database, cipher);
        jobs = new JobStore(database, cipher);
        taskService = new TaskService(tasks);
        webhooks = new WebhookService(tasks, signer);
    }

    @AfterEach
    void cleanUp() throws Exception {
        if (tenant == null) {
            return;
        }
        try (Connection connection = database.getConnection()) {
            for (String table : List.of("job_history", "jobs", "tasks")) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM " + table + " WHERE tenant_id = ?")) {
                    ps.setString(1, tenant);
                    ps.executeUpdate();
                }
            }
        }
    }

    @Test
    void manualTriggerCreatesAJobOnDemand() {
        tenant = "test-" + UUID.randomUUID();
        Task task = task("manual", TriggerType.MANUAL, null);
        Task created = taskService.create(tenant, "", task);

        assertEquals(0, jobs.listForTask(tenant, created.getId(), 10).size());
        Job job = taskService.runNow(tenant, created.getId());
        assertNotNull(job.getId());
        assertEquals(1, jobs.listForTask(tenant, created.getId(), 10).size());
    }

    @Test
    void webhookRequiresTheSignatureAndCreatesAJob() {
        tenant = "test-" + UUID.randomUUID();
        Task created = taskService.create(tenant, "",
                task("hook", TriggerType.WEBHOOK, null));
        byte[] body = "{\"event\":\"push\"}".getBytes(StandardCharsets.UTF_8);
        String secret = signer.secret(created.getId());
        String signature = "sha256=" + signer.sign(secret, body);

        assertThrows(UnauthorizedException.class,
                () -> webhooks.trigger(created.getId(), body, "sha256=bad"));
        assertNotNull(webhooks.trigger(created.getId(), body, signature).getJobId());
        assertEquals(1, jobs.listForTask(tenant, created.getId(), 10).size());
    }

    @Test
    void succeededParentCreatesAfterTaskChild() {
        tenant = "test-" + UUID.randomUUID();
        Task parent = taskService.create(tenant, "",
                task("parent", TriggerType.MANUAL, null));
        Task child = taskService.create(tenant, "",
                task("child", TriggerType.AFTER_TASK, parent.getId()));

        Job queued = taskService.runNow(tenant, parent.getId());
        Instant now = Instant.now();
        Job claimed = null;
        for (Job job : jobs.claim("trigger-test", 100, now.plusSeconds(60), now)) {
            if (job.getId().equals(queued.getId())) {
                claimed = job;
                break;
            }
        }
        assertNotNull(claimed);
        Result result = new Result();
        result.setHttpStatus(200);
        result.setStartedAt(Instant.now());
        result.setFinishedAt(Instant.now());
        claimed.apply(result);
        jobs.saveResult(claimed, "trigger-test");

        assertEquals(1, tasks.enqueueAfterTasks(parent.getId(), claimed.getId(), now));
        List<Job> children = jobs.listForTask(tenant, child.getId(), 10);
        assertEquals(1, children.size());
        assertEquals(claimed.getId(), children.get(0).getParentJobId());
    }

    private Task task(String name, TriggerType trigger, String afterTaskId) {
        Task task = new Task();
        task.setName(name);
        task.setTriggerType(trigger);
        task.setAfterTaskId(afterTaskId);
        task.setRequest(new com.example.chroner.domain.RequestSpec(
                "GET", "http://8.8.8.8/hook", Map.of(), ""));
        task.setTimeoutMs(1000);
        task.setRetry(new RetryPolicy(1, 500));
        return task;
    }
}
