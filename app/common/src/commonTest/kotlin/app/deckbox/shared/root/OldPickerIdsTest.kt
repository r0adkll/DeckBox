package app.deckbox.shared.root

import app.deckbox.core.model.SuperType
import app.deckbox.features.cards.api.screen.pickerId
import app.deckbox.features.cards.api.screen.superTypeOfPicker
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test

/** The ids that the old builders put in a `BrowseScreen` have to be those of the game, which the new Browse reads. */
class OldPickerIdsTest {

  @Test
  fun everySupertypeHasAPickerOfTheGame() {
    SuperType.entries.filter { it != SuperType.UNKNOWN }.forEach { superType ->
      val id = superType.pickerId

      assertThat(id, superType.name).isNotNull()
      assertThat(PokemonGameDefinition.picker(id!!), superType.name).isNotNull()
      assertThat(superTypeOfPicker(id)).isEqualTo(superType)
    }
  }

  @Test
  fun anotherPickerHasNoSupertype() {
    assertThat(SuperType.UNKNOWN.pickerId).isNull()
    assertThat(superTypeOfPicker("basic-energy")).isNull()
  }
}
