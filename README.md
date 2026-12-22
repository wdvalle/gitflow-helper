# GitFlow Helper

<p align="center">
  <a href="https://plugins.jetbrains.com/plugin/30207-git-flow-helper">
    <img src="https://img.shields.io/badge/JetBrains%20Marketplace-v2.14.0-blue?logo=intellij-idea&style=flat-square" alt="JetBrains Marketplace">
  </a>
  <a href="https://github.com/wdvalle/gitflow-helper">
    <img src="https://img.shields.io/badge/GitHub-wdvalle%2Fgitflow--helper-181717?logo=github&style=flat-square" alt="GitHub">
  </a>
  <a href="https://ko-fi.com/waltervalle">
    <img src="https://img.shields.io/badge/Ko--fi-Buy%20Me%20a%20Coffee-FF5E5B?logo=kofi&logoColor=white&style=flat-square" alt="Buy Me a Coffee">
  </a>
</p>

<a href="https://ko-fi.com/waltervalle">
  <img src="https://storage.ko-fi.com/cdn/kofi5.png?v=3" 
       alt="Buy Me a Coffee" 
       height="48">
</a>

---

## 📖 Overview

**GitFlow Helper** brings the complete [Vincent Driessen Git Flow branching strategy](https://nvie.com/posts/a-successful-git-branching-model/) natively into JetBrains IDEs.

It executes all Git operations programmatically via asynchronous IntelliJ Platform APIs without requiring external Git Flow CLI tools. In addition to branch automation, it deeply integrates with your **Issue Trackers** (Jira, GitHub, GitLab, Redmine), **CI/CD pipelines** (Jenkins), and provides interactive visual flow diagrams right inside your IDE.

---

## ✨ Key Features

### 🌱 Git Flow Initialization & Configuration
- Initialize Git Flow directly from your IDE with a single click.
- Fully customizable parameters:
  - `main` production branch name
  - `develop` integration branch name
  - Branch prefixes for `feature/`, `release/`, and `hotfix/`
  - Version tag prefix (e.g. `v`)
- Multi-repository workspace support: easily enable, disable, and configure Git Flow per repository.
- Safe configuration reset action to reconfigure branch conventions whenever needed.
- Built-in interactive **About / Usage Guide** (`UsageDialog`) for quick in-IDE documentation.

<p align="center">
  <img src="docs/assets/images/screens/01-start.png" alt="Start Menu" width="48%">
  <img src="docs/assets/images/screens/02-init.png" alt="Initialization Dialog" width="48%">
</p>

---

### 🌿 Git Flow Branching Model
The plugin follows the standard Git Flow strategy with zero CLI overhead:

- **Main Branch (`main` / `master`)**: Represents production-ready, release-tested code.
- **Develop Branch (`develop`)**: Central integration branch for ongoing development.
- **Feature Branches (`feature/*`)**: Created from `develop`. Finished features merge back into `develop`.
- **Release Branches (`release/*`)**: Forked from `develop` for stabilization, version bumping, and release preparation. Merged back into both `main` and `develop` with automated version tags.
- **Hotfix Branches (`hotfix/*`)**: Created directly from `main` for critical production fixes. Merged back into both `main` and `develop` with patch tags.

<p align="center">
  <img src="docs/assets/images/screens/gitflow.png" alt="Git Flow Model" width="80%">
</p>

---

### ⚡ Proactive Divergence Indicator & 1-Click Sync
Never let your working branch become stale or drift far behind development:
- **Real-Time Status Bar Badge (`⬇ N`)**: Displays an interactive divergence badge whenever your active `feature`, `release`, or `hotfix` branch falls behind its base branch (`develop` or `main`).
- **1-Click Synchronization**: Click the status bar badge or select **Feature Sync**, **Release Sync**, or **Hotfix Sync** to automatically fetch remote changes and cleanly rebase/merge the base branch into your working branch.
- **Continuous Background Awareness**: Triggers automatically on repository updates, IDE focus activation, and background scheduled checks.

---

### 🛡️ Safety Guardrails & Pre-Finish Checks
GitFlow Helper prevents broken states, untracked work loss, and accidental direct commits:

1. **Protected Branch Commit Guard (`CheckinHandler`)**:
   - Intercepts commit attempts made directly to protected branches (`main` or `develop`).
   - Displays a warning dialog urging developers to work within dedicated feature or hotfix branches.
2. **Uncommitted Changes Verification**:
   - Scans for dirty working tree files before finishing a branch. Prompts to commit changes or abort.
3. **Unpushed Commits Check**:
   - Verifies whether local commits have been pushed upstream before finishing to avoid history divergence.
4. **Divergence Blocker (`isBehind`)**:
   - Blocks branch finishing if the branch is behind `develop`. Developers are instructed to synchronize first to resolve any potential merge conflicts in their own branch.
5. **Safe Background Execution**:
   - Automatically disables the GitFlow menu while background Git operations are running to prevent concurrent branch conflicts.

---

### 🔀 Flexible Finish & Approval Workflows
When finishing a feature, choose the workflow that best matches your team's code review process:

- **Integrate Immediately**: Checks out `develop`, pulls latest changes, performs a merge (standard `--no-ff` or squashed into a single clean commit), pushes to remote, and optionally deletes local and remote branches.
- **Create Merge Request (GitLab)**: Uses native Git push options (`-o merge_request.create`, `-o merge_request.target`, etc.) to create an open MR automatically.
- **Self-Create (GitHub / Bitbucket / Azure DevOps)**: Pushes your feature branch to remote origin and keeps it alive for manual pull request opening and code review.
- **Automatic Task Closing**: Automatically transitions and closes the linked issue tracker task upon successful completion.

<p align="center">
  <img src="docs/assets/images/screens/07-feature-finish.png" alt="Finish Feature Dialog" width="60%">
</p>

---

### 🪟 Dedicated 4-Tab Tool Window
Monitor every aspect of your Git workflow in a dedicated bottom Tool Window:

1. **Logs Tab**:
   - Real-time display of all Git commands executed by the plugin (stdout, stderr, exit codes).
   - Live activity indicator on the tool window icon when commands are running.
   - Customizable log font family and font size.
   - Multi-repository tagging: clear repository prefixes in logs when working with multi-root projects.
   - One-click log clearing.
2. **Issues Tab**:
   - Side-by-side list and detail inspector for tasks assigned to you.
   - Rich task summary, description, and comments.
   - Direct buttons to start **Feature** or **Hotfix** branches directly from any task.
3. **Flow Tab**:
   - Interactive visual graph of your local Git branches.
   - Color-coded branches: Main (Blue), Develop (Green), Features (Orange), Releases (Cyan), Hotfixes (Red).
   - Shows origin connection lines, active checkout markers, and per-repository selector.
4. **CI/CD Tab**:
   - Dedicated Continuous Integration monitoring with graphical visualization of Jenkins pipeline execution (additional providers coming soon).
   - Live streaming of build console logs with color highlights.
   - Build status tracking and stop/clear controls.

<p align="center">
  <img src="docs/assets/images/screens/03-toolwindow.png" alt="Tool Window Logs" width="48%">
  <img src="docs/assets/images/screens/13-branches-derivation.png" alt="Flow Visual Graph" width="48%">
</p>

---

### 🔗 Issue Trackers & Task Management
Seamlessly connects to IntelliJ IDEA's **Task Management** subsystem (`com.intellij.tasks`):

- **Supported Platforms**:
  - **GitHub Issues**
  - **GitLab Issues & Merge Requests**
  - **Jira Software**
  - **Redmine**
- **Automated Workflow**:
  - Optional task selection on **Feature Start**: create feature branches with or without binding to an issue tracker task.
  - Automatically sanitizes issue keys and titles into clean branch names (e.g. `feature/PROJ-1234-add-oauth-login`).
  - Automatically assigns the issue to you and sets status to **In Progress** when starting work.
  - Quick action to open the active task directly in your default browser.
  - Automatically closes the task on the server when finishing the branch.

<p align="center">
  <img src="docs/assets/images/screens/11-task-server-config.png" alt="Task Server Configuration" width="48%">
  <img src="docs/assets/images/screens/12-tasks-view.png" alt="Tasks View" width="48%">
</p>

<p align="center">
  <img src="docs/assets/images/screens/05-new-feature.png" alt="Feature Start with Task" width="48%">
  <img src="docs/assets/images/screens/06-new-feature-2.png" alt="Feature Start Confirmation" width="48%">
</p>

---

### 🚀 CI/CD Pipeline Monitoring (Jenkins)
Stay in your flow without switching back and forth to your browser:
- Per-repository CI/CD server configuration.
- Connects directly to **Jenkins** pipelines with graphical visualization of pipeline execution (other CI providers coming soon).
- Trigger Jenkins builds directly from the plugin and automatically initiate build monitoring when pushing finished code.
- Streams live console chunks progressively with smart ANSI color parsing.
- Secure token storage backed by IntelliJ's `PasswordSafe`.

<p align="center">
  <img src="docs/assets/images/screens/14-config-ci-cd.png" alt="CI/CD Configuration" width="48%">
  <img src="docs/assets/images/screens/15-pipeline.png" alt="CI/CD Pipeline Monitoring" width="48%">
</p>

---

### 🗂️ Branch Navigation & Interactive Tree View
- **Status Bar Integration**: Access all operations, view current branch status, and trigger actions directly from the IDE status bar.
- **Interactive Tree Explorer (`Show as tree...`)**:
  - Hierarchical visualization grouping branches into `feature`, `release`, `hotfix`, and base folders.
  - **Speed Search**: Start typing to immediately filter and highlight branches.
  - One-click checkout and branch deletion (local and remote).
  - Bookmark indicators for current active branch and production branches.

<p align="center">
  <img src="docs/assets/images/screens/04-checkout.png" alt="Checkout Dialog" width="48%">
  <img src="docs/assets/images/screens/10-tree-view.png" alt="Tree View" width="48%">
</p>

---

## ⌨️ Keyboard Shortcuts

All primary Git Flow operations have default keyboard shortcuts configured:

| Action | macOS Shortcut | Windows / Linux Shortcut | Target Base |
|:---|:---:|:---:|:---|
| **Feature Start** | `⌃ ⌥ 1` | `Ctrl + Alt + 1` | `develop` |
| **Feature Publish** | `⌃ ⌥ 2` | `Ctrl + Alt + 2` | remote origin |
| **Feature Finish** | `⌃ ⌥ 3` | `Ctrl + Alt + 3` | `develop` |
| **Release Start** | `⌃ ⌥ 4` | `Ctrl + Alt + 4` | `develop` |
| **Release Publish** | `⌃ ⌥ 5` | `Ctrl + Alt + 5` | remote origin |
| **Release Finish** | `⌃ ⌥ 6` | `Ctrl + Alt + 6` | `main` + `develop` |
| **Hotfix Start** | `⌃ ⌥ 7` | `Ctrl + Alt + 7` | `main` |
| **Hotfix Publish** | `⌃ ⌥ 8` | `Ctrl + Alt + 8` | remote origin |
| **Hotfix Finish** | `⌃ ⌥ 9` | `Ctrl + Alt + 9` | `main` + `develop` |

> [!TIP]
> You can customize any keybinding anytime under:  
> **Settings (Preferences) → Keymap → Plugins → GitFlow Helper**

---

## 📋 Requirements & Compatibility

- **IDE Version**: IntelliJ IDEA 2024.2+ (Community or Ultimate), Android Studio, or compatible JetBrains IDEs.
- **Java**: Runtime Java 21+.
- **Git Plugin**: Standard bundled `Git4Idea` plugin enabled.
- **Task Management** *(Optional)*: Bundled `com.intellij.tasks` plugin enabled for issue tracker features.

---

## 🛠️ Installation

* **Currently Supported:**
  * **GitHub**
  * **GitLab**
  * **Redmine**
* **Coming Soon:**
  * **Jira**

Alternatively, download the plugin release directly from the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/30207-git-flow-helper).

---

## 🤝 Contributing & Support

- **Bug Reports & Feature Requests**: [GitHub Issues](https://github.com/wdvalle/gitflow-helper/issues)
- **Source Code**: [wdvalle/gitflow-helper](https://github.com/wdvalle/gitflow-helper)
- **Support the Project**: If GitFlow Helper saves you time and simplifies your daily workflow, consider [buying a coffee on Ko-fi](https://ko-fi.com/waltervalle)!

---

## 📄 License

Distributed under the Apache 2.0 License. See `LICENSE` for more information.
