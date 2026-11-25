# Architecture: SkillOps for IntelliJ IDEA

## 1. Overview

SkillOps is an IntelliJ IDEA plugin.

The plugin has five responsibilities:

1. expose IntelliJ project-view actions
2. collect skill input from the user
3. generate an official repository-scoped Codex skill structure
4. validate generated or existing skills
5. show actionable success, warning, and error messages

The architecture separates IntelliJ Platform integration from domain logic and follows the sibling reference package structure from `../plugin-reference/sonarlint-intellij` at a smaller scale.

## 2. High-level flow

```text
IntelliJ Project View
  ↓
CreateSkillAction
  ↓
CreateSkillDialog
  ↓
SkillDefinition
  ↓
SkillGenerator
  ↓
.agents/skills/<skill-name>/
  ├── SKILL.md
  ├── references/instructions.md
  ├── references/validation.md
  ├── references/examples.md
  ├── scripts/
  ├── assets/
  └── agents/openai.yaml
  ↓
SkillValidator
  ↓
User feedback
```

Validation flow:

```text
IntelliJ Project View
  ↓
ValidateSkillAction
  ↓
SkillPathDetector
  ↓
SkillValidator
  ↓
ValidationResultPresenter
```

## 3. Repository structure

```text
.
├── src/                 # Single plugin module
├── docs/
└── gradle/
```

This is a single Gradle module. Follow the SonarLint reference in package organization only; do not split this project into feature modules unless a future spec explicitly requires it.

## 4. Package structure

```text
src/main/kotlin/com/spmisha134/skillops/
  actions/
    CreateSkillAction.kt
    ValidateSkillAction.kt

  ui/
    CreateSkillDialog.kt
    CreateSkillForm.kt

  presentation/
    ValidationResultPresenter.kt
    NotificationPresenter.kt

  model/
    SkillDefinition.kt
    SkillGenerationRequest.kt
    SkillGenerationResult.kt
    SkillValidationIssue.kt
    SkillValidationResult.kt
    SkillValidationSeverity.kt

  generator/
    SkillNameNormalizer.kt
    SkillPathResolver.kt
    SkillTemplateRenderer.kt
    ReferenceTemplateRenderer.kt
    SkillGenerator.kt

  copy/
    SkillCopyService.kt       # Copy orchestration
    discovery/                # Repository skill discovery
    conversion/               # Portable-to-target conversion and SKILL.md parsing
    io/                       # Safe source reading and staged target writing
    validation/               # Target-platform validation

  validator/
    SkillValidationContext.kt
    SkillValidator.kt
    SkillRule.kt
    rules/
      SkillLocationRule.kt
      SkillMdExistsRule.kt
      FrontMatterRule.kt
      RequiredFieldsRule.kt
      SmallSkillMdRule.kt
      RequiredReferencesRule.kt
      ProjectInstructionDiscoveryRule.kt
      SafeFolderNameRule.kt
      OpenAiYamlRule.kt

  insights/
    codex/                 # Codex session scanning, matching, usage, and efficiency
    claude/                # Claude session scanning, matching, and usage
    gemini/                # Gemini session scanning, matching, and usage
    parser/                # Provider-neutral JSONL event parsing
    run/                   # Shared report models and skill catalog
    usage/                 # Shared token-usage model
    presentation/          # Shared report formatting
    settings/              # Local insight settings
    ui/                    # Shared insights dialog

  sessions/
    model/                 # Pure resumable-session models
    discovery/             # Codex metadata and user-command extraction
    service/               # Provider-specific project-session discovery orchestration
    terminal/              # IntelliJ terminal launch and provider command construction
    ui/                    # Searchable provider session selection dialogs

  memory/
    model/                 # Read-only durable-memory records and scope metadata
    discovery/              # Recognized-root reader with size and symlink limits
    provider/codex/         # Codex memory artifact discovery
    provider/claude/        # Claude auto-memory discovery
    service/                # Multi-provider discovery orchestration
    presentation/           # Bounded excerpts from saved memory guidance
    ui/                     # Searchable, read-only explorer and source navigation

  agentconfig/
    model/                 # Agent, source, enforcement, and review-plan records
    discovery/              # Local CLI version and native config source inspection
    policy/                 # Narrow command prompt-reduction planner
    io/                     # Local backups and atomic native configuration writes
    service/                # Confirmed prompt-rule application
    ui/                     # Compact overview and change review

src/main/resources/
  META-INF/plugin.xml
  templates/

src/test/kotlin/com/spmisha134/skillops/
  copy/
  generator/
  validator/
```

## 5. Component responsibilities

