plugins {
  id("app.deckbox.ktor.server")
}

application {
  mainClass = "app.deckbox.backend.server.MainKt"
}

// The server never depends on :core or anything else of the app.
dependencies {
  implementation(projects.backend.contract)
  implementation(libs.ktor.server.auth)

  // Postgres access and migrations. The SQLDelight plugin and its dialect arrive with the first schema.
  implementation(libs.flyway.core)
  implementation(libs.hikaricp)
  implementation(libs.sqldelight.jdbc)
  runtimeOnly(libs.flyway.postgresql)
  runtimeOnly(libs.postgresql)

  // Tests read what was logged.
  testImplementation(libs.logback.classic)
}
