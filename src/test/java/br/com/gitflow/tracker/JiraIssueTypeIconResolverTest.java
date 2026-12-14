package br.com.gitflow.tracker;

import com.intellij.tasks.Comment;
import com.intellij.tasks.CustomTaskState;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskRepository;
import com.intellij.tasks.TaskType;
import com.intellij.tasks.jira.rest.JiraRestTask;
import com.intellij.tasks.jira.rest.model.JiraComment;
import com.intellij.tasks.jira.rest.model.JiraIssue;
import com.intellij.tasks.jira.rest.model.JiraIssueType;
import com.intellij.tasks.jira.rest.model.JiraStatus;
import com.intellij.tasks.jira.rest.model.JiraUser;
import icons.PluginIcons;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JiraIssueTypeIconResolverTest {

    @Test
    public void classifiesEnglishAndPortugueseJiraIssueTypes() {
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.BUG,
                JiraIssueTypeIconResolver.classify("Bug", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.BUG,
                JiraIssueTypeIconResolver.classify("Erro", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.BUG,
                JiraIssueTypeIconResolver.classify("Incident", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.STORY,
                JiraIssueTypeIconResolver.classify("Story", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.STORY,
                JiraIssueTypeIconResolver.classify("User Story", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.STORY,
                JiraIssueTypeIconResolver.classify("História", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.SUBTASK,
                JiraIssueTypeIconResolver.classify("Sub-task", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.SUBTASK,
                JiraIssueTypeIconResolver.classify("Subtarefa", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.TASK,
                JiraIssueTypeIconResolver.classify("Task", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.TASK,
                JiraIssueTypeIconResolver.classify("Tarefa", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.EPIC,
                JiraIssueTypeIconResolver.classify("Epic", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.EPIC,
                JiraIssueTypeIconResolver.classify("Épico", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.IMPROVEMENT,
                JiraIssueTypeIconResolver.classify("Improvement", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.IMPROVEMENT,
                JiraIssueTypeIconResolver.classify("New Feature", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.IMPROVEMENT,
                JiraIssueTypeIconResolver.classify("Melhoria", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.SPIKE,
                JiraIssueTypeIconResolver.classify("Spike", TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.SPIKE,
                JiraIssueTypeIconResolver.classify("Investigação", TaskType.OTHER));

        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.DEFAULT,
                JiraIssueTypeIconResolver.classify("Custom Workflow Item", TaskType.OTHER));
    }

    @Test
    public void fallsBackToTaskTypeWhenJiraTypeNameIsMissing() {
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.BUG,
                JiraIssueTypeIconResolver.classify(null, TaskType.BUG));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.BUG,
                JiraIssueTypeIconResolver.classify("", TaskType.EXCEPTION));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.IMPROVEMENT,
                JiraIssueTypeIconResolver.classify("  ", TaskType.FEATURE));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.DEFAULT,
                JiraIssueTypeIconResolver.classify(null, TaskType.OTHER));
        assertEquals(JiraIssueTypeIconResolver.JiraIssueCategory.DEFAULT,
                JiraIssueTypeIconResolver.classify(null, null));
    }

    @Test
    public void resolvesDistinctNonNullIconsPerCategory() {
        assertSame(PluginIcons.JiraBug, JiraIssueTypeIconResolver.resolveIcon("Bug", null));
        assertSame(PluginIcons.JiraStory, JiraIssueTypeIconResolver.resolveIcon("Story", null));
        assertSame(PluginIcons.JiraSubtask, JiraIssueTypeIconResolver.resolveIcon("Sub-task", null));
        assertSame(PluginIcons.JiraTask, JiraIssueTypeIconResolver.resolveIcon("Task", null));
        assertSame(PluginIcons.JiraEpic, JiraIssueTypeIconResolver.resolveIcon("Epic", null));
        assertSame(PluginIcons.JiraImprovement, JiraIssueTypeIconResolver.resolveIcon("Improvement", null));
        assertSame(PluginIcons.JiraSpike, JiraIssueTypeIconResolver.resolveIcon("Spike", null));
        assertSame(PluginIcons.JiraDefault, JiraIssueTypeIconResolver.resolveIcon("Unknown", null));

        for (JiraIssueTypeIconResolver.JiraIssueCategory category : JiraIssueTypeIconResolver.JiraIssueCategory.values()) {
            assertNotNull(JiraIssueTypeIconResolver.iconForCategory(category));
        }
    }

    @Test
    public void gfTaskResolvesJiraIssueTypeIconAndExactTypeName() {
        TaskRepository stubRepo = new TaskRepository() {
            @Override public void setPreferredOpenTaskState(@Nullable CustomTaskState state) {}
            @Override public @Nullable CustomTaskState getPreferredOpenTaskState() { return null; }
            @Override public void setPreferredCloseTaskState(@Nullable CustomTaskState state) {}
            @Override public @Nullable CustomTaskState getPreferredCloseTaskState() { return null; }
            @Override public @Nullable Task findTask(@NotNull String id) { return null; }
            @Override public @NotNull TaskRepository clone() { return this; }
            @Override public @Nullable String extractId(@NotNull String taskName) { return null; }
        };
        stubRepo.setUrl("https://acme.atlassian.net");

        JiraIssue storyIssue = stubJiraIssue("PROJ-42", "Add dark mode", "Story");
        JiraRestTask jiraRestTask = new JiraRestTask(storyIssue, stubRepo);
        GFTask gfTask = new GFTask(jiraRestTask);

        assertTrue(gfTask.isJira());
        assertEquals("Story", gfTask.getJiraIssueTypeName());
        assertEquals("Story", gfTask.getTaskTypeName());
        assertSame(PluginIcons.JiraStory, gfTask.getIcon());

        JiraIssue bugIssue = stubJiraIssue("PROJ-99", "Fix crash", "Bug");
        GFTask bugTask = new GFTask(new JiraRestTask(bugIssue, stubRepo));
        assertSame(PluginIcons.JiraBug, bugTask.getIcon());
        assertEquals("Bug", bugTask.getTaskTypeName());
    }

    @Test
    public void nonJiraTaskPreservesItsOriginalIcon() {
        Icon customIcon = new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
            }

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        };

        Task nonJiraTask = new Task() {
            @Override public @NotNull String getId() { return "GH-1"; }
            @Override public @NotNull String getSummary() { return "GitHub issue"; }
            @Override public @Nullable String getDescription() { return null; }
            @Override public Comment @NotNull [] getComments() { return Comment.EMPTY_ARRAY; }
            @Override public @NotNull Icon getIcon() { return customIcon; }
            @Override public @NotNull TaskType getType() { return TaskType.BUG; }
            @Override public @Nullable Date getUpdated() { return null; }
            @Override public @Nullable Date getCreated() { return null; }
            @Override public boolean isClosed() { return false; }
            @Override public boolean isIssue() { return true; }
            @Override public @Nullable String getIssueUrl() { return "https://github.com/org/repo/issues/1"; }
            @Override public @Nullable TaskRepository getRepository() { return null; }
        };

        GFTask gfTask = new GFTask(nonJiraTask);
        assertFalse(gfTask.isJira());
        assertSame(customIcon, gfTask.getIcon());
    }

    private static JiraIssue stubJiraIssue(String key, String summary, String issueTypeName) {
        JiraIssueType issueType = new JiraIssueType() {
            @Override
            public String getName() {
                return issueTypeName;
            }
        };
        return new JiraIssue() {
            @Override public String getKey() { return key; }
            @Override public String getIssueUrl() { return "https://acme.atlassian.net/browse/" + key; }
            @Override public String getSummary() { return summary; }
            @Override public String getDescription() { return ""; }
            @Override public Date getCreated() { return new Date(); }
            @Override public Date getUpdated() { return new Date(); }
            @Override public Date getResolutionDate() { return null; }
            @Override public Date getDueDate() { return null; }
            @Override public JiraIssueType getIssueType() { return issueType; }
            @Override public JiraUser getAssignee() { return null; }
            @Override public JiraUser getReporter() { return null; }
            @Override public List<JiraComment> getComments() { return Collections.emptyList(); }
            @Override public JiraStatus getStatus() { return null; }
        };
    }
}
