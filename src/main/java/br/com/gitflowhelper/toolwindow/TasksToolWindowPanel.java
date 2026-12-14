package br.com.gitflowhelper.toolwindow;

import br.com.gitflow.tracker.GFTask;
import br.com.gitflowhelper.events.GitFlowSettingsListener;
import br.com.gitflowhelper.events.GitFlowTaskListener;
import br.com.gitflowhelper.settings.GitFlowSettingsService;
import br.com.gitflowhelper.tasks.TasksBridge;
import br.com.gitflowhelper.toolwindow.issues.IssueDetailPanel;
import br.com.gitflowhelper.toolwindow.issues.IssueFilterSortHelper;
import br.com.gitflowhelper.toolwindow.issues.IssueListCellRenderer;
import br.com.gitflowhelper.toolwindow.issues.IssuesHeaderPanel;
import br.com.gitflowhelper.util.ActionParamsService;
import br.com.gitflowhelper.util.PluginUtils;
import br.com.gitflowhelper.util.SafeHtml;
import com.intellij.icons.AllIcons;
import com.intellij.ide.ActivityTracker;
import com.intellij.ide.BrowserUtil;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.DataKey;
import com.intellij.openapi.actionSystem.DataProvider;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.ShowSettingsUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.ui.CollectionListModel;
import com.intellij.ui.OnePixelSplitter;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.messages.MessageBusConnection;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.StatusText;
import git4idea.repo.GitRepository;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Modern Issues tab panel for the GitFlow Tool Window.
 * Combines a unified header bar (search, state filter, sort, reload),
 * a two-line card-style issue list, and a rich detail inspector with
 * contextual quick actions and asynchronous detail enrichment.
 */
public class TasksToolWindowPanel extends JPanel implements DataProvider, Disposable {

    public static final DataKey<GFTask> SELECTED_TASK = DataKey.create("SELECTED_TASK");
    private static final String TOOLBAR_PLACE = "TasksToolWindowToolbar";

    private final Project project;
    private final IssuesHeaderPanel headerPanel;
    private final JBList<GFTask> taskList;
    private final IssueListCellRenderer listRenderer;
    private final IssueDetailPanel detailPanel;
    private final List<GFTask> allTasks = new ArrayList<>();
    private final AtomicLong selectionVersion = new AtomicLong(0);

    private boolean loading;
    private String activeTaskId;
    private Runnable onNewContent;

