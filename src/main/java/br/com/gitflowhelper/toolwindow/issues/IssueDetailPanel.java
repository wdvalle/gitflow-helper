package br.com.gitflowhelper.toolwindow.issues;

import br.com.gitflow.tracker.GFTask;
import br.com.gitflowhelper.toolwindow.ci.PipelineHeaderPanel;
import br.com.gitflowhelper.util.SafeHtml;
import com.intellij.icons.AllIcons;
import com.intellij.ide.BrowserUtil;
import com.intellij.ui.ColorUtil;
import com.intellij.ui.IdeBorderFactory;
import com.intellij.ui.JBColor;
import com.intellij.ui.SideBorder;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.geom.RoundRectangle2D;
import java.util.Date;
import java.util.List;

/**
 * Rich, theme-aware detail inspector for a selected {@link GFTask}.
 * Displays a sticky header with quick actions, a metadata chips strip,
 * formatted HTML description, and comments when available.
 */
public class IssueDetailPanel extends JPanel {

    private static final String CARD_EMPTY = "EMPTY";
    private static final String CARD_DETAIL = "DETAIL";

    private static final Color HEADER_BG = new JBColor(new Color(250, 251, 252), new Color(38, 40, 42));
    private static final Color CHIP_BG = new JBColor(new Color(240, 243, 247), new Color(48, 51, 56));
    private static final Color CHIP_BORDER = new JBColor(new Color(218, 224, 232), new Color(66, 70, 78));
    private static final Color MUTED_TEXT = new JBColor(new Color(108, 116, 128), new Color(150, 158, 170));

    private final CardLayout cardLayout = new CardLayout();
    private final JLabel trackerIconLabel = new JLabel();
    private final IssueBadgeUtil.PillBadge keyPill = new IssueBadgeUtil.PillBadge();
    private final IssueBadgeUtil.PillBadge statePill = new IssueBadgeUtil.PillBadge();
    private final IssueBadgeUtil.PillBadge activePill = new IssueBadgeUtil.PillBadge();
    private final JTextArea titleArea = new JTextArea();

    private final ActionPillButton startFeatureBtn = new ActionPillButton(
            "Start Feature", AllIcons.Toolwindows.ToolWindowRun, true);
    private final ActionPillButton startHotfixBtn = new ActionPillButton(
            "Start Hotfix", AllIcons.Actions.Execute, false);
    private final PipelineHeaderPanel.HeaderActionButton copyIdBtn =
            new PipelineHeaderPanel.HeaderActionButton(AllIcons.Actions.Copy, "Copy issue ID");
    private final PipelineHeaderPanel.HeaderActionButton openBrowserBtn =
            new PipelineHeaderPanel.HeaderActionButton(AllIcons.Ide.External_link_arrow, "Open issue in browser");
    private final JLabel copyFeedbackLabel = new JLabel("Copied!");

