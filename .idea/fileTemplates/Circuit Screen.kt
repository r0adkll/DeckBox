#if (${PACKAGE_NAME} && ${PACKAGE_NAME} != "")package ${PACKAGE_NAME}

#end
#parse("File Header.java")
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.common.screens.${NAME}Screen
import app.deckbox.core.di.UiScope
import com.slack.circuit.codegen.annotations.CircuitInject

@CircuitInject(${NAME}Screen::class, UiScope::class)
@Composable
fun ${NAME}(
  state: ${NAME}UiState,
  modifier: Modifier = Modifier,
) {
  TODO("Add your compose UI code here")
}
