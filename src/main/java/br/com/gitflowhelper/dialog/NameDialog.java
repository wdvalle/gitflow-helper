package br.com.gitflowhelper.dialog;

import br.com.gitflow.tracker.GFTask;
import br.com.gitflowhelper.settings.GitFlowSettingsService;
import br.com.gitflowhelper.tasks.TasksBridge;
import br.com.gitflowhelper.util.BranchNameRefiner;
import br.com.gitflowhelper.util.GitFlowBranchType;
import br.com.gitflowhelper.util.PluginUtils;
import br.com.gitflowhelper.util.SafeHtml;
import br.com.gitflowhelper.util.TaskFormatter;
import com.intellij.icons.AllIcons;
import com.intellij.ide.BrowserUtil;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import git4idea.validators.GitRefNameValidator;
import com.intellij.ui.CollectionComboBoxModel;
import com.intellij.ui.ContextHelpLabel;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class NameDialog extends DialogWrapper {

    private final JTextField usernameField = new JTextField(40);
    private final JTextField nameField = new JTextField(40);
    private final boolean showIntegration;
    private ComboBox<GFTask> taskComboBox;
    private JEditorPane taskDescriptionPane;
    private JBScrollPane taskDetailScrollPane;
    private final JBCheckBox pushOnFinish;
    private final JBCheckBox activateTaskCheckBox;
    private final JLabel betaLabel;
    private JEditorPane jiraWarningPane;
    private final Consumer<NameResponse> onOk;
    private final String label;
    private final boolean showPush;
    private final Project project;
    private final GitFlowBranchType branchType;
    private final GFTask preSelectedTask;
    private boolean isComboLoading = false;
    private Timer loadingTimer;
    private int loadingDots = 0;
    private final TaskFormatter taskFormatter;

    public NameDialog(Project project, String titleText, String label, boolean showPush, boolean showIntegration, Consumer<NameResponse> onOk) {
        this(project, titleText, label, showPush, showIntegration, null, null, onOk);
    }

    public NameDialog(Project project, String titleText, String label, boolean showPush, boolean showIntegration, GitFlowBranchType branchType, Consumer<NameResponse> onOk) {
        this(project, titleText, label, showPush, showIntegration, branchType, null, onOk);
    }

    public NameDialog(Project project, String titleText, String label, boolean showPush, boolean showIntegration, GitFlowBranchType branchType, GFTask preSelectedTask, Consumer<NameResponse> onOk) {
        super(project);
        this.project = project;
        this.onOk = onOk;
        this.preSelectedTask = preSelectedTask;
        setTitle(titleText);
        this.label = label;
        this.showPush = showPush;
        this.showIntegration = showIntegration;
        this.branchType = branchType;
        this.taskFormatter = new TaskFormatter(project);
        this.usernameField.setText(GitFlowSettingsService.getInstance(project).getState().getPreferredUsername());
        this.pushOnFinish = new JBCheckBox("Push local branch when finished");
        this.activateTaskCheckBox = new JBCheckBox("Set task as active/started");
        this.activateTaskCheckBox.setSelected(true);
        this.activateTaskCheckBox.setEnabled(preSelectedTask != null);
        this.betaLabel = new JLabel(" (Beta for Jira)");
        this.betaLabel.setForeground(Color.ORANGE);
        this.betaLabel.setVisible(false);
        this.isComboLoading = true;
        ((AbstractDocument) nameField.getDocument()).setDocumentFilter( new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                    throws BadLocationException {
                if (text != null) {
                    text = text.replace(" ", "_");
                }
                super.insertString(fb, offset, text, attr);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                if (text != null) {
                    text = text.replace(" ", "_");
                }
                super.replace(fb, offset, length, text, attrs);
            }
        });

        initTasks();
        init();

        if (preSelectedTask != null) {
            taskComboBox.setSelectedItem(preSelectedTask);
            taskComboBox.setEnabled(false);
            betaLabel.setVisible(preSelectedTask.isJira());
            if (jiraWarningPane != null) {
                jiraWarningPane.setVisible(preSelectedTask.isJira());
            }
        }
    }

    private void initTasks() {
        if (!GitFlowSettingsService.getInstance(project).isIntegrateWithTasks()) {
            taskComboBox = new ComboBox<>(new CollectionComboBoxModel<>(new ArrayList<>()));
            return;
        }

        taskComboBox = new ComboBox<>();
        if (preSelectedTask != null) {
            List<GFTask> tasks = new ArrayList<>();
            tasks.add(preSelectedTask);
            taskComboBox.setModel(new CollectionComboBoxModel<>(tasks));
            isComboLoading = false;
        } else {
            taskComboBox.setModel(new CollectionComboBoxModel<>(new ArrayList<>()));
            taskComboBox.setSelectedItem(null);

            loadTasksAsync();

            if (isComboLoading) {
                loadingTimer = new Timer(250, e -> {
                    loadingDots = (loadingDots + 1) % 4;
                    if (taskComboBox != null) {
                        taskComboBox.repaint();
                    }
                });
                loadingTimer.start();
            }
        }

        taskComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof GFTask task) {
                    setText(task.getPresentableId() + ": " + task.getSummary());
                    setIcon(task.getIcon());
                } else {
                    if (isComboLoading) {
                        setText("Loading tasks" + ".".repeat(loadingDots));
                        setIcon(AllIcons.Actions.BuildLoadChanges);
                    } else {
                        setText("None (No task linked)");
                        setIcon(null);
                    }
                }
                return this;
            }
        });

        taskComboBox.addActionListener(e -> {
            try {
                GFTask selectedTask = (GFTask) taskComboBox.getSelectedItem();
                if (selectedTask != null) {
                    nameField.setText(BranchNameRefiner.slugify(selectedTask));
                    updateTaskDetailPanel(selectedTask);
                    betaLabel.setVisible(selectedTask.isJira());
                    if (jiraWarningPane != null) {
                        jiraWarningPane.setVisible(selectedTask.isJira());
                    }
                    if (activateTaskCheckBox != null) {
                        activateTaskCheckBox.setEnabled(true);
                    }
                } else {
                    if (taskDetailScrollPane != null) {
                        taskDetailScrollPane.setVisible(false);
                    }
                    betaLabel.setVisible(false);
                    if (jiraWarningPane != null) {
                        jiraWarningPane.setVisible(false);
                    }
                    if (activateTaskCheckBox != null) {
                        activateTaskCheckBox.setEnabled(false);
                    }
                }
            } catch (Exception ex) {
                PluginUtils.logError(project, "Error loading task details: " +  PluginUtils.getStackTrace(ex));
            }
        });
    }

    private void loadTasksAsync() {
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            List<GFTask> tasks = getTaskModel();
            if (tasks != null && !project.isDisposed()) {
                SwingUtilities.invokeLater(() -> {
                    if (project.isDisposed() || taskComboBox == null) return;
                    taskComboBox.setModel(new CollectionComboBoxModel<>(tasks));
                    taskComboBox.setSelectedItem(null);
                    taskComboBox.revalidate();
                    isComboLoading = false;
                    if (loadingTimer != null) {
                        loadingTimer.stop();
                    }
                    taskComboBox.repaint();
                });
            }
        });
    }

    private List<GFTask> getTaskModel() {
        TasksBridge bridge = TasksBridge.getInstance();
        if (bridge == null) return new ArrayList<>();
        return bridge.getAvailableTasks(project);
    }

    private void updateTaskDetailPanel(GFTask task) {
        if (taskDetailScrollPane == null) return;

        taskDescriptionPane.setText(taskFormatter.formatTaskDetail(task));
        taskDescriptionPane.setCaretPosition(0);
        taskDetailScrollPane.setVisible(true);

        Window window = SwingUtilities.getWindowAncestor(taskDetailScrollPane);
        if (window != null) {
            window.revalidate();
            window.repaint();
            Dimension current = window.getSize();
            Dimension preferred = window.getPreferredSize();
            // Only grow the dialog, never shrink it
            int newWidth = Math.max(current.width, preferred.width);
            int newHeight = Math.max(current.height, preferred.height);
            if (newWidth != current.width || newHeight != current.height) {
                window.setSize(newWidth, newHeight);
            }
        }
    }

    @Override
    protected JComponent createCenterPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setMinimumSize(new Dimension(500, 0));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = JBUI.insets(4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        int currentGridY = 0;

        // Preferred username field row
        if (GitFlowSettingsService.getInstance(project).isIntegrateWithTasks() && showIntegration) {
            gbc.gridx = 0;
            gbc.gridy = currentGridY;
            gbc.weightx = 0;
            gbc.gridwidth = 1;

            JPanel usernameLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
            usernameLabelPanel.add(new JLabel("Preferred username:"));
            usernameLabelPanel.add(ContextHelpLabel.create("Your username on the task server."));
            panel.add(usernameLabelPanel, gbc);

            gbc.gridx = 1;
            gbc.gridy = currentGridY;
            gbc.weightx = 1.0;
            gbc.gridwidth = GridBagConstraints.REMAINDER;
            panel.add(usernameField, gbc);
            currentGridY++;

            // Task selector row
            gbc.gridx = 0;
            gbc.gridy = currentGridY;
            gbc.weightx = 0;
            gbc.gridwidth = 1;

            JPanel taskLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
            taskLabelPanel.add(new JLabel("Task:"));
            taskLabelPanel.add(ContextHelpLabel.create("Optional. Select a task to link, or leave as 'None' to create a branch manually."));
            panel.add(taskLabelPanel, gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            gbc.gridwidth = GridBagConstraints.REMAINDER;

            JPanel taskPanel = new JPanel(new BorderLayout(5, 0));
            taskPanel.add(taskComboBox, BorderLayout.CENTER);

            panel.add(taskPanel, gbc);
            currentGridY++;

            // Jira compatibility warning row
            jiraWarningPane = new JEditorPane("text/html", "");
            jiraWarningPane.setEditable(false);
            jiraWarningPane.setOpaque(false);
            jiraWarningPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
            jiraWarningPane.setText(
                "<html><body style='margin:0;padding:0;'>" +
                "<span style='color:orange;font-size:11px;'>" +
                "&#9888; For Jira integration to work correctly, IntelliJ IDEA or<br/> " +
                      "JetBrains Platform version 2025.2.2 or later is required.<br/> " +
                      "Please make sure your IDE is compatible.</span>" +
                "<span style='color:blue;font-size:11px;'>" +
                " <a href='https://youtrack.jetbrains.com/issue/IJPL-202715/Jira-Task-Server-integration-fails-The-requested-API-has-been-removed-error-when-fetching-tasks'>Details here.</a>" +
                "</span>" +
                "</body></html>"
            );
            jiraWarningPane.addHyperlinkListener(e -> {
                if (HyperlinkEvent.EventType.ACTIVATED.equals(e.getEventType())) {
                    BrowserUtil.browse(e.getURL());
                }
            });
            jiraWarningPane.setVisible(false);

            gbc.gridx = 1;
            gbc.gridy = currentGridY;
            gbc.weightx = 1.0;
            gbc.gridwidth = GridBagConstraints.REMAINDER;
            panel.add(jiraWarningPane, gbc);
            currentGridY++;

            // Task detail row
            taskDescriptionPane = new JEditorPane("text/html", "");
            taskDescriptionPane.setEditable(false);
            taskDescriptionPane.setBackground(panel.getBackground());
            taskDescriptionPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
            taskDescriptionPane.addHyperlinkListener(e -> {
                if (HyperlinkEvent.EventType.ACTIVATED.equals(e.getEventType())) {
                    SafeHtml.browseIfWebUrl(e.getURL());
                }
            });

            taskDetailScrollPane = new JBScrollPane(taskDescriptionPane);
            taskDetailScrollPane.setPreferredSize(new Dimension(0, 150));
            taskDetailScrollPane.setMinimumSize(new Dimension(0, 100));
            taskDetailScrollPane.setVisible(false);

            gbc.gridx = 1;
            gbc.gridy = currentGridY;
            gbc.weightx = 1.0;
            gbc.weighty = 0.5;
            gbc.gridwidth = GridBagConstraints.REMAINDER;
            gbc.fill = GridBagConstraints.BOTH;
            panel.add(taskDetailScrollPane, gbc);
            currentGridY++;

            gbc.weighty = 0.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.gridx = 1;
            gbc.gridy = currentGridY;
            gbc.weightx = 1.0;
            gbc.gridwidth = GridBagConstraints.REMAINDER;
            JPanel activatePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            activatePanel.add(activateTaskCheckBox);
            activatePanel.add(betaLabel);
            panel.add(activatePanel, gbc);
            currentGridY++;
        }

        // Name field row
        gbc.gridx = 0;
        gbc.gridy = currentGridY;
        gbc.weightx = 0;
        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(new JLabel(label + ":"), gbc);

        gbc.gridx = 1;
        gbc.gridy = currentGridY;
        gbc.weightx = 1.0;
        gbc.gridwidth = GridBagConstraints.REMAINDER;
        panel.add(nameField, gbc);
        currentGridY++;

        if (showPush) {
            gbc.gridx = 1;
            gbc.gridy = currentGridY;
            gbc.weightx = 1.0;
            gbc.gridwidth = GridBagConstraints.REMAINDER;
            panel.add(pushOnFinish, gbc);
            currentGridY++;
        }

        // Add a vertical filler to push components to the top
        gbc.gridx = 0;
        gbc.gridy = currentGridY;
        gbc.gridwidth = GridBagConstraints.REMAINDER;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.VERTICAL;
        panel.add(Box.createVerticalGlue(), gbc);

        return panel;
    }

    @Override
    protected @Nullable ValidationInfo doValidate() {
        String name = nameField.getText();
        if (name == null || name.trim().isEmpty()) {
            return new ValidationInfo("Branch name cannot be empty.", nameField);
        }
        if (!GitRefNameValidator.getInstance().checkInput(name.trim())) {
            return new ValidationInfo("Invalid branch name. It must be a valid Git reference name and cannot start with '-'.", nameField);
        }
        return null;
    }

    @Override
    protected void doOKAction() {
        String name = nameField.getText();
        if (name == null || name.trim().isEmpty()) {
            return;
        }

        String username = usernameField.getText();
        GitFlowSettingsService.getInstance(project).getState().setPreferredUsername(username);

        GFTask selectedTask = taskComboBox != null ? (GFTask) taskComboBox.getSelectedItem() : null;
        boolean activate = selectedTask != null && activateTaskCheckBox != null && activateTaskCheckBox.isEnabled() && activateTaskCheckBox.isSelected();
        onOk.accept(new NameResponse(name, pushOnFinish.isSelected(), selectedTask, activate, username));
        super.doOKAction();
    }

    @Override
    protected void dispose() {
        if (loadingTimer != null) {
            loadingTimer.stop();
        }
        super.dispose();
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return nameField;
    }
}
