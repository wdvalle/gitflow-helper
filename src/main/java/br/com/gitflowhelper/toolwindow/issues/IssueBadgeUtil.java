package br.com.gitflowhelper.toolwindow.issues;

import com.intellij.ui.JBColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Styling utilities and reusable pill badge component for the modern Issues tab.
 */
public final class IssueBadgeUtil {

    public enum StatusTone {
        IN_PROGRESS,
        DONE,
        BLOCKED,
        OPEN,
        NEUTRAL
    }

    public record BadgeColors(@NotNull Color background, @NotNull Color foreground, @NotNull Color border) {
    }

    private IssueBadgeUtil() {
    }

    /**
     * Classifies an arbitrary issue state string (across Jira, GitHub, GitLab, Redmine, YouTrack)
     * into a semantic tone for consistent color coding.
     */
    public static @NotNull StatusTone classifyState(@Nullable String state) {
        if (state == null || state.isBlank()) {
            return StatusTone.NEUTRAL;
        }
        String normalized = state.trim().toLowerCase(Locale.ROOT);

        if (normalized.contains("block") || normalized.contains("reject") || normalized.contains("cancel")
                || normalized.contains("fail") || normalized.contains("urgent") || normalized.contains("bug")) {
            return StatusTone.BLOCKED;
        }
        if (normalized.contains("done") || normalized.contains("closed") || normalized.contains("close")
                || normalized.contains("resolv") || normalized.contains("fixed") || normalized.contains("complet")
                || normalized.contains("merged") || normalized.contains("conclu") || normalized.contains("finaliz")
                || normalized.contains("fechad")) {
            return StatusTone.DONE;
        }
        if (normalized.contains("progress") || normalized.contains("doing") || normalized.contains("review")
                || normalized.contains("dev") || normalized.contains("andamento") || normalized.contains("active")
                || normalized.contains("start") || normalized.contains("testing") || normalized.contains("qa")) {
            return StatusTone.IN_PROGRESS;
        }
        if (normalized.contains("open") || normalized.contains("new") || normalized.contains("to do")
                || normalized.contains("todo") || normalized.contains("backlog") || normalized.contains("abert")
                || normalized.contains("reopen") || normalized.contains("submit")) {
            return StatusTone.OPEN;
        }
        return StatusTone.NEUTRAL;
    }

    /**
     * Returns theme-aware (Light + Darcula/Dark) colors for a semantic status tone.
     */
    public static @NotNull BadgeColors colorsForTone(@NotNull StatusTone tone) {
        return switch (tone) {
            case IN_PROGRESS -> new BadgeColors(
                    new JBColor(new Color(224, 240, 255), new Color(30, 56, 86)),
                    new JBColor(new Color(14, 102, 194), new Color(110, 185, 255)),
                    new JBColor(new Color(175, 212, 248), new Color(46, 86, 130))
            );
            case DONE -> new BadgeColors(
                    new JBColor(new Color(225, 246, 231), new Color(28, 60, 38)),
                    new JBColor(new Color(28, 122, 52), new Color(110, 212, 134)),
                    new JBColor(new Color(174, 224, 188), new Color(46, 94, 60))
            );
            case BLOCKED -> new BadgeColors(
                    new JBColor(new Color(253, 232, 232), new Color(72, 30, 32)),
                    new JBColor(new Color(196, 40, 44), new Color(248, 118, 120)),
                    new JBColor(new Color(244, 184, 184), new Color(115, 48, 50))
            );
            case OPEN -> new BadgeColors(
                    new JBColor(new Color(238, 234, 255), new Color(52, 42, 82)),
                    new JBColor(new Color(98, 62, 196), new Color(178, 152, 255)),
                    new JBColor(new Color(206, 194, 246), new Color(80, 66, 124))
            );
            case NEUTRAL -> new BadgeColors(
                    new JBColor(new Color(236, 239, 243), new Color(54, 57, 62)),
                    new JBColor(new Color(88, 96, 108), new Color(178, 184, 194)),
                    new JBColor(new Color(212, 216, 224), new Color(76, 80, 88))
            );
        };
    }

