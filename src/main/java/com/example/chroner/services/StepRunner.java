package com.example.chroner.services;

import com.example.chroner.call.HttpCaller;
import com.example.chroner.config.Config;
import com.example.chroner.db.Database;
import com.example.chroner.domain.Job;
import com.example.chroner.domain.Result;
import com.example.chroner.domain.StepType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Executes the HTTP, delay, condition, SQL, and shell step kinds. */
public class StepRunner {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpCaller http;
    private final Database database;
    private final boolean allowSql;
    private final boolean allowShell;

    public StepRunner(HttpCaller http, Database database, Config config) {
        this.http = http;
        this.database = database;
        this.allowSql = config.isAllowSqlSteps();
        this.allowShell = config.isAllowShellSteps();
    }

    public Result run(Job job) {
        if (job.getStepType() == StepType.HTTP) {
            return http.call(job);
        }
        Result result = new Result();
        result.setStartedAt(Instant.now());
        try {
            switch (job.getStepType()) {
                case DELAY:
                    delay(job, result);
                    break;
                case CONDITION:
                    condition(job, result);
                    break;
                case SQL:
                    sql(job, result);
                    break;
                case SHELL:
                    shell(job, result);
                    break;
                default:
                    result.setError("unsupported step type");
            }
        } catch (Exception ex) {
            result.setError("step failed");
        } finally {
            result.setFinishedAt(Instant.now());
        }
        return result;
    }

    private void delay(Job job, Result result) {
        long millis = number(job.getStepConfig().get("delay_ms"), 0);
        try {
            Thread.sleep(Math.min(Math.max(0, millis), 300_000));
            result.setHttpStatus(200);
            result.setBody("delayed " + millis + " ms");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            result.setError("interrupted");
        }
    }

    private void condition(Job job, Result result) {
        String path = String.valueOf(job.getStepConfig().getOrDefault("path", ""));
        Object expected = job.getStepConfig().get("equals");
        try {
            JsonNode node = MAPPER.readTree(
                    job.getPayload() == null || job.getPayload().isEmpty()
                            ? "{}" : job.getPayload());
            for (String part : path.split("\\.")) {
                node = node.path(part);
            }
            String actual = node.isMissingNode() ? "" : node.asText();
            if (actual.equals(String.valueOf(expected))) {
                result.setHttpStatus(200);
                result.setBody("condition true");
            } else {
                result.setHttpStatus(422);
                result.setError("condition false");
                result.setBody("expected " + expected + ", got " + actual);
            }
        } catch (Exception ex) {
            result.setHttpStatus(422);
            result.setError("condition failed");
        }
    }

    private void sql(Job job, Result result) throws Exception {
        if (!allowSql) {
            result.setError("sql steps are disabled");
            return;
        }
        String sql = String.valueOf(job.getStepConfig().getOrDefault("sql", "")).trim();
        if (!sql.toLowerCase().startsWith("select")) {
            result.setHttpStatus(400);
            result.setError("only SELECT sql steps are allowed");
            return;
        }
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(Math.max(1, job.getTimeoutMs() / 1000));
            try (ResultSet rs = statement.executeQuery(sql)) {
                ResultSetMetaData meta = rs.getMetaData();
                StringBuilder out = new StringBuilder("[");
                int rows = 0;
                while (rs.next() && rows < 100) {
                    if (rows > 0) {
                        out.append(',');
                    }
                    out.append('{');
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        if (i > 1) {
                            out.append(',');
                        }
                        out.append('"').append(meta.getColumnLabel(i)).append("\":");
                        String value = rs.getString(i);
                        out.append(value == null ? "null" : "\"" + value.replace("\"", "\\\"") + "\"");
                    }
                    out.append('}');
                    rows++;
                }
                out.append(']');
                result.setHttpStatus(200);
                result.setBody(out.toString());
            }
        }
    }

    private void shell(Job job, Result result) throws Exception {
        if (!allowShell) {
            result.setError("shell steps are disabled");
            return;
        }
        String command = String.valueOf(job.getStepConfig().getOrDefault("command", ""));
        Process process = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
        boolean finished = process.waitFor(job.getTimeoutMs(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            result.setError("timeout");
            return;
        }
        try (InputStream input = process.getInputStream()) {
            byte[] bytes = input.readNBytes(1024);
            result.setBody(new String(bytes, StandardCharsets.UTF_8));
        }
        result.setHttpStatus(process.exitValue() == 0 ? 200 : 500);
        if (process.exitValue() != 0) {
            result.setError("exit " + process.exitValue());
        }
    }

    private static long number(Object value, long fallback) {
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }
}
