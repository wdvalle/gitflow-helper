package icons;

import com.intellij.openapi.util.IconLoader;

import javax.swing.*;

public interface PluginIcons {

    Icon GitFlow = IconLoader.getIcon("/icons/gitflow.svg", PluginIcons.class);
    Icon GitFlowBig = IconLoader.getIcon("/icons/gitflow-big.svg", PluginIcons.class);
    Icon GitFlowGray = IconLoader.getIcon("/icons/gitflow_gray.svg", PluginIcons.class);
    Icon GitFlowGrayDark = IconLoader.getIcon("/icons/gitflow_dark_gray.svg", PluginIcons.class);
    Icon GitFlowGrayLive = IconLoader.getIcon("/icons/gitflow_gray_live.svg", PluginIcons.class);

    // Jira issue type icons (16x16)
    Icon JiraBug = IconLoader.getIcon("/icons/jira/jira_bug.svg", PluginIcons.class);
    Icon JiraStory = IconLoader.getIcon("/icons/jira/jira_story.svg", PluginIcons.class);
    Icon JiraTask = IconLoader.getIcon("/icons/jira/jira_task.svg", PluginIcons.class);
    Icon JiraSubtask = IconLoader.getIcon("/icons/jira/jira_subtask.svg", PluginIcons.class);
    Icon JiraEpic = IconLoader.getIcon("/icons/jira/jira_epic.svg", PluginIcons.class);
    Icon JiraImprovement = IconLoader.getIcon("/icons/jira/jira_improvement.svg", PluginIcons.class);
    Icon JiraSpike = IconLoader.getIcon("/icons/jira/jira_spike.svg", PluginIcons.class);
    Icon JiraDefault = IconLoader.getIcon("/icons/jira/jira_default.svg", PluginIcons.class);
}
