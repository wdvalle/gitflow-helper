package br.com.gitflowhelper.toolwindow.issues;

import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class IssueBadgeUtilTest {

    @Test
    public void classifiesSemanticStatesAcrossTrackers() {
        assertEquals(IssueBadgeUtil.StatusTone.IN_PROGRESS, IssueBadgeUtil.classifyState("In Progress"));
        assertEquals(IssueBadgeUtil.StatusTone.IN_PROGRESS, IssueBadgeUtil.classifyState("Doing"));
        assertEquals(IssueBadgeUtil.StatusTone.IN_PROGRESS, IssueBadgeUtil.classifyState("Em andamento"));
        assertEquals(IssueBadgeUtil.StatusTone.IN_PROGRESS, IssueBadgeUtil.classifyState("In Review"));

        assertEquals(IssueBadgeUtil.StatusTone.DONE, IssueBadgeUtil.classifyState("Closed"));
        assertEquals(IssueBadgeUtil.StatusTone.DONE, IssueBadgeUtil.classifyState("Resolved"));
        assertEquals(IssueBadgeUtil.StatusTone.DONE, IssueBadgeUtil.classifyState("Done"));
        assertEquals(IssueBadgeUtil.StatusTone.DONE, IssueBadgeUtil.classifyState("Concluído"));

        assertEquals(IssueBadgeUtil.StatusTone.BLOCKED, IssueBadgeUtil.classifyState("Blocked"));
        assertEquals(IssueBadgeUtil.StatusTone.BLOCKED, IssueBadgeUtil.classifyState("Rejected"));

        assertEquals(IssueBadgeUtil.StatusTone.OPEN, IssueBadgeUtil.classifyState("Open"));
        assertEquals(IssueBadgeUtil.StatusTone.OPEN, IssueBadgeUtil.classifyState("To Do"));
        assertEquals(IssueBadgeUtil.StatusTone.OPEN, IssueBadgeUtil.classifyState("New"));

        assertEquals(IssueBadgeUtil.StatusTone.NEUTRAL, IssueBadgeUtil.classifyState("Custom Workflow"));
        assertEquals(IssueBadgeUtil.StatusTone.NEUTRAL, IssueBadgeUtil.classifyState(""));
        assertEquals(IssueBadgeUtil.StatusTone.NEUTRAL, IssueBadgeUtil.classifyState(null));
    }

    @Test
    public void formatsRelativeDatesAccurately() {
        long now = 1_760_000_000_000L;

        assertEquals("", IssueBadgeUtil.formatRelativeDate(null, now));
        assertEquals("just now", IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.SECONDS.toMillis(25)), now));
        assertEquals("15m ago", IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.MINUTES.toMillis(15)), now));
        assertEquals("4h ago", IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.HOURS.toMillis(4)), now));
        assertEquals("3d ago", IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.DAYS.toMillis(3)), now));
        assertEquals("2w ago", IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.DAYS.toMillis(14)), now));

        String older = IssueBadgeUtil.formatRelativeDate(new Date(now - TimeUnit.DAYS.toMillis(90)), now);
        assertFalse(older.isEmpty());
        assertFalse(older.endsWith("ago"));
    }

    @Test
    public void colorsForEveryToneAreNonNull() {
        for (IssueBadgeUtil.StatusTone tone : IssueBadgeUtil.StatusTone.values()) {
            IssueBadgeUtil.BadgeColors colors = IssueBadgeUtil.colorsForTone(tone);
            assertNotNull(colors.background());
            assertNotNull(colors.foreground());
            assertNotNull(colors.border());
        }
    }
}