    public static @NotNull BadgeColors colorsForState(@Nullable String state) {
        return colorsForTone(classifyState(state));
    }

    public static @NotNull BadgeColors activeTaskColors() {
        return new BadgeColors(
                new JBColor(new Color(255, 243, 214), new Color(74, 56, 22)),
                new JBColor(new Color(168, 104, 0), new Color(248, 196, 78)),
                new JBColor(new Color(244, 208, 130), new Color(118, 88, 34))
        );
    }

    public static @NotNull BadgeColors keyPillColors() {
        return new BadgeColors(
                new JBColor(new Color(235, 240, 248), new Color(46, 52, 64)),
                new JBColor(new Color(38, 76, 132), new Color(152, 190, 242)),
                new JBColor(new Color(205, 218, 236), new Color(68, 78, 96))
        );
    }

    /**
     * Formats a date relative to {@code nowMillis} (e.g., "just now", "15m ago", "3d ago", "Mar 15").
     */
    public static @NotNull String formatRelativeDate(@Nullable Date date, long nowMillis) {
        if (date == null) {
            return "";
        }
        long diffMillis = nowMillis - date.getTime();
        if (diffMillis < 0) {
            return new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(date);
        }
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis);
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + "m ago";
        }
        long hours = TimeUnit.MILLISECONDS.toHours(diffMillis);
        if (hours < 24) {
            return hours + "h ago";
        }
        long days = TimeUnit.MILLISECONDS.toDays(diffMillis);
        if (days < 7) {
            return days + "d ago";
        }
        if (days < 30) {
            return (days / 7) + "w ago";
        }
        if (days < 365) {
            return new SimpleDateFormat("MMM d", Locale.ENGLISH).format(date);
        }
        return new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(date);
    }

    public static @NotNull String formatRelativeDate(@Nullable Date date) {
        return formatRelativeDate(date, System.currentTimeMillis());
    }

    /**
     * Reusable rounded pill badge component with crisp antialiased rendering.
     */
    public static class PillBadge extends JComponent {
        private String text = "";
        private BadgeColors colors = colorsForTone(StatusTone.NEUTRAL);
        private float fontSize = 11f;
        private int horizontalPadding = 8;
        private int badgeHeight = 20;

        public PillBadge() {
            setOpaque(false);
        }

        public PillBadge(@NotNull String text, @NotNull BadgeColors colors) {
            this();
            setBadge(text, colors);
        }

        public void setBadge(@Nullable String text, @NotNull BadgeColors colors) {
            this.text = text != null ? text.trim() : "";
            this.colors = colors;
            setVisible(!this.text.isEmpty());
            revalidate();
            repaint();
        }

        public void setCompact(boolean compact) {
            this.fontSize = compact ? 10.5f : 11f;
            this.horizontalPadding = compact ? 6 : 8;
            this.badgeHeight = compact ? 18 : 20;
            revalidate();
            repaint();
        }

        public @NotNull String getText() {
            return text;
        }

        @Override
        public Dimension getPreferredSize() {
            if (text.isEmpty()) {
                return new Dimension(0, 0);
            }
            Font font = getFont() != null
                    ? getFont().deriveFont(Font.BOLD, fontSize)
                    : UIManager.getFont("Label.font").deriveFont(Font.BOLD, fontSize);
            FontMetrics fm = getFontMetrics(font);
            int width = fm.stringWidth(text) + (horizontalPadding * 2);
            return new Dimension(Math.max(24, width), badgeHeight);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (text.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                int arc = Math.min(h - 2, 10);

                RoundRectangle2D.Double rect = new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, arc, arc);
                g2.setColor(colors.background());
                g2.fill(rect);

                g2.setColor(colors.border());
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rect);

                Font font = getFont() != null
                        ? getFont().deriveFont(Font.BOLD, fontSize)
                        : UIManager.getFont("Label.font").deriveFont(Font.BOLD, fontSize);
                g2.setFont(font);
                g2.setColor(colors.foreground());

                FontMetrics fm = g2.getFontMetrics();
                int textX = (w - fm.stringWidth(text)) / 2;
                int textY = ((h - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(text, textX, textY);
            } finally {
                g2.dispose();
            }
        }
    }
}
