plugins {
  id("app.deckbox.kotlin.jvm")
}

dependencies {
  // SecretStorageKind, which the settings UI reads on every platform. This module is for the JVM only.
  api(projects.data.network.api)
}