    private final JPanel metadataStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(6), JBUI.scale(4)));
    private final JEditorPane bodyPane = new JEditorPane("text/html", "");
    private final JBScrollPane bodyScrollPane;

    private GFTask currentTask;
    private Runnable onStartFeature;
    private Runnable onStartHotfix;
    private Timer copyFeedbackTimer;

    public IssueDetailPanel() {
        setLayout(cardLayout);

        add(createEmptyStatePanel(), CARD_EMPTY);
        bodyScrollPane = createBodyScrollPane();
        add(createDetailViewPanel(), CARD_DETAIL);

        cardLayout.show(this, CARD_EMPTY);
    }

    private JPanel createEmptyStatePanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(true);
        panel.setBackground(UIUtil.getListBackground());

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);

        JLabel icon = new JLabel(AllIcons.General.InspectionsEye);
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(icon);
        content.add(Box.createVerticalStrut(JBUI.scale(10)));

        JLabel primary = new JLabel("Select an issue to inspect");
        primary.setFont(primary.getFont().deriveFont(Font.BOLD, 13.5f));
        primary.setForeground(UIUtil.getLabelForeground());
        primary.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(primary);
        content.add(Box.createVerticalStrut(JBUI.scale(4)));

        JLabel secondary = new JLabel("View description, metadata, comments, and start branches directly.");
        secondary.setFont(secondary.getFont().deriveFont(Font.PLAIN, 12f));
        secondary.setForeground(MUTED_TEXT);
        secondary.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(secondary);

        panel.add(content);
        return panel;
    }

    private JPanel createDetailViewPanel() {
        JPanel root = new JPanel(new BorderLayout());

        // Sticky top header
        JPanel headerContainer = new JPanel();
        headerContainer.setLayout(new BoxLayout(headerContainer, BoxLayout.Y_AXIS));
        headerContainer.setBackground(HEADER_BG);
        headerContainer.setBorder(BorderFactory.createCompoundBorder(
                IdeBorderFactory.createBorder(SideBorder.BOTTOM),
                JBUI.Borders.empty(12, 16, 10, 16)
        ));

        // Row 1: Icon + Key Pill + State Pill + Active Pill
        JPanel badgesRow = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(6), 0));
        badgesRow.setOpaque(false);
        badgesRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        badgesRow.add(trackerIconLabel);
        badgesRow.add(keyPill);
        badgesRow.add(statePill);

        activePill.setBadge("Active Task", IssueBadgeUtil.activeTaskColors());
        activePill.setVisible(false);
        badgesRow.add(activePill);

        headerContainer.add(badgesRow);
        headerContainer.add(Box.createVerticalStrut(JBUI.scale(8)));

        // Row 2: Wrapping bold title
        titleArea.setEditable(false);
        titleArea.setOpaque(false);
        titleArea.setLineWrap(true);
        titleArea.setWrapStyleWord(true);
        titleArea.setFocusable(false);
        titleArea.setBorder(JBUI.Borders.empty());
        titleArea.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD, 15f));
        titleArea.setForeground(UIUtil.getLabelForeground());
        titleArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        headerContainer.add(titleArea);
        headerContainer.add(Box.createVerticalStrut(JBUI.scale(10)));

        // Row 3: Quick action bar
        JPanel actionsRow = new JPanel(new BorderLayout());
        actionsRow.setOpaque(false);
        actionsRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel primaryActions = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0));
        primaryActions.setOpaque(false);

        startFeatureBtn.addActionListener(e -> {
            if (onStartFeature != null) onStartFeature.run();
        });
        startHotfixBtn.addActionListener(e -> {
            if (onStartHotfix != null) onStartHotfix.run();
        });
        primaryActions.add(startFeatureBtn);
        primaryActions.add(startHotfixBtn);

        JPanel secondaryActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, JBUI.scale(4), 0));
        secondaryActions.setOpaque(false);

        copyFeedbackLabel.setFont(copyFeedbackLabel.getFont().deriveFont(Font.PLAIN, 11f));
        copyFeedbackLabel.setForeground(IssueBadgeUtil.colorsForTone(IssueBadgeUtil.StatusTone.DONE).foreground());
        copyFeedbackLabel.setVisible(false);
        secondaryActions.add(copyFeedbackLabel);

        copyIdBtn.addActionListener(e -> copyCurrentIssueId());
        secondaryActions.add(copyIdBtn);

        openBrowserBtn.addActionListener(e -> openCurrentIssueInBrowser());
        secondaryActions.add(openBrowserBtn);

        actionsRow.add(primaryActions, BorderLayout.WEST);
        actionsRow.add(secondaryActions, BorderLayout.EAST);
        headerContainer.add(actionsRow);

        // Metadata chips strip
        metadataStrip.setBackground(UIUtil.getListBackground());
        metadataStrip.setBorder(BorderFactory.createCompoundBorder(
                IdeBorderFactory.createBorder(SideBorder.BOTTOM),
                JBUI.Borders.empty(6, 14, 6, 14)
        ));

        JPanel northWrapper = new JPanel(new BorderLayout());
        northWrapper.add(headerContainer, BorderLayout.NORTH);
        northWrapper.add(metadataStrip, BorderLayout.SOUTH);

        root.add(northWrapper, BorderLayout.NORTH);
        root.add(bodyScrollPane, BorderLayout.CENTER);
        return root;
    }

    private JBScrollPane createBodyScrollPane() {
        bodyPane.setEditable(false);
        bodyPane.setBackground(UIUtil.getListBackground());
        bodyPane.setBorder(JBUI.Borders.empty(12, 16, 16, 16));
        bodyPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        bodyPane.addHyperlinkListener(e -> {
            if (HyperlinkEvent.EventType.ACTIVATED.equals(e.getEventType())) {
                SafeHtml.browseIfWebUrl(e.getURL());
            }
        });

        JBScrollPane scroll = new JBScrollPane(bodyPane);
        scroll.setBorder(JBUI.Borders.empty());
        return scroll;
    }

    public void setCallbacks(@Nullable Runnable onStartFeature, @Nullable Runnable onStartHotfix) {
        this.onStartFeature = onStartFeature;
        this.onStartHotfix = onStartHotfix;
    }

    public void updateActionStates(boolean featureEnabled, boolean hotfixEnabled) {
        startFeatureBtn.setEnabled(featureEnabled);
        startFeatureBtn.setToolTipText(featureEnabled
                ? "Start a feature branch from this issue"
                : "Switch to the develop branch to start a feature");

        startHotfixBtn.setEnabled(hotfixEnabled);
        startHotfixBtn.setToolTipText(hotfixEnabled
                ? "Start a hotfix branch from this issue"
                : "Switch to the main branch to start a hotfix");
    }

    public void showEmpty() {
        this.currentTask = null;
        cardLayout.show(this, CARD_EMPTY);
    }

    public void showTask(@NotNull GFTask task, boolean isActive, boolean loadingAssignee) {
        this.currentTask = task;

        trackerIconLabel.setIcon(task.getIcon());
        keyPill.setBadge(task.getPresentableId(), IssueBadgeUtil.keyPillColors());

        String state = task.getState();
        if (state != null && !state.isBlank()) {
            statePill.setBadge(state, IssueBadgeUtil.colorsForState(state));
        } else {
            statePill.setBadge("", IssueBadgeUtil.colorsForTone(IssueBadgeUtil.StatusTone.NEUTRAL));
        }

        activePill.setVisible(isActive);
        titleArea.setText(task.getSummary());

        boolean hasWebUrl = SafeHtml.isWebUrl(task.getIssueUrl());
        openBrowserBtn.setEnabled(hasWebUrl);
        openBrowserBtn.setToolTipText(hasWebUrl ? "Open in browser: " + task.getIssueUrl() : "No issue URL available");
        copyIdBtn.setEnabled(!task.getPresentableId().isEmpty());

        rebuildMetadataStrip(task, loadingAssignee);

        bodyPane.setText(buildDetailHtml(task));
        bodyPane.setCaretPosition(0);

        cardLayout.show(this, CARD_DETAIL);
        revalidate();
        repaint();
    }

    private void rebuildMetadataStrip(@NotNull GFTask task, boolean loadingAssignee) {
        metadataStrip.removeAll();

        String assignees = task.getAssignees();
        if (assignees != null && !assignees.isBlank()) {
            metadataStrip.add(createMetadataChip(AllIcons.General.User, "Assignee", assignees));
        } else if (loadingAssignee) {
            metadataStrip.add(createMetadataChip(AllIcons.General.User, "Assignee", "Loading..."));
        } else {
            metadataStrip.add(createMetadataChip(AllIcons.General.User, "Assignee", "Unassigned"));
        }

        String type = task.getTaskTypeName();
        if (!type.isEmpty()) {
            metadataStrip.add(createMetadataChip(AllIcons.Nodes.Tag, "Type", type));
        }

        String tracker = task.getTrackerName();
        if (!tracker.isEmpty()) {
            metadataStrip.add(createMetadataChip(AllIcons.Webreferences.Server, "Tracker", tracker));
        }

        Date updated = task.getUpdatedDate();
        Date created = task.getCreatedDate();
        if (updated != null) {
            metadataStrip.add(createMetadataChip(AllIcons.Vcs.History, "Updated", IssueBadgeUtil.formatRelativeDate(updated)));
        } else if (created != null) {
            metadataStrip.add(createMetadataChip(AllIcons.Vcs.History, "Created", IssueBadgeUtil.formatRelativeDate(created)));
        }

        metadataStrip.setVisible(metadataStrip.getComponentCount() > 0);
        metadataStrip.revalidate();
        metadataStrip.repaint();
    }

    private JComponent createMetadataChip(@Nullable Icon icon, @NotNull String label, @NotNull String value) {
        JPanel chip = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(4), 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    RoundRectangle2D.Double rect = new RoundRectangle2D.Double(
                            0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, 10, 10);
                    g2.setColor(CHIP_BG);
                    g2.fill(rect);
                    g2.setColor(CHIP_BORDER);
                    g2.draw(rect);
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        chip.setOpaque(false);
        chip.setBorder(JBUI.Borders.empty(3, 8, 3, 8));

        if (icon != null) {
            chip.add(new JLabel(icon));
        }

        JLabel keyLbl = new JLabel(label + ":");
        keyLbl.setFont(keyLbl.getFont().deriveFont(Font.PLAIN, 11f));
        keyLbl.setForeground(MUTED_TEXT);
        chip.add(keyLbl);

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(valLbl.getFont().deriveFont(Font.BOLD, 11f));
        valLbl.setForeground(UIUtil.getLabelForeground());
        valLbl.putClientProperty("html.disable", Boolean.TRUE);
        chip.add(valLbl);

        return chip;
    }

    private @NotNull String buildDetailHtml(@NotNull GFTask task) {
        String fgHex = ColorUtil.toHex(UIUtil.getLabelForeground());
        String mutedHex = ColorUtil.toHex(MUTED_TEXT);
        String borderHex = ColorUtil.toHex(JBColor.border());
        String cardBgHex = ColorUtil.toHex(CHIP_BG);
        String linkHex = ColorUtil.toHex(JBUI.CurrentTheme.Link.Foreground.ENABLED);

        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><style>")
                .append("body { font-family: sans-serif; font-size: 11.5pt; color: #").append(fgHex).append("; margin: 0; line-height: 1.5; }")
                .append("a { color: #").append(linkHex).append("; text-decoration: none; }")
                .append(".section-title { font-size: 9.5pt; font-weight: bold; color: #").append(mutedHex)
                .append("; letter-spacing: 0.6px; margin-bottom: 6px; margin-top: 2px; }")
                .append(".desc-box { margin-bottom: 16px; }")
                .append(".empty-desc { color: #").append(mutedHex).append("; font-style: italic; }")
                .append(".comment-card { background-color: #").append(cardBgHex)
                .append("; border: 1px solid #").append(borderHex)
                .append("; padding: 8px 10px; margin-bottom: 8px; }")
                .append(".comment-meta { font-size: 10pt; color: #").append(mutedHex).append("; margin-bottom: 4px; }")
                .append(".comment-author { font-weight: bold; color: #").append(fgHex).append("; }")
                .append("</style></head><body>");

        // Description section
        sb.append("<div class='section-title'>DESCRIPTION</div>");
        sb.append("<div class='desc-box'>");
        String rawDesc = task.getDescription();
        if (rawDesc != null && !rawDesc.isBlank()) {
            sb.append(SafeHtml.escapeMultiline(rawDesc));
        } else {
            sb.append("<span class='empty-desc'>No description provided.</span>");
        }
        sb.append("</div>");

        // Comments section (if provided by the issue tracker)
        List<GFTask.GFComment> comments = task.getTaskComments();
        if (!comments.isEmpty()) {
            sb.append("<div class='section-title'>COMMENTS (").append(comments.size()).append(")</div>");
            for (GFTask.GFComment comment : comments) {
                String author = comment.author() != null && !comment.author().isBlank()
                        ? SafeHtml.escape(comment.author())
                        : "Unknown";
                String relDate = IssueBadgeUtil.formatRelativeDate(comment.date());
                sb.append("<div class='comment-card'>");
                sb.append("<div class='comment-meta'><span class='comment-author'>").append(author).append("</span>");
                if (!relDate.isEmpty()) {
                    sb.append(" &middot; ").append(SafeHtml.escape(relDate));
                }
                sb.append("</div>");
                sb.append("<div>").append(SafeHtml.escapeMultiline(comment.text())).append("</div>");
                sb.append("</div>");
            }
        }

        // Direct link footer if URL is valid
        String url = task.getIssueUrl();
        if (SafeHtml.isWebUrl(url)) {
            String escapedUrl = SafeHtml.escape(url);
            sb.append("<div style='margin-top: 10px; font-size: 10pt; color: #").append(mutedHex).append(";'>")
                    .append("Link: <a href=\"").append(escapedUrl).append("\">").append(escapedUrl).append("</a></div>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    private void copyCurrentIssueId() {
        if (currentTask == null) return;
        String id = currentTask.getPresentableId();
        if (id == null || id.isEmpty()) return;
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(id), null);
            copyFeedbackLabel.setVisible(true);
            if (copyFeedbackTimer != null) {
                copyFeedbackTimer.stop();
            }
            copyFeedbackTimer = new Timer(1600, e -> copyFeedbackLabel.setVisible(false));
            copyFeedbackTimer.setRepeats(false);
            copyFeedbackTimer.start();
        } catch (Exception ignored) {
        }
    }

    private void openCurrentIssueInBrowser() {
        if (currentTask == null) return;
        String url = currentTask.getIssueUrl();
        if (SafeHtml.isWebUrl(url)) {
            BrowserUtil.browse(url);
        }
    }

    public void dispose() {
        if (copyFeedbackTimer != null) {
            copyFeedbackTimer.stop();
            copyFeedbackTimer = null;
        }
    }

    /**
     * Rounded modern action button for primary/secondary issue actions.
     */
    private static class ActionPillButton extends JButton {
        private final boolean primary;

        ActionPillButton(@NotNull String text, @NotNull Icon icon, boolean primary) {
            super(text, icon);
            this.primary = primary;
            setFocusable(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setFont(getFont().deriveFont(Font.BOLD, 11.5f));
            setIconTextGap(JBUI.scale(5));
            setBorder(JBUI.Borders.empty(4, 10, 4, 10));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color bg;
                Color border;
                if (!isEnabled()) {
                    bg = new JBColor(new Color(238, 240, 244), new Color(46, 48, 52));
                    border = new JBColor(new Color(216, 220, 226), new Color(62, 65, 70));
                    setForeground(MUTED_TEXT);
                } else if (primary) {
                    if (getModel().isPressed()) {
                        bg = new JBColor(new Color(196, 222, 255), new Color(48, 86, 134));
                    } else if (getModel().isRollover()) {
                        bg = new JBColor(new Color(210, 232, 255), new Color(42, 76, 118));
                    } else {
                        bg = new JBColor(new Color(224, 240, 255), new Color(34, 64, 102));
                    }
                    border = new JBColor(new Color(138, 184, 242), new Color(68, 112, 168));
                    setForeground(new JBColor(new Color(14, 92, 184), new Color(136, 198, 255)));
                } else {
                    if (getModel().isPressed()) {
                        bg = new JBColor(new Color(222, 226, 232), new Color(66, 70, 76));
                    } else if (getModel().isRollover()) {
                        bg = new JBColor(new Color(234, 238, 244), new Color(56, 60, 66));
                    } else {
                        bg = new JBColor(new Color(244, 246, 249), new Color(48, 51, 56));
                    }
                    border = new JBColor(new Color(204, 210, 218), new Color(74, 78, 86));
                    setForeground(UIUtil.getLabelForeground());
                }

                RoundRectangle2D.Double rect = new RoundRectangle2D.Double(
                        0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, 8, 8);
                g2.setColor(bg);
                g2.fill(rect);
                g2.setColor(border);
                g2.draw(rect);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
