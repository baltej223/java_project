package com.example.chroner.gui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Small Swing client for the Chroner HTTP API. */
public final class Gui {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String apiBase = System.getenv().getOrDefault(
            "CHRONER_API", "http://localhost:8080");
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private String token = "";
    private String tenant = "";
    private String username = "";

    private JFrame mainFrame;
    private DefaultTableModel taskModel;
    private DefaultTableModel dlqModel;
    private JTable taskTable;
    private JTable dlqTable;
    private List<TaskItem> tasks = new ArrayList<>();
    private List<JobItem> deadJobs = new ArrayList<>();

    private Gui() {
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> new Gui().showLogin());
    }

    private void showLogin() {
        JFrame login = new JFrame("Chroner — Sign in");
        login.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        login.setSize(400, 330);
        login.setLocationRelativeTo(null);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 12, 0);
        gbc.weightx = 1;

        JLabel title = new JLabel("Chroner");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        form.add(title, gbc);
        gbc.gridy++;
        form.add(new JLabel("Sign in to the local scheduler"), gbc);
        gbc.gridy++;
        gbc.insets = new Insets(8, 0, 4, 0);

        JTextField tenantField = new JTextField("acme");
        JTextField userField = new JTextField("admin");
        JPasswordField passField = new JPasswordField("admin123");
        form.add(label("Tenant"), gbc);
        gbc.gridy++;
        form.add(tenantField, gbc);
        gbc.gridy++;
        form.add(label("Username"), gbc);
        gbc.gridy++;
        form.add(userField, gbc);
        gbc.gridy++;
        form.add(label("Password"), gbc);
        gbc.gridy++;
        form.add(passField, gbc);
        gbc.gridy++;
        gbc.insets = new Insets(16, 0, 0, 0);

        JButton signIn = new JButton("Sign in");
        form.add(signIn, gbc);
        gbc.gridy++;
        JLabel hint = new JLabel("Demo: acme / admin / admin123");
        hint.setFont(hint.getFont().deriveFont(11f));
        form.add(hint, gbc);

        signIn.addActionListener(event -> {
            signIn.setEnabled(false);
            async(() -> login(
                    tenantField.getText().trim(),
                    userField.getText().trim(),
                    new String(passField.getPassword())),
                    result -> {
                        tenant = tenantField.getText().trim();
                        username = userField.getText().trim();
                        login.dispose();
                        showMain();
                    },
                    error -> {
                        signIn.setEnabled(true);
                        error("Login failed", error);
                    });
        });

        login.getRootPane().setDefaultButton(signIn);
        login.setContentPane(form);
        login.setVisible(true);
    }

    private void showMain() {
        mainFrame = new JFrame("Chroner — " + username + "@" + tenant);
        mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainFrame.setSize(1100, 680);
        mainFrame.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel header = new JPanel(new BorderLayout());
        JLabel brand = new JLabel("Chroner");
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 20f));
        header.add(brand, BorderLayout.WEST);

        JPanel topActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JLabel who = new JLabel(username + "@" + tenant);
        JButton refresh = new JButton("Refresh");
        JButton logout = new JButton("Logout");
        topActions.add(who);
        topActions.add(refresh);
        topActions.add(logout);
        header.add(topActions, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Tasks", buildTasksPanel());
        tabs.addTab("DLQ", buildDlqPanel());

        refresh.addActionListener(event -> {
            loadTasks();
            loadDlq();
        });
        logout.addActionListener(event -> {
            token = "";
            mainFrame.dispose();
            showLogin();
        });

        root.add(header, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        mainFrame.setContentPane(root);
        mainFrame.setVisible(true);
        loadTasks();
        loadDlq();
    }

    private JPanel buildTasksPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        taskModel = tableModel(new String[]{
                "Name", "Status", "Priority", "Trigger", "Step", "Schedule", "Next run"});
        taskTable = new JTable(taskModel);
        taskTable.setRowHeight(26);
        taskTable.setFillsViewportHeight(true);
        panel.add(new JScrollPane(taskTable), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton create = new JButton("New task");
        JButton runs = new JButton("View runs");
        JButton pause = new JButton("Pause");
        JButton resume = new JButton("Resume");
        JButton runNow = new JButton("Run now");
        JButton delete = new JButton("Delete");
        actions.add(create);
        actions.add(runs);
        actions.add(runNow);
        actions.add(pause);
        actions.add(resume);
        actions.add(delete);
        panel.add(actions, BorderLayout.SOUTH);

        create.addActionListener(event -> showCreateTask());
        runs.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item != null) {
                showRuns(item);
            }
        });
        runNow.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item == null) return;
            async(() -> call("POST", "/tasks/" + item.id + "/run", null),
                    ignored -> {
                        loadTasks();
                        info("Job queued.");
                    },
                    error -> error("Could not run task", error));
        });
        pause.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item == null) return;
            async(() -> call("POST", "/tasks/" + item.id + "/pause", null),
                    ignored -> loadTasks(),
                    error -> error("Could not pause task", error));
        });
        resume.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item == null) return;
            async(() -> call("POST", "/tasks/" + item.id + "/resume", null),
                    ignored -> loadTasks(),
                    error -> error("Could not resume task", error));
        });
        delete.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item == null) return;
            if (JOptionPane.showConfirmDialog(mainFrame,
                    "Delete \"" + item.name + "\"? History is kept.",
                    "Delete task", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
            async(() -> call("DELETE", "/tasks/" + item.id, null),
                    ignored -> loadTasks(),
                    error -> error("Could not delete task", error));
        });

        return panel;
    }

    private JPanel buildDlqPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        dlqModel = tableModel(new String[]{
                "Job", "Task", "Status", "Attempt", "HTTP", "Finished", "Error"});
        dlqTable = new JTable(dlqModel);
        dlqTable.setRowHeight(26);
        dlqTable.setFillsViewportHeight(true);
        panel.add(new JScrollPane(dlqTable), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton retry = new JButton("Retry selected");
        actions.add(retry);
        panel.add(actions, BorderLayout.SOUTH);

        retry.addActionListener(event -> {
            int row = dlqTable.getSelectedRow();
            if (row < 0 || row >= deadJobs.size()) {
                info("Select a dead job first.");
                return;
            }
            JobItem item = deadJobs.get(row);
            async(() -> call("POST", "/jobs/" + item.id + "/retry", null),
                    ignored -> {
                        loadDlq();
                        loadTasks();
                        info("Job retried.");
                    },
                    error -> error("Could not retry job", error));
        });

        return panel;
    }

    private void loadTasks() {
        async(() -> call("GET", "/tasks", null),
                node -> {
                    tasks.clear();
                    taskModel.setRowCount(0);
                    for (JsonNode task : node) {
                        TaskItem item = new TaskItem();
                        item.id = task.path("id").asText();
                        item.name = task.path("name").asText();
                        item.status = task.path("status").asText();
                        item.priority = task.path("priority").asText();
                        item.trigger = task.path("trigger_type").asText("cron");
                        item.step = task.path("step_type").asText("http");
                        item.cron = task.path("cron").asText("");
                        item.nextRun = task.path("next_run_at").asText("—");
                        tasks.add(item);
                        taskModel.addRow(new Object[]{
                                item.name, item.status, item.priority, item.trigger,
                                item.step,
                                item.cron.isEmpty() ? item.trigger : "cron " + item.cron,
                                item.nextRun});
                    }
                },
                error -> error("Could not load tasks", error));
    }

    private void loadDlq() {
        async(() -> call("GET", "/dlq", null),
                node -> {
                    deadJobs.clear();
                    dlqModel.setRowCount(0);
                    for (JsonNode job : node) {
                        JobItem item = new JobItem();
                        item.id = job.path("id").asText();
                        item.taskId = job.path("task_id").asText();
                        item.status = job.path("status").asText();
                        item.attempt = job.path("attempt").asInt();
                        item.httpStatus = job.path("http_status").asText("—");
                        item.finished = job.path("finished_at").asText("—");
                        item.error = job.path("error").asText("");
                        deadJobs.add(item);
                        dlqModel.addRow(new Object[]{
                                item.id, item.taskId, item.status, item.attempt,
                                item.httpStatus, item.finished, item.error});
                    }
                },
                error -> error("Could not load DLQ", error));
    }

    private void showCreateTask() {
        JDialog dialog = new JDialog(mainFrame, "New task", true);
        dialog.setSize(620, 560);
        dialog.setLocationRelativeTo(mainFrame);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        gbc.insets = new Insets(3, 3, 3, 3);

        JTextField name = new JTextField();
        JTextField url = new JTextField();
        JTextField cron = new JTextField();
        JTextField timezone = new JTextField("UTC");
        JTextField timeout = new JTextField("10000");
        JTextField attempts = new JTextField("3");
        JComboBox<String> method = new JComboBox<>(
                new String[]{"GET", "POST", "PUT", "PATCH", "DELETE"});
        JComboBox<String> priority = new JComboBox<>(
                new String[]{"critical", "high", "normal", "low"});
        priority.setSelectedItem("normal");
        JComboBox<String> trigger = new JComboBox<>(
                new String[]{"cron", "manual"});
        JCheckBox runNow = new JCheckBox("Run immediately for a manual task");
        runNow.setVisible(false);

        addField(form, gbc, "Name", name);
        addField(form, gbc, "URL", url);
        addField(form, gbc, "Method", method);
        addField(form, gbc, "Priority", priority);
        addField(form, gbc, "Trigger", trigger);
        addField(form, gbc, "Cron (blank = now)", cron);
        addField(form, gbc, "Timezone", timezone);
        addField(form, gbc, "Timeout (ms)", timeout);
        addField(form, gbc, "Max attempts", attempts);
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        form.add(runNow, gbc);

        trigger.addActionListener(event -> {
            boolean manual = "manual".equals(trigger.getSelectedItem());
            runNow.setVisible(manual);
            cron.setEnabled(!"manual".equals(trigger.getSelectedItem()));
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancel = new JButton("Cancel");
        JButton create = new JButton("Create");
        buttons.add(cancel);
        buttons.add(create);
        cancel.addActionListener(event -> dialog.dispose());
        create.addActionListener(event -> {
            try {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("name", name.getText().trim());
                body.put("trigger_type", trigger.getSelectedItem());
                body.put("timezone", timezone.getText().trim());
                body.put("priority", priority.getSelectedItem());
                body.put("timeout_ms", Integer.parseInt(timeout.getText().trim()));
                Map<String, Object> request = new LinkedHashMap<>();
                request.put("method", method.getSelectedItem());
                request.put("url", url.getText().trim());
                request.put("headers", Map.of());
                request.put("body", "");
                body.put("request", request);
                Map<String, Object> retry = new LinkedHashMap<>();
                retry.put("max_attempts", Integer.parseInt(attempts.getText().trim()));
                retry.put("backoff_ms", 1000);
                body.put("retry", retry);
                if ("cron".equals(trigger.getSelectedItem())
                        && !cron.getText().trim().isEmpty()) {
                    body.put("cron", cron.getText().trim());
                }
                JsonNode created = call("POST", "/tasks", body);
                if ("manual".equals(trigger.getSelectedItem())
                        && runNow.isSelected()) {
                    call("POST", "/tasks/" + created.path("id").asText() + "/run", null);
                }
                dialog.dispose();
                loadTasks();
            } catch (Exception ex) {
                error("Could not create task", ex);
            }
        });

        dialog.getRootPane().setDefaultButton(create);
        dialog.setLayout(new BorderLayout());
        dialog.add(new JScrollPane(form), BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void showRuns(TaskItem task) {
        JDialog dialog = new JDialog(mainFrame, "Runs — " + task.name, true);
        dialog.setSize(1000, 500);
        dialog.setLocationRelativeTo(mainFrame);
        DefaultTableModel model = tableModel(new String[]{
                "Status", "Attempt", "HTTP", "Scheduled", "Finished", "Error", "Output"});
        JTable table = new JTable(model);
        table.setRowHeight(26);
        dialog.add(new JScrollPane(table), BorderLayout.CENTER);
        dialog.setVisible(true);

        async(() -> call("GET", "/tasks/" + task.id + "/jobs?limit=100", null),
                node -> {
                    for (JsonNode job : node) {
                        model.addRow(new Object[]{
                                job.path("status").asText(),
                                job.path("attempt").asInt(),
                                job.path("http_status").asText("—"),
                                job.path("scheduled_at").asText("—"),
                                job.path("finished_at").asText("—"),
                                job.path("error").asText(""),
                                job.path("response_body").asText("")});
                    }
                },
                error -> error("Could not load runs", error));
    }

    private JsonNode login(String tenantId, String userId, String password) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tenant", tenantId);
        body.put("username", userId);
        body.put("password", password);
        JsonNode response = rawCall("POST", "/auth/login", body);
        token = response.path("token").asText();
        if (token.isEmpty()) {
            throw new IllegalStateException("login did not return a token");
        }
        return response;
    }

    private JsonNode call(String method, String path, Object body) throws Exception {
        return rawCall(method, path, body);
    }

    private JsonNode rawCall(String method, String path, Object body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(apiBase + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");
        if (!token.isEmpty()) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(
                    JSON.writeValueAsString(body)));
        }
        HttpResponse<String> response = http.send(
                builder.build(), HttpResponse.BodyHandlers.ofString());
        String text = response.body();
        JsonNode node = text == null || text.isBlank()
                ? JSON.nullNode() : JSON.readTree(text);
        if (response.statusCode() >= 400) {
            String message = node.path("error").asText("HTTP " + response.statusCode());
            throw new IllegalStateException(message);
        }
        return node;
    }

    private <T> void async(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    done.accept(get());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    failed.accept(cause instanceof Exception
                            ? (Exception) cause : new Exception(cause));
                }
            }
        }.execute();
    }

    private TaskItem selectedTask() {
        int row = taskTable.getSelectedRow();
        if (row < 0 || row >= tasks.size()) {
            info("Select a task first.");
            return null;
        }
        return tasks.get(row);
    }

    private static DefaultTableModel tableModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 11f));
        return label;
    }

    private static void addField(JPanel panel, GridBagConstraints gbc,
                                 String label, java.awt.Component input) {
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        panel.add(label(label), gbc);
        gbc.gridy++;
        panel.add(input, gbc);
        gbc.gridy++;
    }

    private void info(String message) {
        JOptionPane.showMessageDialog(mainFrame, message, "Chroner",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String title, Exception ex) {
        JOptionPane.showMessageDialog(mainFrame,
                ex.getMessage() == null ? ex.toString() : ex.getMessage(),
                title, JOptionPane.ERROR_MESSAGE);
    }

    private static final class TaskItem {
        String id;
        String name;
        String status;
        String priority;
        String trigger;
        String step;
        String cron;
        String nextRun;
    }

    private static final class JobItem {
        String id;
        String taskId;
        String status;
        int attempt;
        String httpStatus;
        String finished;
        String error;
    }
}
