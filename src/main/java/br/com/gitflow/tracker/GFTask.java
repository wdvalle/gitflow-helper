package br.com.gitflow.tracker;

import com.intellij.tasks.Comment;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskType;
import com.intellij.tasks.jira.JiraTask;
import com.intellij.tasks.jira.rest.JiraRestTask;
import com.intellij.tasks.jira.rest.model.JiraIssue;
import com.intellij.tasks.jira.rest.model.JiraIssueType;

import javax.swing.*;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class GFTask {

    /**
     * Lightweight, Tasks-API-independent representation of a task comment.
     */
    public record GFComment(String author, Date date, String text) {
    }

    private Task task;
    private String assignees;
    private Icon vendorIcon;

    public GFTask(Task task) {
        this.task = task;
        if (task != null) {
            if (isJira()) {
                this.vendorIcon = JiraIssueTypeIconResolver.resolveIcon(getJiraIssueTypeName(), task.getType());
            } else {
                Icon rawIcon = task.getIcon();
                Icon unwrapped = unwrapDelegateIcon(rawIcon);
                this.vendorIcon = unwrapped != null ? unwrapped : rawIcon;
            }
        }
    }

    public Task getTask() {
        return task;
    }

    public void setTask(Task task) {
        this.task = task;
        if (task != null && this.vendorIcon == null) {
            if (isJira()) {
                this.vendorIcon = JiraIssueTypeIconResolver.resolveIcon(getJiraIssueTypeName(), task.getType());
            } else {
                Icon rawIcon = task.getIcon();
                Icon unwrapped = unwrapDelegateIcon(rawIcon);
                this.vendorIcon = unwrapped != null ? unwrapped : rawIcon;
            }
        }
    }

    public String getState() {
        String state = getValue("state");
        if (state.isEmpty()) {
            state = getValue("status");
        }
        return state;
    }

    public String getDescription() {
        if (task.getDescription() != null) {
            return task.getDescription();
        }
        String description = getValue("description");
        if (description.isEmpty()) {
            description = getValue("body");
        }
        return description;
    }

    public String getPresentableId() {
        if (task == null) return "";
        String id = task.getPresentableId();
        return id != null ? id : "";
    }

    public String getSummary() {
        if (task == null) return "";
        String summary = task.getSummary();
        return summary != null ? summary : "";
    }

    public Date getUpdatedDate() {
        return task != null ? task.getUpdated() : null;
    }

    public Date getCreatedDate() {
        return task != null ? task.getCreated() : null;
    }

    public String getTaskTypeName() {
        if (task == null) return "";
        if (isJira()) {
            String jiraType = getJiraIssueTypeName();
            if (!jiraType.isEmpty()) {
                return jiraType;
            }
        }
        TaskType type = task.getType();
        if (type == null || type == TaskType.OTHER) {
            return "";
        }
        String raw = type.name().toLowerCase();
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    /**
     * Returns the exact Jira issue type name (e.g. "Bug", "Story", "Task", "Sub-task", "Epic")
     * using the public {@link JiraRestTask} API when available.
     */
    public String getJiraIssueTypeName() {
        if (task instanceof JiraRestTask jiraRestTask) {
            try {
                JiraIssue jiraIssue = jiraRestTask.getJiraIssue();
                if (jiraIssue != null) {
                    JiraIssueType issueType = jiraIssue.getIssueType();
                    if (issueType != null && issueType.getName() != null) {
                        return issueType.getName().trim();
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    public String getTrackerName() {
        if (task == null) return "";
        try {
            if (task.getRepository() != null && task.getRepository().getRepositoryType() != null) {
                String name = task.getRepository().getRepositoryType().getName();
                return name != null ? name : "";
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    public List<GFComment> getTaskComments() {
        if (task == null) return Collections.emptyList();
        try {
            Comment[] comments = task.getComments();
            if (comments == null || comments.length == 0) {
                return Collections.emptyList();
            }
            List<GFComment> result = new ArrayList<>(comments.length);
            for (Comment c : comments) {
                if (c != null) {
                    result.add(new GFComment(
                            c.getAuthor() != null ? c.getAuthor() : "",
                            c.getDate(),
                            c.getText() != null ? c.getText() : ""
                    ));
                }
            }
            return result;
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    public Icon getIcon() {
        if (task != null) {
            if (isJira()) {
                Icon jiraIcon = JiraIssueTypeIconResolver.resolveIcon(getJiraIssueTypeName(), task.getType());
                this.vendorIcon = jiraIcon;
                return jiraIcon;
            }
            Icon current = task.getIcon();
            if (current != null) {
                Icon unwrapped = unwrapDelegateIcon(current);
                if (unwrapped != null) {
                    this.vendorIcon = unwrapped;
                    return unwrapped;
                }
                return current;
            }
            if (task.getRepository() != null) {
                Icon repoIcon = task.getRepository().getIcon();
                if (repoIcon != null) {
                    return repoIcon;
                }
            }
        }
        return vendorIcon;
    }

    /**
     * Unwraps an IntelliJ {@code DeferredIcon} (or similar delegate wrapper) by
     * reflectively reading the {@code scaledDelegateIcon} or {@code delegateIcon}
     * fields until a concrete, non-delegate {@link Icon} is reached.
     *
     * @return the innermost delegate icon, or {@code null} if unwrapping is not
     *         possible (e.g. the icon is already a concrete icon).
     */
    private Icon unwrapDelegateIcon(Icon icon) {
        Icon result = null;
        Icon current = icon;
        int maxDepth = 10; // safeguard against infinite loops
        while (current != null && maxDepth-- > 0) {
            Object delegate = getField(current, "scaledDelegateIcon");
            if (delegate == null) {
                delegate = getField(current, "delegateIcon");
            }
            if (delegate instanceof Icon delegateIcon && delegateIcon != current) {
                result = delegateIcon;
                current = delegateIcon;
            } else {
                break;
            }
        }
        return result;
    }

    /**
     * Returns {@code true} when the underlying task originates from a Jira repository.
     */
    public boolean isJira() {
        if (task == null) return false;
        if (task instanceof JiraTask) {
            return true;
        }
        try {
            if (task.getRepository() != null
                    && task.getRepository().getRepositoryType() != null
                    && "Jira".equalsIgnoreCase(task.getRepository().getRepositoryType().getName())) {
                return true;
            }
        } catch (Exception ignored) {
        }
        // Fallback: check for the myJiraIssue field via reflection
        return getField(task, "myJiraIssue") != null;
    }

    public String getIssueUrl() {
        return task.getIssueUrl();
    }

    public String getId() {
        return task.getId();
    }

    public String getLocalId() {
        String localId = getValue("localId");
        if (localId.isEmpty()) {
            localId = getValue("iid");
        }
        if (localId.isEmpty()) {
            localId = getValue("number");
        }
        if (localId.isEmpty()) {
            localId = getValue("id");
        }
        if (localId.isEmpty()) {
            localId = getValue("myId");
        }
        return localId;
    }

    public String getDescriptionAsHtml() {
        return br.com.gitflowhelper.util.SafeHtml.escapeMultiline(getDescription());
    }

    public void setAssignees(String assignees) {
        this.assignees = assignees;
    }

    public String getAssignees() {
        if (this.assignees != null) {
            return this.assignees;
        }
        String value = getValue("assignee");
        if (value.isEmpty()) {
            value = getValue("assignees");
        }
        if (!value.isEmpty()) {
            this.assignees = value;
        }
        return this.assignees != null ? this.assignees : "";
    }

    private String getValue(String fieldName) {
        Object myIssue = getField(task, "myIssue");
        if (myIssue == null) {
            myIssue = getField(task, "val$issue");
        }
        if (myIssue == null) {
            myIssue = getField(task, "myJiraIssue");
        }
        if (myIssue == null) {
            myIssue = task;
        }
        Object value = myIssue != null ? getField(myIssue, fieldName) : null;
        return formatValue(value);
    }

    private Object getField(Object obj, String fieldName) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            //intellij developer is joking me... boolean? serious?!
            if (field != null && !isBoolean(field)) {
                field.setAccessible(true);
                return field.get(obj);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static boolean isBoolean(Field field) {
        Class<?> tipo = field.getType();
        return tipo.equals(boolean.class) || tipo.equals(Boolean.class);
    }

    private Field findField(Class<?> clazz, String fieldName) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private String formatValue(Object value) {
        switch (value) {
            case null -> {
                return "";
            }
            case String s -> {
                return s;
            }
            case Iterable iterable -> {
                List<String> results = new ArrayList<>();
                for (Object item : iterable) {
                    String fmt = formatValue(item);
                    if (fmt != null && !fmt.isEmpty()) results.add(fmt);
                }
                return String.join(", ", results);
            }
            default -> {
            }
        }

        // If it is an object, try to get name or username when toString uses the default format (e.g. com.package.Class@hash)
        String str = value.toString();
        if (str.contains("@") && str.contains(value.getClass().getSimpleName())) {
            Object name = getField(value, "name");
            if (name == null) name = getField(value, "username");
            if (name == null) name = getField(value, "login");
            if (name == null) name = getField(value, "title");
            if (name != null) return name.toString();
        }
        return str;
    }

}
