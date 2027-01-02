import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  id("app.deckbox.di")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.common.screens)
        api(projects.features.settings.api)
        api(projects.games.api)
        implementation(projects.data.network.api)

        api(projects.thirdparty.shimmer)

        api(libs.circuit.foundation)
        api(libs.circuit.overlay)
        api(libs.compose.material3.window.size)
        api(libs.coil.compose)
        api(libs.material.color.utilities)

        api(libs.compose.foundation)
        api(libs.compose.material)
        api(libs.compose.material3)
        api(libs.compose.material.icons.extended)
        api(libs.compose.animation)
        api(libs.compose.components.resources)

        api(libs.androidx.paging.common)
        api(libs.androidx.paging.compose)

        implementation(libs.coil.network.ktor3)
      }
    }

    val jvmCommon = create("jvmCommon") {
      dependsOn(commonMain.get())
    }

    jvmMain {
      dependsOn(jvmCommon)
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.compose.ui.test)
      }
    }

    jvmTest {
      dependencies {
        implementation(projects.common.test)
        implementation(compose.desktop.currentOs)
        implementation(libs.compose.ui.test)
      }
    }

    androidMain {
      dependsOn(jvmCommon)

      dependencies {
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
