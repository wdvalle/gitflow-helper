package br.com.gitflow.tracker;

import com.intellij.tasks.TaskType;
import icons.PluginIcons;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.util.Locale;

/**
 * Maps Jira issue type names (and {@link TaskType} fallbacks) to local 16x16 SVG icons.
 */
public final class JiraIssueTypeIconResolver {

    public enum JiraIssueCategory {
        BUG,
        STORY,
        SUBTASK,
        TASK,
        EPIC,
        IMPROVEMENT,
        SPIKE,
        DEFAULT
    }

    private JiraIssueTypeIconResolver() {
    }

    /**
     * Classifies a Jira issue type name (EN/PT, case-insensitive) into a {@link JiraIssueCategory},
     * falling back to {@link TaskType} when the type name is unavailable or unrecognized.
     */
    public static @NotNull JiraIssueCategory classify(@Nullable String issueTypeName, @Nullable TaskType fallbackType) {
        if (issueTypeName != null && !issueTypeName.isBlank()) {
            String normalized = issueTypeName.trim().toLowerCase(Locale.ROOT);

            // Sub-task must be checked before Task
            if (normalized.contains("sub-task") || normalized.contains("subtask")
                    || normalized.contains("sub-tarefa") || normalized.contains("subtarefa")) {
                return JiraIssueCategory.SUBTASK;
            }
            if (normalized.contains("bug") || normalized.contains("defect")
                    || normalized.contains("error") || normalized.contains("erro")
                    || normalized.contains("falha") || normalized.contains("incident")
                    || normalized.contains("exception") || normalized.contains("problem")) {
                return JiraIssueCategory.BUG;
            }
            if (normalized.contains("epic") || normalized.contains("épico") || normalized.contains("epico")) {
                return JiraIssueCategory.EPIC;
            }
            if (normalized.contains("story") || normalized.contains("história")
                    || normalized.contains("historia") || normalized.contains("estória")
                    || normalized.contains("estoria")) {
                return JiraIssueCategory.STORY;
            }
            if (normalized.contains("spike") || normalized.contains("research")
                    || normalized.contains("investigation") || normalized.contains("pesquisa")
                    || normalized.contains("investigação") || normalized.contains("investigacao")) {
                return JiraIssueCategory.SPIKE;
            }
            if (normalized.contains("improv") || normalized.contains("enhanc")
                    || normalized.contains("feature") || normalized.contains("melhoria")
                    || normalized.contains("funcionalidade") || normalized.contains("change")
                    || normalized.contains("request")) {
                return JiraIssueCategory.IMPROVEMENT;
            }
            if (normalized.contains("task") || normalized.contains("tarefa") || normalized.contains("chore")) {
                return JiraIssueCategory.TASK;
            }
        }

        if (fallbackType != null) {
            return switch (fallbackType) {
                case BUG, EXCEPTION -> JiraIssueCategory.BUG;
                case FEATURE -> JiraIssueCategory.IMPROVEMENT;
                case OTHER -> JiraIssueCategory.DEFAULT;
            };
        }

        return JiraIssueCategory.DEFAULT;
    }

    /**
     * Returns the crisp 16x16 SVG icon corresponding to the Jira issue type.
     */
    public static @NotNull Icon resolveIcon(@Nullable String issueTypeName, @Nullable TaskType fallbackType) {
        return iconForCategory(classify(issueTypeName, fallbackType));
    }

    public static @NotNull Icon iconForCategory(@NotNull JiraIssueCategory category) {
        return switch (category) {
            case BUG -> PluginIcons.JiraBug;
            case STORY -> PluginIcons.JiraStory;
            case SUBTASK -> PluginIcons.JiraSubtask;
            case TASK -> PluginIcons.JiraTask;
            case EPIC -> PluginIcons.JiraEpic;
            case IMPROVEMENT -> PluginIcons.JiraImprovement;
            case SPIKE -> PluginIcons.JiraSpike;
            case DEFAULT -> PluginIcons.JiraDefault;
        };
    }
}
