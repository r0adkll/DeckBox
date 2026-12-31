plugins {
  id("app.deckbox.ktor.server")
  alias(libs.plugins.sqldelight)
}

application {
  mainClass = "app.deckbox.backend.server.MainKt"
}

sqldelight {
  databases {
    create("ServerDatabase") {
      packageName.set("app.deckbox.backend.server.db")
      dialect(libs.sqldelight.postgresql.dialect)
      // The migrations are the schema: there is no second copy of it in the `.sq` files.
      deriveSchemaFromMigrations.set(true)
    }
  }
}

// Flyway runs the same files. They are packaged as they are, not generated, so that a SQLDelight update cannot change
// the checksum of a migration that has been applied.
tasks.processResources {
  from("src/main/sqldelight/app/deckbox/backend/server/db/migrations") {
    include("*.sqm")
    into("db/migration")
  }
}

// The server never depends on :core or anything else of the app.
dependencies {
  implementation(projects.backend.contract)
  implementation(libs.ktor.server.auth)

  // Postgres access and migrations.
  implementation(libs.flyway.core)
  implementation(libs.hikaricp)
  implementation(libs.sqldelight.jdbc)
  runtimeOnly(libs.flyway.postgresql)
  runtimeOnly(libs.postgresql)

  // Tests read what was logged.
  testImplementation(libs.logback.classic)

  // Tests start a real Postgres from these binaries, so they need no container runtime.
  testImplementation(libs.embedded.postgres)
  testImplementation(platform(libs.embedded.postgres.binaries.bom))
  testRuntimeOnly(libs.embedded.postgres.binaries.darwin.arm64)
  testRuntimeOnly(libs.embedded.postgres.binaries.linux.arm64)
}
