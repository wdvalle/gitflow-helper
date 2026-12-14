package br.com.gitflowhelper.toolwindow.issues;

import br.com.gitflow.tracker.GFTask;
import com.intellij.ui.JBColor;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Date;

/**
 * Modern two-line card-style cell renderer for {@link GFTask} items in the Issues tab.
 */
public class IssueListCellRenderer extends JPanel implements ListCellRenderer<GFTask> {

    private static final Color SELECTED_BG = new JBColor(new Color(224, 238, 255), new Color(43, 62, 86));
    private static final Color SELECTED_BORDER = new JBColor(new Color(142, 186, 240), new Color(76, 114, 162));
    private static final Color HOVER_BG = new JBColor(new Color(242, 245, 249), new Color(48, 51, 56));
    private static final Color SEPARATOR_COLOR = new JBColor(new Color(234, 237, 241), new Color(52, 55, 60));
    private static final Color KEY_COLOR = new JBColor(new Color(34, 92, 174), new Color(126, 178, 248));
    private static final Color MUTED_TEXT = new JBColor(new Color(110, 118, 129), new Color(148, 156, 168));

    private final JLabel iconLabel = new JLabel();
    private final JLabel keyLabel = new JLabel();
    private final IssueBadgeUtil.PillBadge activeBadge = new IssueBadgeUtil.PillBadge();
    private final JLabel summaryLabel = new JLabel();

    private final IssueBadgeUtil.PillBadge stateBadge = new IssueBadgeUtil.PillBadge();
    private final JLabel assigneeLabel = new JLabel();
    private final JLabel dateLabel = new JLabel();

    private boolean isSelectedRow;
    private boolean isHoveredRow;
    private boolean showBottomDivider;
    private int hoveredIndex = -1;
    private String activeTaskId;

    public IssueListCellRenderer() {
        super(new BorderLayout(0, JBUI.scale(4)));
        setOpaque(false);
        setBorder(JBUI.Borders.empty(8, 12, 8, 12));

        // Top row: [Icon] [Key] [Active?] [Summary...]
        JPanel topRow = new JPanel(new BorderLayout(JBUI.scale(6), 0));
        topRow.setOpaque(false);

        JPanel keyGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(5), 0));
        keyGroup.setOpaque(false);
        keyGroup.add(iconLabel);

        keyLabel.setFont(keyLabel.getFont().deriveFont(Font.BOLD, 12f));
        keyLabel.setForeground(KEY_COLOR);
        keyLabel.putClientProperty("html.disable", Boolean.TRUE);
        keyGroup.add(keyLabel);

        activeBadge.setCompact(true);
        activeBadge.setBadge("Active", IssueBadgeUtil.activeTaskColors());
        activeBadge.setVisible(false);
        keyGroup.add(activeBadge);

        summaryLabel.setFont(summaryLabel.getFont().deriveFont(Font.PLAIN, 12.5f));
        summaryLabel.putClientProperty("html.disable", Boolean.TRUE);

        topRow.add(keyGroup, BorderLayout.WEST);
        topRow.add(summaryLabel, BorderLayout.CENTER);

        // Bottom row: [State Pill] [Assignee]          [Date]
        JPanel bottomRow = new JPanel(new BorderLayout(JBUI.scale(8), 0));
        bottomRow.setOpaque(false);
        bottomRow.setBorder(JBUI.Borders.emptyLeft(20));

        JPanel metaLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(6), 0));
        metaLeft.setOpaque(false);

        stateBadge.setCompact(true);
        metaLeft.add(stateBadge);

        assigneeLabel.setFont(assigneeLabel.getFont().deriveFont(Font.PLAIN, 11f));
        assigneeLabel.setForeground(MUTED_TEXT);
        assigneeLabel.putClientProperty("html.disable", Boolean.TRUE);
        metaLeft.add(assigneeLabel);

        dateLabel.setFont(dateLabel.getFont().deriveFont(Font.PLAIN, 11f));
        dateLabel.setForeground(MUTED_TEXT);

        bottomRow.add(metaLeft, BorderLayout.WEST);
        bottomRow.add(dateLabel, BorderLayout.EAST);

        add(topRow, BorderLayout.NORTH);
        add(bottomRow, BorderLayout.SOUTH);
    }

    public void setHoveredIndex(int hoveredIndex) {
        this.hoveredIndex = hoveredIndex;
    }

    public int getHoveredIndex() {
        return hoveredIndex;
    }

    public void setActiveTaskId(@Nullable String activeTaskId) {
        this.activeTaskId = activeTaskId;
    }

    @Override
    public Component getListCellRendererComponent(
            JList<? extends GFTask> list,
            GFTask task,
            int index,
            boolean isSelected,
            boolean cellHasFocus
    ) {
        this.isSelectedRow = isSelected;
        this.isHoveredRow = !isSelected && index == hoveredIndex;
        this.showBottomDivider = !isSelected && !isHoveredRow && index < list.getModel().getSize() - 1;

        if (task != null) {
            iconLabel.setIcon(task.getIcon());
            keyLabel.setText(task.getPresentableId());
            summaryLabel.setText(task.getSummary());
            summaryLabel.setForeground(list.getForeground());

            boolean isActive = isActiveTask(task);
            activeBadge.setVisible(isActive);

            String state = task.getState();
            if (state != null && !state.isBlank()) {
                stateBadge.setBadge(state, IssueBadgeUtil.colorsForState(state));
            } else {
                stateBadge.setBadge("", IssueBadgeUtil.colorsForTone(IssueBadgeUtil.StatusTone.NEUTRAL));
            }

            String assignees = task.getAssignees();
            if (assignees != null && !assignees.isBlank()) {
                assigneeLabel.setText("@" + assignees);
                assigneeLabel.setVisible(true);
            } else {
                assigneeLabel.setText("");
                assigneeLabel.setVisible(false);
            }

            Date date = task.getUpdatedDate() != null ? task.getUpdatedDate() : task.getCreatedDate();
            String relDate = IssueBadgeUtil.formatRelativeDate(date);
            dateLabel.setText(relDate);
            dateLabel.setVisible(!relDate.isEmpty());
        }

        return this;
    }

    private boolean isActiveTask(@NotNull GFTask task) {
        if (activeTaskId == null || activeTaskId.isBlank()) {
            return false;
        }
        String id = task.getId();
        return activeTaskId.equals(id) || activeTaskId.equals(task.getPresentableId());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int insetX = JBUI.scale(6);
            int insetY = JBUI.scale(2);

            if (isSelectedRow) {
                RoundRectangle2D.Double card = new RoundRectangle2D.Double(
                        insetX, insetY, w - insetX * 2.0, h - insetY * 2.0, 8, 8);
                g2.setColor(SELECTED_BG);
                g2.fill(card);
                g2.setColor(SELECTED_BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(card);
            } else if (isHoveredRow) {
                RoundRectangle2D.Double card = new RoundRectangle2D.Double(
                        insetX, insetY, w - insetX * 2.0, h - insetY * 2.0, 8, 8);
                g2.setColor(HOVER_BG);
                g2.fill(card);
            }

            if (showBottomDivider) {
                g2.setColor(SEPARATOR_COLOR);
                g2.drawLine(JBUI.scale(14), h - 1, w - JBUI.scale(14), h - 1);
            }
        } finally {
            g2.dispose();
        }
        super.paintComponent(g);
    }
}