### 5.1 `actions`

IntelliJ entry points.

Responsibilities:

- register context menu actions
- read current project
- resolve selected directory
- open dialogs
- call generator and validator
- show results through presenter

Actions must stay thin.

Action callbacks must keep filesystem discovery, generation, parsing, and validation
off the Swing event dispatch thread. Run those operations in IntelliJ progress tasks;
only dialogs, notifications, and presentation updates belong on the UI thread.

### 5.2 `ui`

Dialog and form code.

Responsibilities:

- collect user input
- perform simple required-field checks
- create `SkillDefinition`

UI must not write files directly.

### 5.3 `model`

Plain Kotlin data classes.

These classes must not depend on IntelliJ APIs.

### 5.4 `generator`

Deterministic file generation.

Responsibilities:

- normalize skill name
- resolve `.agents/skills/<skill-name>/`
- render `SKILL.md`
- render reference files
- create optional folders/files
- reject duplicates

Generator must not show UI messages.

### 5.5 `validator`

Rule-based validation.

Responsibilities:

- validate folder location
- validate `SKILL.md`
- validate reference files
- validate project instruction discovery
- validate optional YAML
- return errors and warnings

Validator must not mutate files.

### 5.6 `presentation`

Transforms generation and validation results into IDE messages.

### 5.7 `insights`

Reads local agent session files and produces a shared run-insights report without
network calls. Provider-specific behavior belongs in `codex/`, `claude/`, or
`gemini/`. The `parser/`, `run/`, and `usage/` packages contain only neutral
infrastructure and models shared across providers.

### 5.8 `copy`

Deterministic cross-platform skill conversion.

Responsibilities:

- discover repository skills for each supported platform
- read source skills into provider-neutral models
- convert target-specific structure and metadata
- validate staged targets before installation
- write atomically and restore replaced targets on failure

`SkillCopyService` owns orchestration only. Discovery, conversion, filesystem I/O,
and validation belong in their respective subpackages. Copy domain models live in
`model/copy` as one-purpose files and must not depend on IntelliJ APIs.

### 5.9 `sessions`

Provides the shared resume-session workflow for Codex and Claude without coupling
provider file formats to IntelliJ UI code.

- `model/` contains pure resumable-session targets, provider session records, and
  discovery results. Models must not depend on IntelliJ, Swing, or filesystem I/O.
- `discovery/` extracts provider metadata from local session files and reads the
  bounded, non-symbolic Codex `models_cache.json` used for model choices. It does
  not launch provider processes, access the network, launch terminals, or render
  dialogs.
- `service/` resolves the provider's local session root, applies provider-specific
  parsing, and returns warnings with usable results. Resume discovery filters to
  the current project; Codex and Claude fork discovery intentionally includes all
  scanned local projects so a session can be forked into the current project.
  Codex model-catalog orchestration selects locally cached models when available
  and otherwise returns the built-in static fallback list.
- `terminal/` owns provider command construction and IntelliJ terminal launching.
  New sessions use the provider executable with selected model and permission
  flags. Codex resumes with `codex resume <session-id>` and forks with
  `codex fork --cd <target-project> <session-id>`; Claude supports
  `claude --resume`, `claude --continue`, the session picker, named-session
  commands, and `--fork-session`. Command builders translate provider-specific
  permission models into native CLI flags without exposing command syntax to the UI.
- `ui/` provides provider-specific searchable selection dialogs. Dialogs display
  task, working directory, last activity, permission choices, and the exact
  command, then delegate execution to the terminal package. Fork dialogs
  distinguish the source project and working directory from the current-project
  target. Provider menus group New, Resume, and Fork under a Sessions submenu.
  Provider-specific new-session dialogs collect only model and permission overrides
  and launch from the project root. New, Resume, Fork, and Run Insights reuse
  the editable model picker with Codex's local catalog or Claude's aliases,
  supplemented by model IDs available in local session history.

Both providers use the neutral `SessionResumeTarget` concept. Provider-specific
session metadata remains in `CodexSession` or `ClaudeSession`; it must not be
forced into a single provider-shaped model. Run Insights may create or pass a
resume target, but it does not own session discovery or terminal behavior.

### 5.10 `memory`

Reads only provider-recognized persistent memory files for Codex and Claude Code.
The provider adapters own root resolution and classification; the shared reader
limits file size, rejects symbolic links, and confirms real paths stay inside a
recognized memory root. The service combines provider results and non-fatal
warnings. The presentation layer extracts short guidance excerpts from the
stored Markdown. The UI supports search, filtering, refresh, and opening the
complete source in IntelliJ. This feature never writes provider memory.

