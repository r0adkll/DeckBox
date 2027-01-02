import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  id("app.deckbox.kotlin.jvm")
  id("app.deckbox.compose")
  id("app.deckbox.di")
}

dependencies {
  implementation(projects.app.common)
  implementation(projects.data.network.direct)
  implementation(projects.infra.secrets.impl)
  implementation(compose.desktop.currentOs)
  implementation(libs.compose.components.resources)
  // Provides Dispatchers.Main, which Paging needs. Nothing else on desktop does.
  runtimeOnly(libs.kotlinx.coroutines.swing)

  testImplementation(projects.features.cards.test)
  testImplementation(projects.features.settings.test)
  testImplementation(libs.bundles.test.common)
  testImplementation(libs.bundles.test.ui)
}

// This is a plain JVM module, so its test task is `test`. The alias makes `./gradlew jvmTest` run the desktop graph
// tests along with every multiplatform module's JVM tests.
tasks.register("jvmTest") {
  dependsOn(tasks.named("test"))
}

compose.desktop {
  application {
    mainClass = "app.deckbox.MainKt"

    // The operating system's own store for the Scrydex key, by the name of its SecretStorageKind. A store is switched
    // on here only once it has been checked by hand on its system (#498, #499). Only a packaged app reads it.
    val systemSecretStores = emptyList<String>() // Those in SecretStoreComponent.kt. #497 and #499 add theirs
    providers.gradleProperty("deckbox.desktop.secretStore").orNull?.let { store ->
      if (store !in systemSecretStores) {
        val choices = systemSecretStores.joinToString().ifEmpty { "none exists yet" }
        throw GradleException(
          "deckbox.desktop.secretStore is \"$store\", which is not a store this build has ($choices). " +
            "Leave the property out to keep the key only until the app quits.",
        )
      }
      jvmArgs("-Ddeckbox.secretStore=$store")
    }

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "app.deckbox"
      packageVersion = "1.0.0"
      // The packaged app's runtime has only these modules beside the default ones. The database is opened through JDBC,
      // and without the locale data amounts and dates come out in English formats.
      modules("java.sql", "jdk.localedata")

      macOS {
        // Already the default, from the main class. Explicit because the Keychain item depends on it.
        bundleID = "app.deckbox"

        // Signing is opt-in per build, with -Pdeckbox.desktop.sign=true. The other properties are saved in the
        // user-level gradle.properties by scripts/setup-desktop-signing, and do nothing without that flag.
        // See docs/desktop-signing.md.
        val signRequested = when (providers.gradleProperty("deckbox.desktop.sign").orNull) {
          null, "false" -> false
          "true" -> true
          else -> throw GradleException("deckbox.desktop.sign must be true or false.")
        }
        if (signRequested) {
          val signingIdentity = providers.gradleProperty("deckbox.desktop.signing.identity").orNull
          if (signingIdentity.isNullOrBlank()) {
            throw GradleException(
              "deckbox.desktop.sign=true needs deckbox.desktop.signing.identity, which is not set. " +
                "Run scripts/setup-desktop-signing to set it.",
            )
          }
          signing {
            sign.set(true)
            identity.set(signingIdentity)
          }
          // Used only by notarizeDmg. The Apple ID and password come from the environment so that
          // neither is kept in a properties file.
          notarization {
            teamID.set(providers.gradleProperty("deckbox.desktop.notarization.teamId"))
            appleID.set(providers.environmentVariable("DECKBOX_NOTARIZATION_APPLE_ID"))
            password.set(providers.environmentVariable("DECKBOX_NOTARIZATION_PASSWORD"))
          }
        }
      }
    }
  }
}
