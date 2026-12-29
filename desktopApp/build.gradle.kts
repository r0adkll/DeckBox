import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  id("app.deckbox.kotlin.jvm")
  id("app.deckbox.compose")
}

dependencies {
  implementation(projects.shared)
  implementation(compose.desktop.currentOs)
}

compose.desktop {
  application {
    mainClass = "app.deckbox.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "app.deckbox"
      packageVersion = "1.0.0"

      macOS {
        // Already the default, from the main class. Explicit because the Keychain item depends on it.
        bundleID = "app.deckbox"

        // Signing and notarisation are inert unless these properties are set. scripts/setup-desktop-signing
        // writes them to the user-level gradle.properties. See docs/desktop-signing.md.
        val signingIdentity = providers.gradleProperty("deckbox.desktop.signing.identity").orNull
        if (!signingIdentity.isNullOrBlank()) {
          signing {
            sign.set(true)
            identity.set(signingIdentity)
          }
        }

        val notarizationTeamId = providers.gradleProperty("deckbox.desktop.notarization.teamId").orNull
        if (!notarizationTeamId.isNullOrBlank()) {
          notarization {
            teamID.set(notarizationTeamId)
            // Read from the environment so that neither is kept in a properties file.
            appleID.set(providers.environmentVariable("DECKBOX_NOTARIZATION_APPLE_ID"))
            password.set(providers.environmentVariable("DECKBOX_NOTARIZATION_PASSWORD"))
          }
        }
      }
    }
  }
}
