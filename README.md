# SkillOps for IntelliJ IDEA

[![Build Status](https://github.com/spmisha134/skillOps-intellij/actions/workflows/build.yml/badge.svg)](https://github.com/spmisha134/skillOps-intellij/actions/workflows/build.yml?query=branch%3Amaster)
[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/32994-skillops.svg?label=JetBrains%20Marketplace)](https://plugins.jetbrains.com/plugin/32994-skillops)

SkillOps brings repository skills, local session history, run metrics, saved memories, and native agent settings into IntelliJ IDEA. It works with Codex, Claude Code, and Gemini CLI.

## Local operation and network access

Skill generation, validation, copying, Run Insights, Memory Explorer, and configuration editing use local files. SkillOps requires no account, API key, or remote service for these features. IntelliJ supplies the Terminal plugin. New, Resume, and Fork launch your installed Codex or Claude CLI, whose sign-in and network requirements depend on its configuration.

IntelliJ can send SkillOps error and freeze diagnostics to JetBrains when you submit a report or enable automatic reporting in the IDE. [JetBrains error reporting](https://plugins.jetbrains.com/docs/marketplace/error-handler.html)

## Install

SkillOps supports IntelliJ IDEA 2024.2 and newer. In **Settings → Plugins → Marketplace**, search for **SkillOps** and install it. [SkillOps on JetBrains Marketplace](https://plugins.jetbrains.com/plugin/32994-skillops)

To try a local build, choose **Settings → Plugins → gear icon → Install Plugin from Disk…** and select the ZIP from `build/distributions/`. Restart IntelliJ if prompted.

## Find a command

Open **Tools → SkillOps** in an IntelliJ project. The provider submenus contain these actions.

| Action | Codex | Claude | Gemini |
| --- | --- | --- | --- |
| **Create Skill** | ✓ | ✓ | ✓ |
| **Sessions → New, Resume, Fork** | ✓ | ✓ | |
| **Show Run Insights** | ✓ | ✓ | ✓ |
| **Show Memory** | ✓ | ✓ | |
| **Safety Rules…** | ✓ | ✓ | ✓ |

**Copy Skills** is directly under **Tools → SkillOps**. Use IntelliJ’s **Find Action** to open **Agent Settings & Safety**, the shared configuration overview.

![The SkillOps provider menu with Codex selected](docs/images/skillops-tools-menu.png)

## Create, validate, and copy skills

1. Open the provider’s **Create Skill** action and enter a skill name and description. For Codex, you can also right-click a folder in the Project view and choose **New → Create Skill**.
2. Review the generated `SKILL.md` and its supporting references. SkillOps creates skills in `.agents/skills/` for Codex, `.claude/skills/` for Claude Code, and `.gemini/skills/` for Gemini CLI. Codex skills also include `agents/openai.yaml`.
3. To recheck an existing Codex skill, right-click its folder in the Project view and choose **Validate SkillOps**.

To reuse a skill with another agent, open **Tools → SkillOps → Copy Skills**. Pick a source and target provider, select the skills, and confirm. SkillOps preserves supporting files, adjusts provider-specific metadata, and validates the converted skills. For a name conflict, choose **Replace**, **Rename**, or **Skip**.

## Start, resume, and fork sessions

Open **Tools → SkillOps → Codex → Sessions** or **Tools → SkillOps → Claude → Sessions**. Each action opens a terminal tab for the selected CLI.

### New starts a fresh conversation

Use **New** when starting a separate task, such as reviewing a module for the first time. The dialog uses the current project root as the working directory.

1. Choose a suggested model or type a model ID. Leave **No model override** selected to let the CLI choose.
2. Use the provider’s defaults or choose the access you want for this session. For an initial review, Codex offers its inspect-only mode and Claude offers plan mode.
3. Confirm the working directory and read the command preview. Choose **Start New Session** to launch it.

### Resume continues an existing conversation

Use **Resume** to pick up a task you already started in the current project. For example, search for `login` to find yesterday’s login investigation and continue with the context already in that conversation.

1. Search by task, skill, session ID, or working directory. Use the task summary and last activity to identify your session.
2. Review the recorded directory and the launch command. The terminal opens in that directory when it is available, with the current project root as a fallback.
3. Choose **Resume Session**, or use **Copy Session ID** if you need the identifier elsewhere.

Claude also offers **Continue Most Recent** for the latest session, **Open Claude Session Picker** to choose from the CLI, and **Resume Named Session** when you know the name. The model and permission selections apply to these actions too.

### Fork starts a separate conversation with existing context

Use **Fork** to try a second approach or bring a previous investigation into another project. For example, open the project where you want to work, then find a related session from another project and continue from its context in a separate conversation. SkillOps searches the local history it scans across projects.

Check the **source working directory** to confirm which session supplies the context and the **target project** to confirm where the terminal will open. Review the command and choose **Fork Session**. The provider creates a separate session. You can resume the source session independently.

### Model and permission choices

Codex suggests models from its local model cache when available. Claude suggests CLI aliases and models seen in local sessions. Changing the model picker sets an override for the launch command. **Change Default Model** in the shared settings overview edits the provider configuration for future launches.

The permission description tells you what the selected mode allows. Depending on the provider, options include inspection or planning, interactive approvals, and automatic review. Resume and Fork offer **Continue with saved settings**. Review the permission description and the command preview before launching.

## Review run insights

Open **Show Run Insights** under Codex, Claude, or Gemini. Select a skill or session group, then choose a recorded run to review its usage, activity, and available prompts and warnings. Codex runs without a detected skill appear under **No skill**.

- **Codex** shows cumulative usage, the latest context, context capacity, and recorded rate-limit windows, reset times, plan, and credits when available.
- **Claude** shows input, output, cache reads, cache creation, and tool and search activity. Usage includes recorded subagent calls.
- **Gemini** shows recorded token categories, tool and search activity, and explicit skill activations when available.

For a resumable Codex or Claude run, select a model and permission mode and choose **Resume Session** directly from the Run Insights dialog. You can also choose **Copy Session ID**. Search IntelliJ Settings for **SkillOps Insights** to change provider home paths or the maximum number of sessions scanned.

![Codex Run Insights showing sample token metrics, prompts, and session controls](docs/images/codex-run-insights.png)

## Browse saved memories

Open **Show Memory** under Codex or Claude to see guidance the agent saved for future sessions. If Claude keeps suggesting an old test command, search for that command here to see whether a saved note mentions it and where the note came from.

1. Search by name, content, project, or source. The explorer starts with the provider you chose. Switch to **All agents** to search both.
2. Use the project and scope filters to narrow the list. Codex memory appears with **Global** scope. Claude’s standard auto-memory appears with **Project** scope. Entries whose scope cannot be determined appear under **Unknown**.
3. Select a row to read the excerpt and check its source. Choose **Open Source** to inspect the full file in IntelliJ. The explorer is read-only. Use **Refresh** to pick up changes made on disk.

![Agent Memory Explorer showing sample Claude Code memories and a saved guidance preview](docs/images/skillops-memory-explorer.png)

## Review agent settings and safety rules

### Safety Rules sets restrictions in the selected agent

Open **Tools → SkillOps**, choose **Codex**, **Claude**, or **Gemini**, then select **Safety Rules…**. Use it to restrict an action you want to handle yourself. For example, choose **No Git Push** if you want the agent to work locally and leave publishing commits to you. In Claude, **Protected Files** can restrict edits to a project file such as `release/checklist.md` through its file tools.

| Rule | What it covers |
| --- | --- |
| **No Git Push** | Matching `git push` commands. |
| **No Destructive Git** | Selected commands, including `git reset --hard`, `git clean`, and `git restore`. The review lists the command prefixes. |
| **Custom Restriction** | A literal command prefix you supply, such as `npm publish`. |
| **Protected Files** and **Protected Directories** | Edit and write operations on selected project paths through Claude’s file tools. |
| **Sensitive Files** | Read, edit, and write operations on selected project files through Claude’s file tools. |

1. Choose a **Rule** and **Scope**. When available, **Current project** writes project configuration and **User settings** writes user-level configuration. Gemini’s rule editor uses user scope. Claude’s path rules use project scope and take project-relative paths.
2. Choose **Review Rule**. **Coverage** explains which actions the rule matches, and **Activation** tells you when it takes effect. **Show Native Details** reveals the destination and exact entries.
3. Choose **Apply Rule** to write the reviewed change. The review indicates **Next session** for Codex and Gemini and **Permission settings reload automatically** for Claude.

Codex command rules cover matching commands that request execution outside its sandbox. Claude command rules cover its Bash tool. Claude path rules cover its file tools, and shell commands and MCP tools can still access those paths. Gemini command rules cover its shell tool in supported policy modes, with administrator rules taking precedence.

![Codex Safety Rules dialog showing No Git Push and Current project scope](docs/images/skillops-safety-rules.png)

### Agent Settings & Safety shows shared configuration

Open **Find Action → Agent Settings & Safety** and select an agent to see its detected CLI and configuration sources. **Reduce Approval Prompts Safely** proposes a narrow approval for a command you routinely approve. Under **More…**, use **Change Default Model** to review a persistent model setting or **Revert Last SkillOps Change** to undo an eligible change. SkillOps asks for confirmation before writing, backs up existing configuration, and checks for changes since review.

## Build and test locally

Use JDK 21 and the included Gradle wrapper. Import the repository as a Gradle project if you’re developing in IntelliJ.

```bash
./gradlew check buildPlugin verifyPlugin
```

The current development version is `1.0.0`. The local package is `build/distributions/skillops-intellij-1.0.0.zip`. For an interactive smoke test, run `./gradlew runIde` on the development target or `./gradlew runIdeOldest` on IntelliJ IDEA 2024.2.5. Verify the provider menu paths in a disposable project, including a session terminal launch, a memory preview, and a safety rule review.

Release and publishing steps are in the [development runbook](docs/development/RUNBOOK.md). For contributions, see the [contribution guide](CONTRIBUTING.md), [agent guide](AGENTS.md), [product requirements](docs/product/PRODUCT_REQUIREMENTS.md), and [architecture](docs/architecture/ARCHITECTURE.md).

## Feedback and license

When reporting a problem, include your IntelliJ and SkillOps versions, operating system, reproduction steps, and expected and actual behavior. [GitHub Issues](https://github.com/spmisha134/skillOps-intellij/issues)

Licensed under the [Apache License, Version 2.0](LICENSE).
