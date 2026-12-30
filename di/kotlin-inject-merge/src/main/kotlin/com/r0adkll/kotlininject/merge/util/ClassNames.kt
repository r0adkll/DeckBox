package com.r0adkll.kotlininject.merge.util

import com.r0adkll.kotlininject.merge.annotations.ContributesBinding as ContributesBindingAnnotation
import com.r0adkll.kotlininject.merge.annotations.ContributesTo as ContributesToAnnotation
import com.r0adkll.kotlininject.merge.annotations.MergeComponent as MergeComponentAnnotation
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.asClassName

object ClassNames {

  val ContributesBinding = ContributesBindingAnnotation::class.asClassName()
  val ContributesTo = ContributesToAnnotation::class.asClassName()
  val MergeComponent = MergeComponentAnnotation::class.asClassName()

  val Composable = ClassName("androidx.compose.runtime", "Composable")
  val Modifier = ClassName("androidx.compose.ui", "Modifier")

  object Circuit {
    val Ui = ClassName("com.slack.circuit.runtime.ui", "Ui")
    val UiFactory = ClassName("com.slack.circuit.runtime.ui", "Ui", "Factory")
    val Presenter = ClassName("com.slack.circuit.runtime.presenter", "Presenter")
    val PresenterFactory = ClassName("com.slack.circuit.runtime.presenter", "Presenter", "Factory")
    val Context = ClassName("com.slack.circuit.runtime", "CircuitContext")
    val Screen = ClassName("com.slack.circuit.runtime.screen", "Screen")
    val Navigator = ClassName("com.slack.circuit.runtime", "Navigator")
  }
}
