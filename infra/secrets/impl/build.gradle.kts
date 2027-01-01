plugins {
  id("app.deckbox.kotlin.jvm")
  id("app.deckbox.di")
}

dependencies {
  api(projects.infra.secrets.api)
  implementation(projects.core)

  testImplementation(projects.infra.secrets.test)
  testImplementation(libs.bundles.test.common)
  testImplementation(libs.kotlinx.coroutines.test)
}

// A plain JVM module's test task is `test`. The alias makes `./gradlew jvmTest`, which CI runs, include it.
tasks.register("jvmTest") {
  dependsOn(tasks.named("test"))
}
