import org.jetbrains.kotlin.gradle.plugin.mpp.Framework
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  id("app.deckbox.di")
}

kotlin {
  targets.withType<KotlinNativeTarget> {
    binaries.withType<Framework> {
      isStatic = true
      baseName = "app_ios"
    }
  }

  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.app.common)
      }
    }
  }
}
