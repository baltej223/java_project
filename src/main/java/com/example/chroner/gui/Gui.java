package com.example.chroner.gui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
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
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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

/** Native Swing client for the Chroner HTTP API. */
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
    private JPanel content;
    private CardLayout cards;
    private JLabel pageTitle;
    private JLabel pageSubtitle;
    private JLabel tasksValue;
    private JLabel activeValue;
    private JLabel dlqValue;
    private DefaultTableModel taskModel;
    private DefaultTableModel dlqModel;
    private JTable taskTable;
    private JTable dlqTable;
    private JTextField taskSearch;
    private List<TaskItem> tasks = new ArrayList<>();
    private List<TaskItem> visibleTasks = new ArrayList<>();
    private List<JobItem> deadJobs = new ArrayList<>();
    private FlatButton tasksNav;
    private FlatButton dlqNav;

    private Gui() {
    }

    public static void launch() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to the default Swing look.
        }
        UIManager.put("Label.font", Theme.FONT);
        UIManager.put("Button.font", Theme.FONT);
        UIManager.put("TextField.font", Theme.FONT);
        UIManager.put("Table.font", Theme.FONT);
        UIManager.put("TableHeader.font", Theme.FONT_BOLD);
        SwingUtilities.invokeLater(() -> new Gui().showLogin());
    }

    private void showLogin() {
        JFrame login = new JFrame("Chroner — Sign in");
        login.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        login.setSize(900, 560);
        login.setMinimumSize(new Dimension(760, 480));
        login.setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridLayout(1, 2));
        root.add(brandPanel());
        root.add(loginPanel(login));
        login.setContentPane(root);
        login.setVisible(true);
    }

    private JPanel brandPanel() {
        JPanel panel = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(15, 23, 42),
                        getWidth(), getHeight(), new Color(30, 41, 59)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(79, 70, 229, 55));
                g2.fillOval(getWidth() - 180, -80, 300, 300);
                g2.setColor(new Color(34, 211, 238, 24));
                g2.fillOval(-100, getHeight() - 180, 300, 300);
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 46, 0, 46);

        JLabel mark = new JLabel("C");
        mark.setOpaque(true);
        mark.setHorizontalAlignment(SwingConstants.CENTER);
        mark.setBackground(Theme.ACCENT);
        mark.setForeground(Color.WHITE);
        mark.setFont(Theme.FONT_BOLD.deriveFont(22f));
        mark.setPreferredSize(new Dimension(42, 42));
        mark.setBorder(BorderFactory.createLineBorder(new Color(255, 255, 255, 35), 1));
        panel.add(mark, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(18, 46, 6, 46);
        JLabel brand = new JLabel("Chroner");
        brand.setForeground(Color.WHITE);
        brand.setFont(Theme.FONT_BOLD.deriveFont(30f));
        panel.add(brand, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(0, 46, 32, 46);
        JLabel tag = new JLabel("Cron and HTTP job scheduler");
        tag.setForeground(new Color(148, 163, 184));
        tag.setFont(Theme.FONT.deriveFont(13f));
        panel.add(tag, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(0, 46, 8, 46);
        JLabel headline = new JLabel("<html><div style='width:270px'>Scheduled work,<br>without the guesswork.</div></html>");
        headline.setForeground(Color.WHITE);
        headline.setFont(Theme.FONT_BOLD.deriveFont(24f));
        panel.add(headline, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(8, 46, 20, 46);
        JLabel copy = new JLabel("<html><div style='width:270px'>Durable MySQL queue, leases, retries, DLQ, and run timelines.</div></html>");
        copy.setForeground(new Color(148, 163, 184));
        copy.setFont(Theme.FONT.deriveFont(13f));
        panel.add(copy, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(2, 46, 2, 46);
        for (String item : new String[]{"Durable MySQL queue", "Leases and retries", "Run timelines with output"}) {
            JLabel bullet = new JLabel("✓  " + item);
            bullet.setForeground(new Color(203, 213, 225));
            bullet.setFont(Theme.FONT.deriveFont(13f));
            panel.add(bullet, gbc);
            gbc.gridy++;
        }
        return panel;
    }

    private JPanel loginPanel(JFrame login) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setBackground(Theme.BG);

        RoundedPanel card = new RoundedPanel(Color.WHITE, 18);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        card.setPreferredSize(new Dimension(380, 420));

        JLabel eyebrow = new JLabel("WELCOME BACK");
        eyebrow.setForeground(Theme.MUTED);
        eyebrow.setFont(Theme.FONT_BOLD.deriveFont(10f));
        card.add(eyebrow);
        card.add(Box.createVerticalStrut(6));

        JLabel title = new JLabel("Sign in");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.FONT_BOLD.deriveFont(26f));
        card.add(title);
        card.add(Box.createVerticalStrut(4));

        JLabel subtitle = new JLabel("Use your tenant credentials.");
        subtitle.setForeground(Theme.MUTED);
        subtitle.setFont(Theme.FONT.deriveFont(12f));
        card.add(subtitle);
        card.add(Box.createVerticalStrut(20));

        JTextField tenantField = field("acme");
        JTextField userField = field("admin");
        JPasswordField passField = new JPasswordField("admin123");
        styleField(passField);
        card.add(fieldLabel("Tenant"));
        card.add(tenantField);
        card.add(Box.createVerticalStrut(10));
        card.add(fieldLabel("Username"));
        card.add(userField);
        card.add(Box.createVerticalStrut(10));
        card.add(fieldLabel("Password"));
        card.add(passField);
        card.add(Box.createVerticalStrut(18));

        FlatButton signIn = new FlatButton("Sign in", Theme.ACCENT, Color.WHITE);
        signIn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        card.add(signIn);
        card.add(Box.createVerticalStrut(12));

        JLabel hint = new JLabel("Demo: acme / admin / admin123");
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setForeground(Theme.MUTED);
        hint.setFont(Theme.FONT.deriveFont(11f));
        card.add(hint);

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

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        wrapper.add(card, gbc);
        return wrapper;
    }

    private void showMain() {
        mainFrame = new JFrame("Chroner — " + username + "@" + tenant);
        mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainFrame.setSize(1180, 720);
        mainFrame.setMinimumSize(new Dimension(960, 600));
        mainFrame.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(sidebar(), BorderLayout.WEST);

        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(Theme.BG);
        workspace.add(header(), BorderLayout.NORTH);

        cards = new CardLayout();
        content = new JPanel(cards);
        content.setBackground(Theme.BG);
        content.add(tasksPanel(), "tasks");
        content.add(dlqPanel(), "dlq");
        workspace.add(content, BorderLayout.CENTER);

        root.add(workspace, BorderLayout.CENTER);
        mainFrame.setContentPane(root);
        mainFrame.setVisible(true);
        showTasks();
        loadTasks();
        loadDlq();
    }

    private JPanel sidebar() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Theme.SIDEBAR);
        side.setPreferredSize(new Dimension(218, 0));
        side.setBorder(BorderFactory.createEmptyBorder(22, 14, 18, 14));

        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        JLabel mark = new JLabel("C", SwingConstants.CENTER);
        mark.setOpaque(true);
        mark.setBackground(Theme.ACCENT);
        mark.setForeground(Color.WHITE);
        mark.setFont(Theme.FONT_BOLD.deriveFont(16f));
        mark.setPreferredSize(new Dimension(30, 30));
        brandRow.add(mark);
        JLabel brand = new JLabel("Chroner");
        brand.setForeground(Color.WHITE);
        brand.setFont(Theme.FONT_BOLD.deriveFont(17f));
        brandRow.add(brand);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(brandRow);
        side.add(Box.createVerticalStrut(26));

        JLabel section = new JLabel("WORKSPACE");
        section.setForeground(new Color(71, 85, 105));
        section.setFont(Theme.FONT_BOLD.deriveFont(10f));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(section);
        side.add(Box.createVerticalStrut(8));

        tasksNav = navButton("Tasks");
        dlqNav = navButton("Dead letter queue");
        tasksNav.addActionListener(event -> showTasks());
        dlqNav.addActionListener(event -> showDlq());
        side.add(tasksNav);
        side.add(Box.createVerticalStrut(4));
        side.add(dlqNav);
        side.add(Box.createVerticalGlue());

        RoundedPanel user = new RoundedPanel(new Color(30, 41, 59), 12);
        user.setLayout(new BorderLayout(8, 0));
        user.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        user.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JLabel initial = new JLabel(username.substring(0, 1).toUpperCase(), SwingConstants.CENTER);
        initial.setOpaque(true);
        initial.setBackground(new Color(51, 65, 85));
        initial.setForeground(Color.WHITE);
        initial.setFont(Theme.FONT_BOLD.deriveFont(12f));
        initial.setPreferredSize(new Dimension(28, 28));
        user.add(initial, BorderLayout.WEST);
        JPanel userText = new JPanel();
        userText.setOpaque(false);
        userText.setLayout(new BoxLayout(userText, BoxLayout.Y_AXIS));
        JLabel userLabel = new JLabel(username);
        userLabel.setForeground(new Color(226, 232, 240));
        userLabel.setFont(Theme.FONT_BOLD.deriveFont(11f));
        JLabel tenantLabel = new JLabel(tenant);
        tenantLabel.setForeground(new Color(100, 116, 139));
        tenantLabel.setFont(Theme.FONT.deriveFont(10f));
        userText.add(userLabel);
        userText.add(tenantLabel);
        user.add(userText, BorderLayout.CENTER);
        side.add(user);
        return side;
    }

    private JPanel header() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.BG);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 26, 14, 26)));

        JPanel titlePanel = new JPanel();
        titlePanel.setOpaque(false);
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.Y_AXIS));
        JLabel eyebrow = new JLabel("CONTROL ROOM");
        eyebrow.setForeground(Theme.MUTED);
        eyebrow.setFont(Theme.FONT_BOLD.deriveFont(9f));
        pageTitle = new JLabel("Tasks");
        pageTitle.setForeground(Theme.TEXT);
        pageTitle.setFont(Theme.FONT_BOLD.deriveFont(22f));
        pageSubtitle = new JLabel("Scheduled endpoints and runs");
        pageSubtitle.setForeground(Theme.MUTED);
        pageSubtitle.setFont(Theme.FONT.deriveFont(11f));
        titlePanel.add(eyebrow);
        titlePanel.add(Box.createVerticalStrut(2));
        titlePanel.add(pageTitle);
        titlePanel.add(Box.createVerticalStrut(2));
        titlePanel.add(pageSubtitle);
        header.add(titlePanel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        FlatButton refresh = new FlatButton("Refresh", Theme.BORDER, Theme.TEXT);
        FlatButton create = new FlatButton("+ New task", Theme.ACCENT, Color.WHITE);
        refresh.addActionListener(event -> {
            loadTasks();
            loadDlq();
        });
        create.addActionListener(event -> showCreateTask());
        actions.add(refresh);
        actions.add(create);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel tasksPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 26, 22, 26));

        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 0));
        stats.setOpaque(false);
        tasksValue = statCard(stats, "TOTAL TASKS", "0", Theme.ACCENT);
        activeValue = statCard(stats, "ACTIVE", "0", Theme.SUCCESS);
        dlqValue = statCard(stats, "IN DLQ", "0", Theme.ERROR);
        panel.add(stats, BorderLayout.NORTH);

        JPanel tableCard = new RoundedPanel(Color.WHITE, 14);
        tableCard.setLayout(new BorderLayout(0, 8));
        tableCard.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        taskSearch = field("Search name, URL, or id");
        taskSearch.setPreferredSize(new Dimension(280, 34));
        taskSearch.getDocument().addDocumentListener(new SimpleDocumentListener(() -> filterTasks()));
        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        searchRow.setOpaque(false);
        searchRow.add(taskSearch);
        tableCard.add(searchRow, BorderLayout.NORTH);

        taskModel = tableModel(new String[]{
                "NAME", "STATUS", "PRIORITY", "TRIGGER", "STEP", "SCHEDULE", "NEXT RUN"});
        taskTable = styledTable(taskModel);
        styleStatusColumn(taskTable, 1);
        styleStatusColumn(taskTable, 2);
        tableCard.add(new JScrollPane(taskTable), BorderLayout.CENTER);
        panel.add(tableCard, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        FlatButton runs = new FlatButton("View runs", Theme.BORDER, Theme.TEXT);
        FlatButton runNow = new FlatButton("Run now", Theme.BORDER, Theme.TEXT);
        FlatButton pause = new FlatButton("Pause", Theme.BORDER, Theme.TEXT);
        FlatButton resume = new FlatButton("Resume", Theme.BORDER, Theme.TEXT);
        FlatButton delete = new FlatButton("Delete", new Color(254, 226, 226), Theme.ERROR);
        actions.add(runs);
        actions.add(runNow);
        actions.add(pause);
        actions.add(resume);
        actions.add(delete);
        panel.add(actions, BorderLayout.SOUTH);

        runs.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item != null) showRuns(item);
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
                    ignored -> loadTasks(), error -> error("Could not pause task", error));
        });
        resume.addActionListener(event -> {
            TaskItem item = selectedTask();
            if (item == null) return;
            async(() -> call("POST", "/tasks/" + item.id + "/resume", null),
                    ignored -> loadTasks(), error -> error("Could not resume task", error));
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
                    ignored -> loadTasks(), error -> error("Could not delete task", error));
        });
        return panel;
    }

    private JPanel dlqPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 26, 22, 26));

        JPanel tableCard = new RoundedPanel(Color.WHITE, 14);
        tableCard.setLayout(new BorderLayout(0, 8));
        tableCard.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        dlqModel = tableModel(new String[]{
                "JOB", "TASK", "STATUS", "ATTEMPT", "HTTP", "FINISHED", "ERROR"});
        dlqTable = styledTable(dlqModel);
        styleStatusColumn(dlqTable, 2);
        tableCard.add(new JScrollPane(dlqTable), BorderLayout.CENTER);
        panel.add(tableCard, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        FlatButton retry = new FlatButton("Retry selected", new Color(254, 226, 226), Theme.ERROR);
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

    private void showTasks() {
        cards.show(content, "tasks");
        pageTitle.setText("Tasks");
        pageSubtitle.setText("Scheduled endpoints, triggers, and steps");
        tasksNav.setActive(true);
        dlqNav.setActive(false);
    }

    private void showDlq() {
        cards.show(content, "dlq");
        pageTitle.setText("Dead letter queue");
        pageSubtitle.setText("Jobs that exhausted their attempts");
        tasksNav.setActive(false);
        dlqNav.setActive(true);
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
                                item.step, item.cron.isEmpty() ? item.trigger : "cron " + item.cron,
                                item.nextRun});
                    }
                    tasksValue.setText(String.valueOf(tasks.size()));
                    activeValue.setText(String.valueOf(
                            tasks.stream().filter(t -> "active".equals(t.status)).count()));
                    filterTasks();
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
                    dlqValue.setText(String.valueOf(deadJobs.size()));
                },
                error -> error("Could not load DLQ", error));
    }

    private void filterTasks() {
        String query = taskSearch.getText().trim().toLowerCase();
        taskModel.setRowCount(0);
        visibleTasks.clear();
        for (TaskItem item : tasks) {
            if (query.isEmpty()
                    || item.name.toLowerCase().contains(query)
                    || item.id.toLowerCase().contains(query)) {
                visibleTasks.add(item);
                taskModel.addRow(new Object[]{
                        item.name, item.status, item.priority, item.trigger,
                        item.step, item.cron.isEmpty() ? item.trigger : "cron " + item.cron,
                        item.nextRun});
            }
        }
    }

    private void showCreateTask() {
        JDialog dialog = new JDialog(mainFrame, "New task", true);
        dialog.setSize(640, 610);
        dialog.setLocationRelativeTo(mainFrame);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG);
        form.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        gbc.insets = new Insets(3, 2, 3, 2);

        JTextField name = field("");
        JTextField url = field("https://api.example.com/run");
        JTextField cron = field("0 9 * * *");
        JTextField timezone = field("UTC");
        JTextField timeout = field("10000");
        JTextField attempts = field("3");
        JComboBox<String> method = combo(new String[]{"GET", "POST", "PUT", "PATCH", "DELETE"});
        JComboBox<String> priority = combo(new String[]{"critical", "high", "normal", "low"});
        priority.setSelectedItem("normal");
        JComboBox<String> trigger = combo(new String[]{"cron", "manual"});
        JCheckBox runNow = new JCheckBox("Run immediately");
        runNow.setOpaque(false);
        runNow.setVisible(false);

        addDialogField(form, gbc, "NAME", name);
        addDialogField(form, gbc, "ENDPOINT URL", url);
        addDialogField(form, gbc, "METHOD", method);
        addDialogField(form, gbc, "PRIORITY", priority);
        addDialogField(form, gbc, "TRIGGER", trigger);
        addDialogField(form, gbc, "CRON (BLANK = NOW)", cron);
        addDialogField(form, gbc, "TIMEZONE", timezone);
        addDialogField(form, gbc, "TIMEOUT (MS)", timeout);
        addDialogField(form, gbc, "MAX ATTEMPTS", attempts);
        form.add(runNow, gbc);

        trigger.addActionListener(event -> {
            boolean manual = "manual".equals(trigger.getSelectedItem());
            runNow.setVisible(manual);
            cron.setEnabled(!manual);
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        buttons.setBackground(Theme.BG);
        FlatButton cancel = new FlatButton("Cancel", Theme.BORDER, Theme.TEXT);
        FlatButton create = new FlatButton("Create task", Theme.ACCENT, Color.WHITE);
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
                if ("manual".equals(trigger.getSelectedItem()) && runNow.isSelected()) {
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
        dialog.setSize(1040, 520);
        dialog.setLocationRelativeTo(mainFrame);
        DefaultTableModel model = tableModel(new String[]{
                "STATUS", "ATTEMPT", "HTTP", "SCHEDULED", "FINISHED", "ERROR", "OUTPUT"});
        JTable table = styledTable(model);
        styleStatusColumn(table, 0);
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
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(apiBase + path))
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
        if (row < 0 || row >= visibleTasks.size()) {
            info("Select a task first.");
            return null;
        }
        return visibleTasks.get(row);
    }

    private static DefaultTableModel tableModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JTable styledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(34);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(new Color(238, 242, 255));
        table.setSelectionForeground(Theme.TEXT);
        table.setBackground(Color.WHITE);
        table.setFont(Theme.FONT);
        JTableHeader header = table.getTableHeader();
        header.setBackground(Theme.BG);
        header.setForeground(Theme.MUTED);
        header.setFont(Theme.FONT_BOLD.deriveFont(10f));
        header.setPreferredSize(new Dimension(0, 34));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));
        return table;
    }

    private void styleStatusColumn(JTable table, int column) {
        table.getColumnModel().getColumn(column).setCellRenderer(new StatusRenderer());
    }

    private static void addDialogField(JPanel panel, GridBagConstraints gbc,
                                       String label, java.awt.Component input) {
        JLabel fieldLabel = new JLabel(label);
        fieldLabel.setForeground(Theme.MUTED);
        fieldLabel.setFont(Theme.FONT_BOLD.deriveFont(9f));
        gbc.gridx = 0;
        panel.add(fieldLabel, gbc);
        gbc.gridy++;
        panel.add(input, gbc);
        gbc.gridy++;
    }

    private static JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text.toUpperCase());
        label.setForeground(Theme.MUTED);
        label.setFont(Theme.FONT_BOLD.deriveFont(9f));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static JTextField field(String placeholder) {
        JTextField field = new JTextField();
        if (!placeholder.isEmpty()) {
            field.setToolTipText(placeholder);
        }
        styleField(field);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        return field;
    }

    private static void styleField(JTextField field) {
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(7, 9, 7, 9)));
        field.setBackground(Color.WHITE);
        field.setForeground(Theme.TEXT);
        field.setFont(Theme.FONT);
    }

    private static JComboBox<String> combo(String[] values) {
        JComboBox<String> combo = new JComboBox<>(values);
        combo.setBackground(Color.WHITE);
        combo.setFont(Theme.FONT);
        combo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return combo;
    }

    private static JLabel statCard(JPanel parent, String label, String value, Color accent) {
        RoundedPanel card = new RoundedPanel(Color.WHITE, 12);
        card.setLayout(new BorderLayout(8, 0));
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(label);
        title.setForeground(Theme.MUTED);
        title.setFont(Theme.FONT_BOLD.deriveFont(9f));
        JLabel number = new JLabel(value);
        number.setForeground(Theme.TEXT);
        number.setFont(Theme.FONT_BOLD.deriveFont(24f));
        text.add(title);
        text.add(Box.createVerticalStrut(3));
        text.add(number);
        card.add(text, BorderLayout.CENTER);
        JLabel marker = new JLabel("●");
        marker.setForeground(accent);
        marker.setFont(Theme.FONT.deriveFont(20f));
        card.add(marker, BorderLayout.EAST);
        parent.add(card);
        return number;
    }

    private FlatButton navButton(String text) {
        FlatButton button = new FlatButton(text, Theme.SIDEBAR, new Color(148, 163, 184));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        return button;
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

    private static final class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean selected, boolean focused,
                                                       int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(
                    table, value, selected, focused, row, column);
            String text = value == null ? "" : value.toString().toLowerCase();
            label.setText(text);
            label.setFont(Theme.FONT_BOLD.deriveFont(10f));
            label.setHorizontalAlignment(SwingConstants.LEFT);
            label.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            if (!selected) {
                if ("active".equals(text) || "succeeded".equals(text)) {
                    label.setBackground(new Color(220, 252, 231));
                    label.setForeground(new Color(22, 101, 52));
                } else if ("dead".equals(text)) {
                    label.setBackground(new Color(254, 226, 226));
                    label.setForeground(new Color(185, 28, 28));
                } else if ("paused".equals(text)) {
                    label.setBackground(new Color(254, 243, 199));
                    label.setForeground(new Color(146, 64, 14));
                } else if ("critical".equals(text) || "high".equals(text)) {
                    label.setBackground(new Color(255, 237, 213));
                    label.setForeground(new Color(154, 52, 18));
                } else {
                    label.setBackground(Color.WHITE);
                    label.setForeground(Theme.TEXT);
                }
            }
            label.setOpaque(true);
            return label;
        }
    }

    private static final class RoundedPanel extends JPanel {
        private final Color color;
        private final int radius;

        RoundedPanel(Color color, int radius) {
            this.color = color;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class FlatButton extends JButton {
        private final Color background;
        private final Color hover;
        private final Color foreground;
        private boolean active;
        private boolean over;

        FlatButton(String text, Color background, Color foreground) {
            super(text);
            this.background = background;
            this.foreground = foreground;
            this.hover = background.brighter();
            setForeground(foreground);
            setFont(Theme.FONT_BOLD.deriveFont(11f));
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    over = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    over = false;
                    repaint();
                }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = active ? new Color(30, 41, 59) : (over ? hover : background);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            if (active) {
                g2.setColor(new Color(129, 140, 248));
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class SimpleDocumentListener implements javax.swing.event.DocumentListener {
        private final Runnable action;

        SimpleDocumentListener(Runnable action) {
            this.action = action;
        }

        @Override
        public void insertUpdate(javax.swing.event.DocumentEvent event) {
            action.run();
        }

        @Override
        public void removeUpdate(javax.swing.event.DocumentEvent event) {
            action.run();
        }

        @Override
        public void changedUpdate(javax.swing.event.DocumentEvent event) {
            action.run();
        }
    }

    private static final class Theme {
        static final Color BG = new Color(248, 250, 252);
        static final Color SIDEBAR = new Color(15, 23, 42);
        static final Color CARD = Color.WHITE;
        static final Color TEXT = new Color(15, 23, 42);
        static final Color MUTED = new Color(100, 116, 139);
        static final Color BORDER = new Color(226, 232, 240);
        static final Color ACCENT = new Color(79, 70, 229);
        static final Color SUCCESS = new Color(16, 185, 129);
        static final Color ERROR = new Color(220, 38, 38);
        static final Font FONT = new Font("SansSerif", Font.PLAIN, 12);
        static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 12);
    }
}
