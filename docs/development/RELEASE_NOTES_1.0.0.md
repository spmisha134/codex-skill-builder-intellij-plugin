# SkillOps 1.0.0

SkillOps 1.0.0 adds session launch controls, a saved memory explorer, and native agent configuration tools to IntelliJ IDEA.

### Added

- Start, resume, and fork Codex and Claude Code sessions from IntelliJ. Choose a model and permission mode, then review the terminal command before launching.
- Browse and search saved Codex and Claude Code memories in the read-only Memory Explorer. Filter by project or scope and open the original file in IntelliJ.
- Inspect native Codex, Claude Code, and Gemini CLI configuration. Review default model changes and routine command approvals before applying them.
- Review and apply provider-specific safety rules from the Codex, Claude, and Gemini submenus.

### Changed

- Choose a model and permission mode when resuming a Codex or Claude Code session from Run Insights.
- Store native configuration backups with private permissions.

### Security

- Validate recorded Claude Code session IDs before launching Resume or Fork, including Resume from Run Insights.

## Compatibility

- Supports IntelliJ IDEA 2024.2 and newer releases.
