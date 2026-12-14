package br.com.gitflowhelper.toolwindow.issues;

import br.com.gitflowhelper.toolwindow.ci.PipelineHeaderPanel;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.DocumentAdapter;
import com.intellij.ui.IdeBorderFactory;
import com.intellij.ui.JBColor;
import com.intellij.ui.SearchTextField;
import com.intellij.ui.SideBorder;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import java.awt.*;
import java.util.List;

/**
 * Modern top header bar for the Issues tab, combining title + count badge,
 * live search field, state filter, sort selector, and reload button.
 */
public class IssuesHeaderPanel extends JPanel {

    private final JLabel titleLabel = new JLabel("Issues");
    private final IssueBadgeUtil.PillBadge countBadge = new IssueBadgeUtil.PillBadge();
    private final JLabel loadingLabel = new JLabel("Syncing...");

    private final SearchTextField searchField = new SearchTextField(false);
    private final ComboBox<String> stateFilterCombo = new ComboBox<>();
    private final ComboBox<IssueFilterSortHelper.SortOrder> sortCombo =
            new ComboBox<>(IssueFilterSortHelper.SortOrder.values());

    private final PipelineHeaderPanel.HeaderActionButton reloadButton =
            new PipelineHeaderPanel.HeaderActionButton(AllIcons.Actions.Refresh, "Reload tasks from server");

    private boolean updatingCombos = false;
    private Runnable onFilterChanged;
    private Runnable onReloadRequested;

    public IssuesHeaderPanel() {
        super(new BorderLayout(JBUI.scale(10), 0));
        setBorder(BorderFactory.createCompoundBorder(
                IdeBorderFactory.createBorder(SideBorder.BOTTOM),
                new EmptyBorder(6, 12, 6, 10)
        ));
        setBackground(new JBColor(new Color(250, 251, 252), new Color(38, 40, 42)));

        // Left: Title + Count Pill + Syncing indicator
        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(6), 0));
        leftPanel.setOpaque(false);

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 12.5f));
        titleLabel.setIcon(AllIcons.Toolwindows.ToolWindowTodo);
        titleLabel.setIconTextGap(JBUI.scale(6));
        leftPanel.add(titleLabel);

        countBadge.setCompact(true);
        countBadge.setBadge("0", IssueBadgeUtil.colorsForTone(IssueBadgeUtil.StatusTone.NEUTRAL));
        leftPanel.add(countBadge);

        loadingLabel.setFont(loadingLabel.getFont().deriveFont(Font.ITALIC, 11f));
        loadingLabel.setForeground(JBColor.GRAY);
        loadingLabel.setVisible(false);
        leftPanel.add(loadingLabel);

        add(leftPanel, BorderLayout.WEST);

        // Center: Search field
        searchField.getTextEditor().getEmptyText().setText("Filter by ID, summary, assignee, or state...");
        searchField.setPreferredSize(new Dimension(JBUI.scale(240), JBUI.scale(26)));
        searchField.addDocumentListener(new DocumentAdapter() {
            @Override
            protected void textChanged(@NotNull DocumentEvent e) {
                fireFilterChanged();
            }
        });

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setOpaque(false);
        centerPanel.add(searchField, BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        // Right: State filter + Sort selector + Reload button
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, JBUI.scale(6), 0));
        rightPanel.setOpaque(false);

        stateFilterCombo.addItem(IssueFilterSortHelper.ALL_STATES);
        stateFilterCombo.setToolTipText("Filter issues by state");
        stateFilterCombo.setPrototypeDisplayValue("In Progress...");
        stateFilterCombo.addActionListener(e -> {
            if (!updatingCombos) {
                fireFilterChanged();
            }
        });
        rightPanel.add(stateFilterCombo);

        sortCombo.setToolTipText("Sort issues");
        sortCombo.setSelectedItem(IssueFilterSortHelper.SortOrder.ID);
        sortCombo.addActionListener(e -> {
            if (!updatingCombos) {
                fireFilterChanged();
            }
        });
        rightPanel.add(sortCombo);

        reloadButton.addActionListener(e -> {
            if (onReloadRequested != null) {
                onReloadRequested.run();
            }
        });
        rightPanel.add(reloadButton);

        add(rightPanel, BorderLayout.EAST);
    }

    public void setOnFilterChanged(@Nullable Runnable onFilterChanged) {
        this.onFilterChanged = onFilterChanged;
    }

    public void setOnReloadRequested(@Nullable Runnable onReloadRequested) {
        this.onReloadRequested = onReloadRequested;
    }

    public @NotNull String getSearchQuery() {
        return searchField.getText() != null ? searchField.getText() : "";
    }

    public void clearSearch() {
        searchField.setText("");
    }

    public void resetFilters() {
        updatingCombos = true;
        try {
            searchField.setText("");
            stateFilterCombo.setSelectedItem(IssueFilterSortHelper.ALL_STATES);
        } finally {
            updatingCombos = false;
        }
        fireFilterChanged();
    }

    public @NotNull String getSelectedState() {
        Object selected = stateFilterCombo.getSelectedItem();
        return selected != null ? selected.toString() : IssueFilterSortHelper.ALL_STATES;
    }

    public @NotNull IssueFilterSortHelper.SortOrder getSelectedSortOrder() {
        Object selected = sortCombo.getSelectedItem();
        return selected instanceof IssueFilterSortHelper.SortOrder order
                ? order
                : IssueFilterSortHelper.SortOrder.ID;
    }

    public void updateAvailableStates(@NotNull List<String> states) {
        updatingCombos = true;
        try {
            String previous = getSelectedState();
            stateFilterCombo.removeAllItems();
            for (String state : states) {
                stateFilterCombo.addItem(state);
            }
            if (states.contains(previous)) {
                stateFilterCombo.setSelectedItem(previous);
            } else {
                stateFilterCombo.setSelectedItem(IssueFilterSortHelper.ALL_STATES);
            }
            stateFilterCombo.setVisible(states.size() > 1);
        } finally {
            updatingCombos = false;
        }
    }

    public void updateCount(int visibleCount, int totalCount) {
        String text = (visibleCount == totalCount)
                ? String.valueOf(totalCount)
                : visibleCount + " / " + totalCount;
        IssueBadgeUtil.StatusTone tone = totalCount > 0
                ? IssueBadgeUtil.StatusTone.IN_PROGRESS
                : IssueBadgeUtil.StatusTone.NEUTRAL;
        countBadge.setBadge(text, IssueBadgeUtil.colorsForTone(tone));
    }

    public void setLoading(boolean loading, boolean canReload) {
        loadingLabel.setVisible(loading);
        reloadButton.setEnabled(!loading && canReload);
        reloadButton.setToolTipText(loading
                ? "Loading tasks..."
                : (canReload ? "Reload tasks from server" : "Task integration is disabled"));
    }

    private void fireFilterChanged() {
        if (onFilterChanged != null) {
            onFilterChanged.run();
        }
    }
}
