package br.com.gitflowhelper.actions;

import br.com.gitflowhelper.dialog.HotfixDialog;
import br.com.gitflowhelper.git.GitException;
import br.com.gitflowhelper.git.GitExecutor;
import br.com.gitflowhelper.git.GitResult;
import br.com.gitflowhelper.util.NotificationUtil;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import git4idea.GitLocalBranch;
import git4idea.commands.GitCommand;
import git4idea.repo.GitRepository;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("unused")
public class HotfixFinishAction extends BaseAction {

    public HotfixFinishAction() {
//        super(actionTitle, GitFlowDescriptions.HOTFIX_FINISH.getValue(), AllIcons.Vcs.Patch_applied);
    }

    @Override
    public void actionPerformedImpl(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        HotfixDialog dialog = new HotfixDialog(project);
        if (dialog.showAndGet()) {
            boolean finishTask = dialog.isFinishTask();
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                setLoading(true, true, project);
                try {
                    List<String> tagNames = new ArrayList<>();
                    for (GitRepository repository : getRepositories(project)) {
                        GitLocalBranch currentBranch = repository.getCurrentBranch();
                        if (currentBranch != null) {
                            String tag = getTagName(project, currentBranch.getName());
                            if (!tag.isEmpty() && !tagNames.contains(tag)) {
                                tagNames.add(tag);
                            }
                        }
                    }

                    hotfixFinish(project, true, true, true);
                    doFinishTask(finishTask, project);

                    String tagInfo = !tagNames.isEmpty() ? String.join("', '", tagNames) : "";
                    String message = !tagInfo.isEmpty()
                            ? String.format("Hotfix finished and tag '%s' pushed successfully.", tagInfo)
                            : "Hotfix finished and tag pushed successfully.";
                    NotificationUtil.showGitFlowSuccessNotification(project, "Success", message);
                } catch (GitException ex) {
                    NotificationUtil.showGitFlowErrorNotification(project, "Error", ex.getGitResult().getProcessMessage());
                }
                setLoading(false, project);
            });
        }
    }

    public String getTagName(Project project, String branchName) {
        if (branchName == null) return "";
        String hotfixPrefix = getHotfixPrefix(project);
        if (StringUtil.isEmpty(hotfixPrefix)) {
            hotfixPrefix = "hotfix/";
        }
        String baseName = branchName.startsWith(hotfixPrefix)
                ? branchName.substring(hotfixPrefix.length())
                : (branchName.contains("/") ? branchName.substring(branchName.indexOf("/") + 1) : branchName);

        String prefix = getVersionTagPrefix(project);
        if (prefix != null && !prefix.trim().isEmpty()) {
            return prefix.trim() + baseName;
        }
        return baseName;
    }

    @Override
    public void updateImpl(@NotNull AnActionEvent e) {
        Presentation presentation = e.getPresentation();
        presentation.setEnabled(
                !getRepositories(e.getProject()).isEmpty() &&
                        StringUtil.isNotEmpty(getMainBranch(e.getProject())) &&
                        getBranchName(e.getProject()) != null && getBranchName(e.getProject()).startsWith(getHotfixPrefix(e.getProject()))
        );
    }

    public List<GitResult> hotfixFinish(
            Project project, boolean deleteLocalBranch,
            boolean deleteRemoteBranch,
            boolean tagAndPush
    ) {
        setProgress(1, project);

        List<GitResult> results = new ArrayList<>();
        GitExecutor executor = new GitExecutor(project);

        String mainBranch = getMainBranch(project);
        String developBranch = getDevelopBranch(project);

        for (GitRepository repository : getRepositories(project)) {

            VirtualFile root = repository.getRoot();

            GitLocalBranch hotfixBranch = repository.getCurrentBranch();
            if (hotfixBranch == null) {
                throw new GitException("Current branch not found.");
            }

            setProgress(2, project);

            String hotfixName = hotfixBranch.getName();
            String hotfixPrefix = getHotfixPrefix(project);
            if (StringUtil.isEmpty(hotfixPrefix)) {
                hotfixPrefix = "hotfix/";
            }

            if (!hotfixName.startsWith(hotfixPrefix)) {
                throw new GitException(
                        "Current branch is not a hotfix branch: " + hotfixName
                );
            }

            String tagName = getTagName(project, hotfixName);

            // 1️⃣ checkout main
            results.add(
                    executor.execute(root, GitCommand.CHECKOUT, mainBranch)
            );
            setProgress(3, project);

            // 2️⃣ merge hotfix -> main
            results.add(
                    executor.execute(
                            root,
                            GitCommand.MERGE,
                            "--no-ff",
                            hotfixName
                    )
            );
            setProgress(4, project);

            // 3️⃣ tag
            results.add(
                    executor.execute(
                            root,
                            GitCommand.TAG,
                            tagName
                    )
            );
            setProgress(5, project);

            // 4️⃣ checkout develop
            results.add(
                    executor.execute(root, GitCommand.CHECKOUT, developBranch)
            );

            setProgress(6, project);

            // 5️⃣ merge hotfix -> develop
            results.add(
                    executor.execute(
                            root,
                            GitCommand.MERGE,
                            "--no-ff",
                            hotfixName
                    )
            );
            setProgress(7, project);

            // 6️⃣ delete hotfix local
            if (deleteLocalBranch) {
                results.add(
                        executor.execute(
                                root,
                                GitCommand.BRANCH,
                                "-d",
                                hotfixName
                        )
                );
            }

            setProgress(8, project);

            GitResult checkResult = executor.execute(
                    root,
                    GitCommand.LS_REMOTE,
                    "--heads",
                    REMOTE,
                    hotfixName
            );
            boolean branchExists = checkResult.getExitCode() == 0 &&
                    checkResult.getProcessMessage().contains("refs/heads/" + hotfixName);

            // 7️⃣ delete hotfix remote
            if (branchExists && deleteRemoteBranch) {
                results.add(
                        executor.execute(
                                root,
                                GitCommand.PUSH,
                                REMOTE,
                                "--delete",
                                hotfixName
                        )
                );
            }
            setProgress(9, project);
            // 8️⃣ push final
            if (tagAndPush) {
                results.add(
                        executor.execute(root, GitCommand.PUSH, REMOTE, mainBranch)
                );
                results.add(
                        executor.execute(root, GitCommand.PUSH, REMOTE, developBranch)
                );
                results.add(
                        executor.execute(root, GitCommand.PUSH, REMOTE, tagName)
                );
            }

            repository.update();
            setProgress(10, project);
        }

        return results;
    }
}
