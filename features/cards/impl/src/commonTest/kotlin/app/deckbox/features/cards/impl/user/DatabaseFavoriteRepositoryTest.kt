package app.deckbox.features.cards.impl.user

import app.cash.turbine.test
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.insertUnknownGameRows
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.db.unknownGameRows
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.db.user.WriteRefusedException
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.cards.impl.catalog.pass
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope

class DatabaseFavoriteRepositoryTest {

  private val time = FakeFatherTime()
  private val charizard = testPokemonCard("base1-4", "Charizard")
  private val pikachu = testPokemonCard("base1-58", "Pikachu")

  @Test
  fun aMarkedCardIsListedInFullWithTheNewestFirst() = favoritesTest { repository, _ ->
    repository.add(charizard)
    time.pass(1.minutes)
    repository.add(pikachu)

    assertThat(repository.observeFavorites(Game.Pokemon).first()).containsExactly(pikachu, charizard)
    assertThat(repository.observeFavoriteKeys().first()).isEqualTo(setOf(charizard.key, pikachu.key))
  }

  @Test
  fun aMarkCanBeRemovedAndSetAgain() = favoritesTest { repository, _ ->
    repository.observeIsFavorite(charizard.key).test {
      assertThat(awaitItem()).isFalse()
      repository.add(charizard)
      assertThat(awaitItem()).isTrue()
      repository.remove(charizard.key)
      assertThat(awaitItem()).isFalse()
      repository.add(charizard)
      assertThat(awaitItem()).isTrue()
    }
  }

  @Test
  fun aCardMarkedAgainIsTheNewest() = favoritesTest { repository, _ ->
    listOf(charizard, pikachu).forEach {
      repository.add(it)
      time.pass(1.minutes)
    }

    repository.remove(charizard.key)
    repository.add(charizard)
    assertThat(repository.observeFavorites(Game.Pokemon).first()).containsExactly(charizard, pikachu)

    // Marking a card that is marked does not move it
    time.pass(1.minutes)
    repository.add(pikachu)
    assertThat(repository.observeFavorites(Game.Pokemon).first()).containsExactly(charizard, pikachu)
  }

  @Test
  fun favoritesAreThoseOfOneGameInEveryLanguage() = favoritesTest { repository, databases ->
    val japanese = testPokemonCard("sv3_ja-1", language = "ja")
    // By hand, because the repository takes no card that this build cannot read
    listOf(
      """
      INSERT INTO user_cards VALUES (
        'lorcana:en:1-1', 'lorcana', 'en', 'lorcana:en:1', 'First', 'Ariel', NULL, '1', 1, 'small', 'large', '{}', 1, 5
      )
      """,
      "INSERT INTO favorites VALUES ('lorcana:en:1-1', 5, 5, NULL)",
    ).forEach { databases.userDriver.execute(identifier = null, it, parameters = 0) }
    repository.add(charizard)
    time.pass(1.minutes)
    repository.add(japanese)

    assertThat(repository.observeFavorites(Game.Pokemon).first()).containsExactly(japanese, charizard)
    assertThat(repository.observeFavorites(Game.Lorcana).first().map { it.key })
      .containsExactly(CardKey("lorcana:en:1-1"))
  }

  @Test
  fun aFavoriteOfAnUnknownGameIsSkippedAndKept() = favoritesTest { repository, databases ->
    databases.insertUnknownGameRows()
    val before = databases.unknownGameRows()
    repository.add(charizard)

    assertThat(repository.observeFavorites(Game.Pokemon).first()).containsExactly(charizard)
    assertThat(repository.observeFavoriteKeys().first()).isEqualTo(setOf(charizard.key))
    assertThat(databases.unknownGameRows()).isEqualTo(before)
  }

  @Test
  fun moreFavoritesThanOneStatementTakesAreAllListed() = favoritesTest { repository, _ ->
    val cards = (1..1_001).map { testPokemonCard("base1-$it") }
    cards.forEach { repository.add(it) }

    assertThat(repository.observeFavorites(Game.Pokemon).first().toSet()).isEqualTo(cards.toSet())
  }

  @Test
  fun aCardThatCannotBeKeptIsNotMarked() = favoritesTest { repository, databases ->
    assertFailure { repository.add(charizard.copy(attributes = CardAttributes.Unreadable)) }
      .isInstanceOf<IllegalArgumentException>()
    databases.userWriter.writeExclusively {
      assertFailure { repository.add(charizard) }.isInstanceOf<WriteRefusedException>()
    }

    assertThat(repository.observeFavorites(Game.Pokemon).first()).isEmpty()
  }

  private fun favoritesTest(
    block: suspend TestScope.(FavoriteRepository, TestDatabases) -> Unit,
  ) = testDatabases { databases ->
    block(DatabaseFavoriteRepository(databases.userReader, databases.userWriter, time), databases)
  }
}
