@file:DependsOn("com.gianluz:danger-kotlin-android-lint-plugin:0.1.0")

import com.gianluz.dangerkotlin.androidlint.AndroidLint
import com.gianluz.dangerkotlin.androidlint.androidLint
import systems.danger.kotlin.*
import systems.danger.kotlin.models.github.GitHubUserType

// The one database whose schema changes need a migration. The others are replaced, not migrated (design 0001).
private val MIGRATED_DATABASE = "data/db/user/src/commonMain/sqldelight/"

// The dump of its first version, which is added once, together with a schema that has nothing to migrate from.
private val FIRST_SCHEMA = "${MIGRATED_DATABASE}databases/1.db"

private val MIGRATION_VERSION_REGEX = "([0-9]+)\\.sqm\$".toRegex()

// CHANGELOG.md platform tags.
private val ANDROID = "Android"
private val DESKTOP = "Desktop"
private val IOS = "iOS"
private val PLATFORMS = listOf(ANDROID, DESKTOP, IOS)
private val PLATFORM_TAG_REGEX = "^- \\[[^\\]]+\\]\\s+.+".toRegex()

// Which platforms ship the code under a path fragment (matched against "/<file path>").
private val PLATFORM_SOURCES = listOf(
  "/src/commonMain/" to PLATFORMS,
  "/src/androidMain/" to listOf(ANDROID),
  "/app/android/src/" to listOf(ANDROID),
  "/src/jvmMain/" to listOf(DESKTOP),
  "/app/desktop/src/" to listOf(DESKTOP),
  "/src/iosMain/" to listOf(IOS),
  "/app/ios/" to listOf(IOS),
)

/** The platforms whose shipped code [files] touch, in [PLATFORMS] order. */
private fun platformsTouchedBy(files: List<String>): List<String> {
  val touched = files.flatMapTo(mutableSetOf()) { file ->
    PLATFORM_SOURCES.filter { (fragment, _) -> "/$file".contains(fragment) }.flatMap { it.second }
  }
  return PLATFORMS.filter { it in touched }
}

/** Entry lines this PR adds to CHANGELOG.md, or null when git can't diff the PR. */
private fun addedChangelogEntries(baseSha: String, headSha: String): List<String>? {
  val process = ProcessBuilder("git", "diff", "--unified=0", "$baseSha...$headSha", "--", "CHANGELOG.md")
    .redirectErrorStream(true)
    .start()
  val output = process.inputStream.bufferedReader().readText()
  if (process.waitFor() != 0) return null
  return output.lines()
    .filter { it.startsWith("+- ") }
    .map { it.removePrefix("+") }
}

Danger register AndroidLint

/**
 * Install the 'Danger Kotlin' IntelliJ Plugin for easy editing of this file!
 * See https://r0adkll.github.io/danger-kotlin/intellij-plugin
 */
danger(args) {

  val allSourceFiles = git.modifiedFiles + git.createdFiles
  val changelogChanged = allSourceFiles.contains("CHANGELOG.md")
  val sourceChanges = allSourceFiles.firstOrNull { it.contains("src") }

  onGitHub {
    if (pullRequest.user.type == GitHubUserType.BOT) {
      message("This PR is part of some automation, skip...")
      return@danger
    }

    val isTrivial = pullRequest.title.contains("#trivial")

    message("This PR has been checked by Danger")

    // Changelog
    if (!isTrivial && !changelogChanged && sourceChanges != null) {
      warn(
        "Any changes to library code should be reflected in the Changelog.\n\n" +
          "Please consider adding a note there and adhere to the " +
          "[Changelog Guidelines](https://github.com/Moya/contributors/blob/master/Changelog%20Guidelines.md).",
      )
    }

    // Changelog platform tags: a PR that only ships code for some platforms shouldn't add
    // untagged entries, which the app and store notes show on every platform.
    val touchedPlatforms = platformsTouchedBy(allSourceFiles + git.deletedFiles)
    if (changelogChanged && touchedPlatforms.isNotEmpty() && touchedPlatforms != PLATFORMS) {
      val entries = addedChangelogEntries(pullRequest.base.sha, pullRequest.head.sha)
      if (entries == null) {
        message("Couldn't diff CHANGELOG.md to check its platform tags")
      } else {
        val untagged = entries.filterNot { PLATFORM_TAG_REGEX.matches(it) }
        if (untagged.isNotEmpty()) {
          val platforms = touchedPlatforms.joinToString(" and ")
          warn(
            "This PR only changes $platforms code, but these CHANGELOG.md entries have no platform tag, " +
              "so they'll be listed on every platform:\n\n" +
              untagged.joinToString("\n") +
              "\n\nIf they only apply to $platforms, tag them: `- [${touchedPlatforms.joinToString()}] …`",
          )
        }
      }
    }

    // Size checks. Both read the counts GitHub already reports rather than git.linesOfCode:
    // that property round-trips the whole diff back through the Danger JS bridge, which deadlocks
    // on a diff large enough to fill the pipe — the job then hangs with no output until it is
    // cancelled.
    val additions = pullRequest.additions ?: 0
    val deletions = pullRequest.deletions ?: 0

    if (additions - deletions > 300) {
      warn("Big PR, try to keep changes smaller if you can")
    }

    // Work in progress check
    if (pullRequest.title.contains("WIP", false)) {
      warn("PR is classed as Work in Progress")
    }

    if (additions + deletions > 500) {
      warn("This PR is original Xbox Huge! Consider breaking into smaller PRs")
    }

    // Database migrations
    val databaseFiles = (allSourceFiles + git.deletedFiles).filter { it.startsWith(MIGRATED_DATABASE) }
    val hasSchemaChanges = databaseFiles.any { it.endsWith(".sq") } && FIRST_SCHEMA !in git.createdFiles
    if (hasSchemaChanges) {
      val migration = git.createdFiles.find { it.startsWith(MIGRATED_DATABASE) && it.endsWith(".sqm") }
      if (issue.labels.any { it.name == "ignore-db-change" }) {
        warn("Ignoring DB schema changes due to `ignore-db-change` label")
      } else if (migration == null) {
        fail(
          "Changes have been made to the user database's `.sq` files, but no migration has been found. " +
            "Please create one using the [SQLDelight Migration Documentation]" +
            "(https://sqldelight.github.io/sqldelight/2.0.2/multiplatform_sqlite/migrations/), " +
            "or add the `ignore-db-change` label if only queries changed.",
        )
      } else {
        val oldVersion = MIGRATION_VERSION_REGEX.find(migration)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (oldVersion != null) {
          message("Migrating Database from `$oldVersion` to `${oldVersion + 1}`")
        }
      }
    }
  }

  androidLint {
    val moduleLintFilesPaths = find(
      projectDir = ".",
      "lint-results-debug.xml",
      "lint-results-androidMain.xml",
    ).toTypedArray()

    reportDistinct(*moduleLintFilesPaths)
  }
}
