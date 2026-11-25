package com.spmisha134.skillops.sessions.ui

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode

object ResumePermissionOptions {
    val codex = arrayOf(
        ResumePermissionOption(
            CodexResumePermissionMode.RESTORE_SESSION,
            "Continue with saved settings",
            "Restore the approval and sandbox settings saved with this Codex session.",
        ),
        ResumePermissionOption(
            CodexResumePermissionMode.ASK_WHEN_NEEDED,
            "Edit project; ask for extra access",
            "Allow edits and commands inside the project. Ask you before accessing anything outside the project or other restricted resources.",
        ),
        ResumePermissionOption(
            CodexResumePermissionMode.AUTO_REVIEW,
            "Edit project; review extra access automatically",
            "Allow work inside the project. A separate reviewer automatically approves or denies requests for broader access instead of asking you.",
        ),
        ResumePermissionOption(
            CodexResumePermissionMode.READ_ONLY,
            "Inspect only; do not edit project",
            "Allow Codex to read and analyze the project, but prevent it from changing project files.",
        ),
        ResumePermissionOption(
            CodexResumePermissionMode.FULL_ACCESS,
            "Unrestricted access; no confirmations (dangerous)",
            "Remove the local sandbox and skip approval prompts. Use only inside an isolated container or virtual machine.",
        ),
    )

    val codexNew = codex.copyOf().apply {
        this[0] = ResumePermissionOption(
            CodexResumePermissionMode.RESTORE_SESSION,
            "Use Codex defaults",
            "Start with the approval and sandbox settings from your Codex configuration.",
        )
    }

    val claude = arrayOf(
        ResumePermissionOption(
            ClaudeResumePermissionMode.RESTORE_SESSION,
            "Continue with saved settings",
            "Restore the permission mode saved with this Claude Code session.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.MANUAL,
            "Ask before edits and commands",
            "Ask you before most file changes, shell commands, and network requests.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.AUTO_REVIEW,
            "Review edits and commands automatically",
            "Use Claude's background safety classifier to approve or deny actions instead of showing routine permission prompts.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.ACCEPT_EDITS,
            "Allow project file edits automatically",
            "Allow file edits and common file operations inside the project without asking. Other commands may still require approval.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.PLAN,
            "Plan and inspect; do not edit project",
            "Let Claude read the project and propose a plan without changing source files.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.DENY_PROMPTS,
            "Block anything requiring approval",
            "Continue unattended, but automatically block every action that would normally ask you for permission.",
        ),
        ResumePermissionOption(
            ClaudeResumePermissionMode.BYPASS_PERMISSIONS,
            "Skip all permission checks (dangerous)",
            "Run without permission checks. Use only inside an isolated container or virtual machine with no sensitive access.",
        ),
    )

    val claudeNew = claude.copyOf().apply {
        this[0] = ResumePermissionOption(
            ClaudeResumePermissionMode.RESTORE_SESSION,
            "Use Claude defaults",
            "Start with the default permission mode from your Claude Code configuration.",
        )
    }
}