### 5.11 `agentconfig`

Inspects local Codex, Claude Code, and Gemini CLI availability and native source
locations. `discovery/` is read-only; `policy/` produces reviewed native command
and safety rules; `service/` applies only after explicit confirmation; and `io/`
keeps exact-byte backups outside provider directories and replaces files
atomically where the filesystem supports it. Multi-agent changes use source
fingerprints, rollback, and a guarded revert operation. Provider settings remain
the source of truth. The default-model editor changes only its allowlisted key.

## 6. Domain model

### `SkillDefinition`

```kotlin
data class SkillDefinition(
    val name: String,
    val description: String,
    val createScriptsDirectory: Boolean = true,
    val createAssetsDirectory: Boolean = true
)
```

### `SkillGenerationRequest`

```kotlin
data class SkillGenerationRequest(
    val projectBasePath: String,
    val selectedDirectoryPath: String,
    val skillDefinition: SkillDefinition
)
```

### `SkillGenerationResult`

```kotlin
data class SkillGenerationResult(
    val skillDirectoryPath: String,
    val skillMdPath: String,
    val createdFiles: List<String>,
    val createdDirectories: List<String>
)
```

### `SkillValidationIssue`

```kotlin
data class SkillValidationIssue(
    val severity: SkillValidationSeverity,
    val message: String,
    val filePath: String? = null
)

enum class SkillValidationSeverity {
    ERROR,
    WARNING
}
```

### `SkillValidationResult`

```kotlin
data class SkillValidationResult(
    val issues: List<SkillValidationIssue>
) {
    val hasErrors: Boolean
        get() = issues.any { it.severity == SkillValidationSeverity.ERROR }

    val hasWarnings: Boolean
        get() = issues.any { it.severity == SkillValidationSeverity.WARNING }
}
```

## 7. File generation rules

The plugin must generate repository-scoped skills under:

```text
.agents/skills/<normalized-skill-name>/
```

The selected directory is used only to find the project root. The final skill location is always repository-scoped.

The plugin must create:

```text
SKILL.md
references/instructions.md
references/validation.md
references/examples.md
agents/openai.yaml
```

The plugin may create:

```text
scripts/
assets/
```

## 7. `SKILL.md` design

`SKILL.md` must be short and act as an entrypoint.

It must include:

- front matter
- use trigger
- project instruction discovery
- references to detailed files

It must not include long detailed workflows.

## 8. Reference files design

### `references/instructions.md`

Detailed workflow and behavior rules.

### `references/validation.md`

Checklist and validation expectations.

### `references/examples.md`

Good and bad examples.

## 9. Validation design

Validation is rule-based.

```kotlin
interface SkillRule {
    fun validate(context: SkillValidationContext): List<SkillValidationIssue>
}
```

```kotlin
class SkillValidator(
    private val rules: List<SkillRule>
) {
    fun validate(context: SkillValidationContext): SkillValidationResult {
        return SkillValidationResult(
            issues = rules.flatMap { it.validate(context) }
        )
    }
}
```

Initial rules:

- `SkillLocationRule`
- `SkillMdExistsRule`
- `FrontMatterRule`
- `RequiredFieldsRule`
- `SmallSkillMdRule`
- `RequiredReferencesRule`
- `ProjectInstructionDiscoveryRule`
- `SafeFolderNameRule`
- `OpenAiYamlRule`

## 10. IntelliJ integration

The plugin integrates through:

- `plugin.xml`
- IntelliJ Action System
- Project View context menu
- Virtual File System APIs
- write actions for file creation
- notification/message APIs

Action names:

```text
SkillOps
Validate SkillOps
```

## 11. Error handling

The plugin must handle:

- no open project
- no selected folder
- invalid skill name
- duplicate skill folder
- write failure
- malformed `SKILL.md`
- missing reference files
- missing or invalid `agents/openai.yaml`

The plugin must not crash the IDE.

## 12. Testing strategy

Unit tests:

- `SkillNameNormalizerTest`
- `SkillPathResolverTest`
- `SkillTemplateRendererTest`
- `ReferenceTemplateRendererTest`
- `SkillValidatorTest`
- rule-specific tests

Manual sandbox verification:

- run `./gradlew runIde`
- create a skill
- validate the skill
- validate a broken skill
- try duplicate creation

## 13. Architectural constraints

- Domain logic must not depend on IntelliJ APIs.
- Actions must stay thin.
- UI must not write files directly.
- Generator must not show notifications.
- Validator must not mutate files.
- Reference files must be generated with useful content.
