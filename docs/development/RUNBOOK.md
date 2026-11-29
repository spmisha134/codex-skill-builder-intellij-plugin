# Development and Publishing Runbook

## Local development

Use JDK 21 and the checked-in Gradle wrapper. Run these commands from the repository root.

| Task | Command |
| --- | --- |
| Compile plugin and test sources | `./gradlew compileKotlin compileTestKotlin` |
| Run tests and plugin checks | `./gradlew check` |
| Launch the development sandbox on IntelliJ IDEA 2025.2.6.2 | `./gradlew runIde` |
| Launch the oldest configured sandbox on IntelliJ IDEA 2024.2.5 | `./gradlew runIdeOldest` |

Sandbox IDE state lives under `build/idea-sandbox/`. Running `./gradlew clean` can remove it.

## Prepare a release

1. Set the release version in [gradle.properties](../../gradle.properties) using semantic versioning.
2. Update [CHANGELOG.md](../../CHANGELOG.md), add `docs/development/RELEASE_NOTES_<version>.md`, and update the Marketplace `changeNotes` in [build.gradle.kts](../../build.gradle.kts). Update the version and ZIP name in the [README](../../README.md). Use the [1.0.0 release notes](RELEASE_NOTES_1.0.0.md) as an example.
3. Build and verify the release candidate.

   ```bash
   ./gradlew check buildPlugin verifyPlugin
   ```

   The ZIP is `build/distributions/skillops-intellij-<version>.zip`. Plugin Verifier checks IntelliJ IDEA Community 2024.2.5, 2024.3.7, 2025.1.7, and 2025.2.6.2 as configured in [build.gradle.kts](../../build.gradle.kts).

The [Build workflow](../../.github/workflows/build.yml) runs on pull requests and pushes to `master`. It uploads the plugin ZIP and verifier reports. Use the locally built and tested ZIP for Marketplace publication.

## Smoke-test the ZIP

In a clean IntelliJ IDEA profile, open **Settings → Plugins → gear icon → Install Plugin from Disk…**, select the release ZIP, and restart if prompted. Open a disposable project and check these workflows with sample data.

- **Create, validate, and copy skills.** Create a skill for each provider and check its `SKILL.md` and references under `.agents/skills/`, `.claude/skills/`, or `.gemini/skills/`. Check that Codex also includes `agents/openai.yaml`. Run **Validate SkillOps** on the Codex skill and use **Copy Skills** to check that conversion preserves supporting files and offers **Replace**, **Rename**, and **Skip** for a name conflict.
- **Launch sessions.** With the Codex and Claude Code CLIs installed, try **New**, **Resume**, and **Fork** under each provider's **Sessions** menu. Check the model and permission choices, command preview, and terminal working directory. Verify that an invalid recorded Claude session ID cannot launch a terminal command.
- **Review Run Insights.** Open recorded runs for Codex, Claude, and Gemini and check that usage and activity appear. Resume a Codex or Claude run from the report and confirm the terminal opens.
- **Review memories and agent settings.** Preview a sample memory and open its source in IntelliJ. Use **Find Action → Agent Settings & Safety** to inspect a provider's configuration. In **Safety Rules…**, preview a rule and check its scope and destination.
- Check the IDE log for SkillOps load errors. Use sample projects and session details for any Marketplace screenshots.

## Tag the release

Create an annotated tag from the commit used to build and verify the ZIP. Use the version from `gradle.properties` without a `v` prefix, following the existing tags. Run the commands below from that release commit.

```bash
release_version=$(sed -n 's/^version = //p' gradle.properties)
git tag -a "$release_version" -m "Release $release_version"
git push origin "refs/tags/$release_version"
```

## Publish to JetBrains Marketplace

1. Sign in with access to the [existing SkillOps listing](https://plugins.jetbrains.com/plugin/32994-skillops).
2. Choose **Upload Update**, select the verified ZIP, and confirm the release channel. Use **Stable** for a public stable release. [JetBrains Marketplace update guide](https://plugins.jetbrains.com/docs/marketplace/plugin-updates.html)
3. After approval, confirm that the intended version is visible in the listing and available through IntelliJ's Marketplace panel on a compatible IDE.

The [Marketplace publishing job](../../.github/workflows/release.yml) is disabled. Uploads use the Marketplace web interface and require no GitHub deployment token.
