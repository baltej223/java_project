package com.example.chroner.services;

import com.example.chroner.config.Config;
import com.example.chroner.domain.Job;
import com.example.chroner.domain.Result;
import com.example.chroner.domain.StepType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepRunnerTest {
    private final StepRunner runner = new StepRunner(null, null, new Config());

    private Job job(StepType type, Map<String, Object> config) {
        Job job = new Job();
        job.setStepType(type);
        job.setStepConfig(config);
        job.setTimeoutMs(1000);
        job.setScheduledAt(Instant.now());
        return job;
    }

    @Test
    void delaySucceeds() {
        Result result = runner.run(job(StepType.DELAY, Map.of("delay_ms", 1)));
        assertEquals(200, result.getHttpStatus());
        assertTrue(result.ok());
    }

    @Test
    void conditionChecksThePayload() {
        Job job = job(StepType.CONDITION,
                Map.of("path", "status", "equals", "ok"));
        job.setPayload("{\"status\":\"ok\"}");
        assertTrue(runner.run(job).ok());

        job.setPayload("{\"status\":\"fail\"}");
        assertEquals(422, runner.run(job).getHttpStatus());
    }

    @Test
    void sqlAndShellAreDisabledByDefault() {
        Map<String, Object> sql = new LinkedHashMap<>();
        sql.put("sql", "SELECT 1");
        assertEquals("sql steps are disabled",
                runner.run(job(StepType.SQL, sql)).getError());

        Map<String, Object> shell = new LinkedHashMap<>();
        shell.put("command", "echo hi");
        assertEquals("shell steps are disabled",
                runner.run(job(StepType.SHELL, shell)).getError());
    }
}
