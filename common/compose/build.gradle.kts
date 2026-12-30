import app.deckbox.convention.addKspDependencyForCommon
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  alias(libs.plugins.ksp)
}

kotlin {
  sourceSets {
    val commonMain by getting {
      dependencies {
        api(projects.core)
        api(projects.common.screens)
        api(projects.common.resources.strings)
        api(projects.common.settings)

        api(projects.thirdparty.shimmer)

        api(libs.circuit.foundation)
        api(libs.circuit.overlay)
        api(libs.compose.material3.windowsizeclass)
        api(libs.coil.compose)
        api(libs.materialcolorsutilities)

        api(compose.foundation)
        api(compose.material)
        api(compose.material3)
        api(compose.materialIconsExtended)
        api(compose.animation)
        api(compose.components.resources)

        api(libs.paging.common)
        api(libs.paging.compose)

        implementation(libs.coil.network.ktor2)
      }
    }

    val jvmCommon by creating {
      dependsOn(commonMain)

      dependencies {
      }
    }

    val jvmMain by getting {
      dependsOn(jvmCommon)
    }

    jvmTest {
      dependencies {
        implementation(libs.bundles.test.common)
      }
    }

    val androidMain by getting {
      dependsOn(jvmCommon)

      dependencies {
        api(libs.androidx.paging.common)
        implementation(libs.androidx.activity.compose)
      }
    }
  }
}

tasks.withType<KotlinCompilationTask<*>>().configureEach {
  compilerOptions {
    // Have to disable this due to 'duplicate library name'
    // https://youtrack.jetbrains.com/issue/KT-51110
    allWarningsAsErrors = false
  }
}

addKspDependencyForCommon(projects.di.kotlinInjectMerge)