    public TasksToolWindowPanel(Project project) {
        super(new BorderLayout());
        this.project = project;

        // Top unified header
        this.headerPanel = new IssuesHeaderPanel();
        headerPanel.setOnFilterChanged(this::filterTasks);
        headerPanel.setOnReloadRequested(this::loadTasksAsync);
        add(headerPanel, BorderLayout.NORTH);

        // Master list with modern 2-line card renderer
        this.listRenderer = new IssueListCellRenderer();
        this.taskList = new JBList<>(new CollectionListModel<>());
        taskList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskList.setCellRenderer(listRenderer);
        taskList.setBorder(JBUI.Borders.empty(4, 0));
        installListInteractions();

        taskList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onTaskSelectionChanged(taskList.getSelectedValue());
            }
        });

        // Right detail inspector
        this.detailPanel = new IssueDetailPanel();
        detailPanel.setCallbacks(
                () -> executeAction("GitFlowHelper.FeatureStartAction"),
                () -> executeAction("GitFlowHelper.HotfixStartAction")
        );

        JBScrollPane listScrollPane = new JBScrollPane(taskList);
        listScrollPane.setBorder(JBUI.Borders.empty());
        listScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        OnePixelSplitter splitter = new OnePixelSplitter(false, 0.34f);
        splitter.setFirstComponent(listScrollPane);
        splitter.setSecondComponent(detailPanel);
        add(splitter, BorderLayout.CENTER);

        updateEmptyText();
        updateHeaderLoadingState();
        updateQuickActionStates();

        MessageBusConnection bus = project.getMessageBus().connect(this);
        bus.subscribe(GitFlowTaskListener.TOPIC, this::loadTasksAsync);
        bus.subscribe(GitRepository.GIT_REPO_CHANGE, repository ->
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (!project.isDisposed()) {
                        updateQuickActionStates();
                    }
                })
        );
        bus.subscribe(GitFlowSettingsListener.TOPIC, () ->
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (!project.isDisposed()) {
                        updateHeaderLoadingState();
                        updateQuickActionStates();
                    }
                })
        );

        loadTasksAsync();
    }

    private void installListInteractions() {
        taskList.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int idx = taskList.locationToIndex(e.getPoint());
                Rectangle bounds = idx >= 0 ? taskList.getCellBounds(idx, idx) : null;
                int effectiveIdx = (bounds != null && bounds.contains(e.getPoint())) ? idx : -1;
                if (effectiveIdx != listRenderer.getHoveredIndex()) {
                    listRenderer.setHoveredIndex(effectiveIdx);
                    taskList.repaint();
                }
            }
        });

        taskList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                if (listRenderer.getHoveredIndex() != -1) {
                    listRenderer.setHoveredIndex(-1);
                    taskList.repaint();
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                maybeShowContextMenu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeShowContextMenu(e);
            }
        });
    }

    private void maybeShowContextMenu(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int idx = taskList.locationToIndex(e.getPoint());
        if (idx < 0) return;
        Rectangle bounds = taskList.getCellBounds(idx, idx);
        if (bounds == null || !bounds.contains(e.getPoint())) return;

        taskList.setSelectedIndex(idx);
        GFTask task = taskList.getSelectedValue();
        if (task == null) return;

        JPopupMenu menu = new JPopupMenu();

        JMenuItem startFeatureItem = new JMenuItem("Start Feature", AllIcons.Toolwindows.ToolWindowRun);
        startFeatureItem.setEnabled(isFeatureStartEnabled());
        startFeatureItem.addActionListener(ev -> executeAction("GitFlowHelper.FeatureStartAction"));
        menu.add(startFeatureItem);

        JMenuItem startHotfixItem = new JMenuItem("Start Hotfix", AllIcons.Actions.Execute);
        startHotfixItem.setEnabled(isHotfixStartEnabled());
        startHotfixItem.addActionListener(ev -> executeAction("GitFlowHelper.HotfixStartAction"));
        menu.add(startHotfixItem);

        menu.addSeparator();

        JMenuItem copyIdItem = new JMenuItem("Copy Issue ID", AllIcons.Actions.Copy);
        copyIdItem.setEnabled(!task.getPresentableId().isEmpty());
        copyIdItem.addActionListener(ev -> {
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(task.getPresentableId()), null);
            } catch (Exception ignored) {
            }
        });
        menu.add(copyIdItem);

        String url = task.getIssueUrl();
        JMenuItem openBrowserItem = new JMenuItem("Open in Browser", AllIcons.Ide.External_link_arrow);
        openBrowserItem.setEnabled(SafeHtml.isWebUrl(url));
        openBrowserItem.addActionListener(ev -> {
            if (SafeHtml.isWebUrl(url)) {
                BrowserUtil.browse(url);
            }
        });
        menu.add(openBrowserItem);

        menu.show(taskList, e.getX(), e.getY());
    }

    private void onTaskSelectionChanged(@Nullable GFTask selectedTask) {
        long version = selectionVersion.incrementAndGet();
        if (selectedTask == null) {
            detailPanel.showEmpty();
            updateQuickActionStates();
            ActivityTracker.getInstance().inc();
            return;
        }

        boolean needsEnrichment = selectedTask.getAssignees().isEmpty();
        detailPanel.showTask(selectedTask, isActiveTask(selectedTask), needsEnrichment);
        updateQuickActionStates();
        ActivityTracker.getInstance().inc();

        if (needsEnrichment) {
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                TasksBridge bridge = TasksBridge.getInstance();
                if (bridge != null && !project.isDisposed()) {
                    bridge.enrichTaskDetails(project, selectedTask);
                }
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (!project.isDisposed()
                            && selectionVersion.get() == version
                            && taskList.getSelectedValue() == selectedTask) {
                        detailPanel.showTask(selectedTask, isActiveTask(selectedTask), false);
                        taskList.repaint();
                    }
                });
            });
        }
    }

    private void executeAction(@NotNull String actionId) {
        AnAction action = ActionManager.getInstance().getAction(actionId);
        if (action != null) {
            ActionManager.getInstance().tryToExecute(
                    action,
                    null,
                    this,
                    TOOLBAR_PLACE,
                    true
            );
        }
    }

    private boolean isFeatureStartEnabled() {
        if (project.isDisposed() || taskList.getSelectedValue() == null) return false;
        GitFlowSettingsService settings = GitFlowSettingsService.getInstance(project);
        if (settings.getSelectedRepositories().isEmpty() || StringUtil.isEmpty(settings.getMainBranch())) {
            return false;
        }
        String currentBranch = ActionParamsService.getBranchName(project);
        return currentBranch != null && currentBranch.equals(settings.getDevelopBranch());
    }

    private boolean isHotfixStartEnabled() {
        if (project.isDisposed() || taskList.getSelectedValue() == null) return false;
        GitFlowSettingsService settings = GitFlowSettingsService.getInstance(project);
        if (settings.getSelectedRepositories().isEmpty() || StringUtil.isEmpty(settings.getMainBranch())) {
            return false;
        }
        String currentBranch = ActionParamsService.getBranchName(project);
        return currentBranch != null && currentBranch.equals(settings.getMainBranch());
    }

    private void updateQuickActionStates() {
        detailPanel.updateActionStates(isFeatureStartEnabled(), isHotfixStartEnabled());
    }

    private boolean isActiveTask(@Nullable GFTask task) {
        if (task == null || activeTaskId == null || activeTaskId.isBlank()) {
            return false;
        }
        return activeTaskId.equals(task.getId()) || activeTaskId.equals(task.getPresentableId());
    }

    /** Registers a callback invoked whenever task content is loaded/updated. */
    public void setOnNewContent(Runnable onNewContent) {
        this.onNewContent = onNewContent;
    }

    public void loadTasksAsync() {
        if (!GitFlowSettingsService.getInstance(project).isIntegrateWithTasks()) {
            allTasks.clear();
            activeTaskId = null;
            listRenderer.setActiveTaskId(null);
            headerPanel.updateAvailableStates(IssueFilterSortHelper.collectDistinctStates(allTasks));
            filterTasks();
            updateHeaderLoadingState();
            return;
        }
        loading = true;
        updateEmptyText();
        updateHeaderLoadingState();
        ActivityTracker.getInstance().inc();

        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            List<GFTask> tasks = getTasks();
            TasksBridge bridge = TasksBridge.getInstance();
            String currentActiveId = bridge != null ? bridge.getActiveTaskId(project) : null;

            ApplicationManager.getApplication().invokeLater(() -> {
                try {
                    if (!project.isDisposed()) {
                        allTasks.clear();
                        allTasks.addAll(tasks);
                        activeTaskId = currentActiveId;
                        listRenderer.setActiveTaskId(currentActiveId);
                        headerPanel.updateAvailableStates(IssueFilterSortHelper.collectDistinctStates(allTasks));
                        filterTasks();
                        if (onNewContent != null) {
                            onNewContent.run();
                        }
                    }
                } finally {
                    loading = false;
                    updateEmptyText();
                    updateHeaderLoadingState();
                    ActivityTracker.getInstance().inc();
                }
            });
        });
    }

    private void filterTasks() {
        GFTask previouslySelected = taskList.getSelectedValue();
        String previousId = previouslySelected != null ? previouslySelected.getId() : null;

        List<GFTask> filtered = IssueFilterSortHelper.filterAndSort(
                allTasks,
                headerPanel.getSearchQuery(),
                headerPanel.getSelectedState(),
                headerPanel.getSelectedSortOrder()
        );

        taskList.setModel(new CollectionListModel<>(filtered));
        headerPanel.updateCount(filtered.size(), allTasks.size());

        // Restore selection if the previously selected task is still visible
        if (previousId != null) {
            for (int i = 0; i < filtered.size(); i++) {
                if (Objects.equals(previousId, filtered.get(i).getId())) {
                    taskList.setSelectedIndex(i);
                    break;
                }
            }
        }
        if (taskList.getSelectedValue() == null) {
            detailPanel.showEmpty();
            updateQuickActionStates();
        }
        updateEmptyText();
    }

    private void updateHeaderLoadingState() {
        boolean integrate = !project.isDisposed() && GitFlowSettingsService.getInstance(project).isIntegrateWithTasks();
        headerPanel.setLoading(loading, integrate);
    }

    private void updateEmptyText() {
        StatusText emptyText = taskList.getEmptyText();
        emptyText.clear();

        if (loading) {
            emptyText.setText("Loading tasks...");
            return;
        }

        if (PluginUtils.isTasksPluginMissing()) {
            emptyText.setText("Task Management plugin is not installed or disabled");
            emptyText.appendLine("Open ");
            emptyText.appendText("Plugins settings", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES, e ->
                    ShowSettingsUtil.getInstance().showSettingsDialog(project, "Plugins"));
            emptyText.appendLine(" to install it.");
            return;
        }

        if (!GitFlowSettingsService.getInstance(project).isIntegrateWithTasks()) {
            emptyText.setText("Task integration is disabled");
            emptyText.appendLine("Enable it in ");
            emptyText.appendText("Git Flow Helper settings", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES, e -> {
                AnAction action = ActionManager.getInstance().getAction("GitFlowHelper.IntegrateWithTasksAction");
                if (action != null) {
                    ActionManager.getInstance().tryToExecute(
                            action,
                            null,
                            this,
                            ActionPlaces.TOOLWINDOW_CONTENT,
                            true
                    );
                }
            });
            return;
        }

        TasksBridge bridge = TasksBridge.getInstance();
        if (bridge == null || !bridge.hasConfiguredServers(project)) {
            emptyText.setText("No task servers configured");
            emptyText.appendLine("Go to ");
            emptyText.appendText("Settings -> Tools -> Tasks -> Servers", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES, e -> {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, "Tasks");
                loadTasksAsync();
            });
            emptyText.appendLine(" to configure access to a task server.");
            return;
        }

        String query = headerPanel.getSearchQuery().trim();
        String selectedState = headerPanel.getSelectedState();
        boolean hasStateFilter = !IssueFilterSortHelper.ALL_STATES.equalsIgnoreCase(selectedState);

        if (!query.isEmpty() || hasStateFilter) {
            String filterDesc = !query.isEmpty() ? "'" + query + "'" : "state '" + selectedState + "'";
            emptyText.setText("No tasks match " + filterDesc);
            emptyText.appendLine("Reset filters", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES, e -> headerPanel.resetFilters());
            emptyText.appendText(" to see all tasks.");
            return;
        }

        emptyText.setText("No tasks found");
        emptyText.appendLine("Check your task server queries or click Reload.");
    }

    private List<GFTask> getTasks() {
        TasksBridge bridge = TasksBridge.getInstance();
        if (bridge == null) return new ArrayList<>();
        // strip the leading null entry that getAvailableTasks adds for combo boxes
        return bridge.getAvailableTasks(project).stream()
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public @Nullable Object getData(@NotNull String dataId) {
        if (SELECTED_TASK.is(dataId)) {
            return taskList.getSelectedValue();
        }
        return null;
    }

    @Override
    public void dispose() {
        detailPanel.dispose();
    }
}
