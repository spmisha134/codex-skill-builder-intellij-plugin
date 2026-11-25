# Official References

## Codex skills

Official Codex skills documentation:

```text
https://developers.openai.com/codex/skills
```

Key points used by this project:

- A skill is a directory with required `SKILL.md`.
- Supporting files such as references, scripts, assets, and agent-specific metadata can be used.
- `SKILL.md` should be the entrypoint and can refer to supporting files.
- Skills can be selected implicitly or explicitly in Codex.

## Claude Code skills

Official Claude Code skills documentation:

```text
https://code.claude.com/docs/en/skills
```

Project skills are stored under `.claude/skills/<skill-name>/SKILL.md`.

## Gemini CLI skills

Official Gemini CLI skills documentation:

```text
https://geminicli.com/docs/cli/skills/
```

Project skills are stored under `.gemini/skills/<skill-name>/SKILL.md`.

## Codex memories

Official Codex memories documentation:

```text
https://developers.openai.com/codex/memories
```

Key points used by the Agent Memory Explorer specification:

- Local Codex clients use a local memory store under the effective Codex home.
- Fresh Codex homes use `memories_v2/` by default; existing `memories/` stores
  may remain active, and migration can involve both stores.
- Local memory files are generated state and should not be treated as a
  hand-edited primary control surface.
- Memory use, generation, and reset are provider-controlled operations.

The open-source Codex memory pipeline is the versioned implementation reference:

```text
https://github.com/openai/codex/tree/main/codex-rs/memories
```

## Claude Code memory

Official Claude Code memory documentation:

```text
https://code.claude.com/docs/en/memory
```

Key points used by the Agent Memory Explorer specification:

- Claude auto memory is machine-local and stored per repository by default.
- A memory directory contains a `MEMORY.md` index and Markdown topic files.
- Auto-memory files may be read, edited, or deleted by the user.
- `CLAUDE.md`, `AGENTS.md`, and rules are instruction mechanisms and are not
  classified as auto-memory items by SkillOps.
- `CLAUDE_CODE_PROJECT_DIR_NAME` can replace the default per-repository folder,
  and `autoMemoryDirectory` can point to a custom absolute or home-relative root.

## Agent configuration and policy

Official Codex configuration and security references:

```text
https://learn.chatgpt.com/docs/config-file/config-basic
https://learn.chatgpt.com/docs/config-file/config-reference
https://learn.chatgpt.com/docs/agent-configuration/rules
https://learn.chatgpt.com/docs/permissions
https://learn.chatgpt.com/docs/agent-approvals-security
https://learn.chatgpt.com/docs/hooks
```

Key points used by Spec 012:

- Codex configuration has system, managed, user, profile, trusted-project, and
  session layers with documented precedence.
- Command rules can allow, prompt, or forbid matching command prefixes.
- Permission profiles constrain local sandboxed command filesystem and network
  access but do not cover every Codex execution surface.
- `AGENTS.md` provides instructions and is not an enforcement boundary.

Official Claude Code configuration and policy references:

```text
https://code.claude.com/docs/en/settings
https://code.claude.com/docs/en/permissions
https://code.claude.com/docs/en/hooks
```

Key points used by Spec 012:

- Claude Code has managed, command-line, project-local, shared-project, and user
  settings with key-specific merge and restriction behavior.
- Permission rules support allow, ask, and deny decisions for supported tools,
  commands, and paths.
- PreToolUse hooks can block or approval-gate supported tool calls.
- Permission and path matching has documented wrapper and subprocess limits.

Official Gemini CLI configuration and policy references:

```text
https://geminicli.com/docs/reference/configuration/
https://geminicli.com/docs/reference/policy-engine/
https://geminicli.com/docs/hooks/
https://geminicli.com/docs/tools/shell/
```

Key points used by Spec 012:

- Gemini CLI combines defaults, user, project, system, environment, and command
  line layers with documented precedence.
- Its policy engine supports allow, deny, and ask decisions for matching tool
  calls and shell commands.
- User and administrator policy tiers are supported; workspace policy files are
  currently disabled.
- Hooks can intercept supported tool events but execute with the user's
  privileges and require explicit trust.

## IntelliJ plugin publishing

Official JetBrains plugin publishing documentation:

```text
https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html
```

Key points used by this project:

- The first plugin publication must be uploaded manually.
- Later publishing can be automated after initial marketplace setup.

## IntelliJ plugin signing

Official JetBrains plugin signing documentation:

```text
https://plugins.jetbrains.com/docs/intellij/plugin-signing.html
```

Key points used by this project:

- Signing helps ensure plugins are not modified during publishing and delivery.
- Signing secrets must not be committed.
