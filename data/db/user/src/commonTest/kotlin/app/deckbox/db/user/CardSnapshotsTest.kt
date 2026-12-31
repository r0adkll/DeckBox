package app.deckbox.db.user

import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.Price
import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

/** Design 0001, section 5.2. */
class CardSnapshotsTest : UserDatabaseTestCase() {

  @Test
  fun aCardReadsBackWithoutItsPrices() = testUserDb { db ->
    val priced = Charizard.copy(
      variants = Charizard.variants.map {
        it.copy(rawPrices = listOf(Price.Raw("NM", 1.0, null, "USD")), pricesFetchedAt = T0)
      },
    )
    db.ensureSnapshot(priced, T0)

    assertThat(db.row().toCard()).isEqualTo(Charizard)
  }

  @Test
  fun theColumnsAreTheCardsOwn() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T1)

    val row = db.row()
    assertThat(row.copy(snapshot = "")).isEqualTo(
      User_cards(
        card_key = Charizard.key,
        game = Game.Pokemon,
        language = "en",
        expansion_key = Charizard.expansion.key,
        expansion_name = "Base",
        name = "Charizard",
        name_en = "Charizard",
        number = "4",
        sort_order = 4,
        image_small = "base1-4-s",
        image_large = "base1-4-l",
        snapshot = "",
        snapshot_version = SNAPSHOT_VERSION,
        refreshed_at = T1,
      ),
    )
  }

  @Test
  fun ensuringASnapshotKeepsTheOneThatIsThere() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.ensureSnapshot(Charizard.copy(name = "Other"), T1)

    assertThat(db.row().name).isEqualTo("Charizard")
    assertThat(db.row().refreshed_at).isEqualTo(T0)
  }

  @Test
  fun refreshingChangesEveryColumn() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    val fresh = Charizard.copy(
      name = "リザードン",
      nameEn = null,
      number = "5",
      sortOrder = null,
      images = emptyList(),
      expansion = ExpansionSummary(ExpansionKey.of(Game.Pokemon, "en", "base2"), "Jungle", nameEn = null, code = "JU"),
    )

    assertThat(db.refreshSnapshot(fresh, T1)).isTrue()

    val row = db.row()
    assertThat(row.toCard()).isEqualTo(fresh)
    assertThat(row.copy(snapshot = "")).isEqualTo(
      User_cards(
        card_key = Charizard.key,
        game = Game.Pokemon,
        language = "en",
        expansion_key = fresh.expansion.key,
        expansion_name = "Jungle",
        name = "リザードン",
        name_en = null,
        number = "5",
        sort_order = null,
        image_small = null,
        image_large = null,
        snapshot = "",
        snapshot_version = SNAPSHOT_VERSION,
        refreshed_at = T1,
      ),
    )
  }

  @Test
  fun refreshingACardTheUserDoesNotHaveWritesNothing() = testUserDb { db ->
    assertThat(db.refreshSnapshot(Charizard, T1)).isFalse()
    assertThat(db.userCardQueries.selectByKeys(listOf(Charizard.key)).executeAsList()).isEmpty()
  }

  @Test
  fun refreshingKeepsAnExpansionCodeAndNameTheFreshCopyLacks() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    val partial = Charizard.copy(
      artist = "New",
      expansion = Charizard.expansion.copy(nameEn = null, code = null),
    )

    db.refreshSnapshot(partial, T1)

    assertThat(db.row().toCard()).isEqualTo(Charizard.copy(artist = "New"))
  }

  @Test
  fun anUndecodableSnapshotRendersFromItsColumns() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.replaceSnapshotText("not json")

    val card = db.row().toCard()

    assertThat(card).isEqualTo(
      Charizard.copy(
        printedNumber = null,
        rarity = null,
        artist = null,
        rules = emptyList(),
        images = listOf(CardImage("front", small = "base1-4-s", medium = "base1-4-l", large = "base1-4-l")),
        expansion = Charizard.expansion.copy(nameEn = null, code = null),
        legalities = emptyMap(),
        variants = emptyList(),
        attributes = CardAttributes.Unreadable,
      ),
    )
    assertThat(db.row().snapshot).isEqualTo("not json")
  }

  @Test
  fun aSnapshotOfAnotherCardOrOfUnknownAttributesIsUndecodable() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    val text = db.row().snapshot

    db.replaceSnapshotText(text.replace("base1-4\"", "base1-5\""))
    assertThat(db.row().toCard().attributes).isEqualTo(CardAttributes.Unreadable)

    db.replaceSnapshotText(text.replace("\"game\":\"pokemon\"", "\"game\":\"newgame\""))
    assertThat(db.row().toCard().attributes).isEqualTo(CardAttributes.Unreadable)
  }

  @Test
  fun aReadableCopyReplacesAnUndecodableSnapshotAndRecoversItsExpansionCode() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.replaceSnapshotText(db.row().snapshot.replace("\"game\":\"pokemon\"", "\"game\":\"newgame\""))

    db.refreshSnapshot(Charizard.copy(expansion = Charizard.expansion.copy(code = null)), T1)

    assertThat(db.row().toCard()).isEqualTo(Charizard)
  }

  @Test
  fun anUnreadableCardIsNeverWritten() = testUserDb { db ->
    val unreadable = Charizard.copy(attributes = CardAttributes.Unreadable)
    assertFailure { db.ensureSnapshot(unreadable, T0) }.isInstanceOf<IllegalArgumentException>()
    assertThat(db.userCardQueries.selectByKey(Charizard.key).executeAsOneOrNull()).isNull()

    db.ensureSnapshot(Charizard, T0)
    db.ensureSnapshot(unreadable, T1)
    assertThat(db.refreshSnapshot(unreadable, T1)).isFalse()
    assertThat(db.row().toCard()).isEqualTo(Charizard)
  }

  private fun UserDatabase.row(): User_cards = userCardQueries.selectByKey(Charizard.key).executeAsOne()

  private fun UserDatabase.replaceSnapshotText(text: String) {
    val row = row()
    userCardQueries.update(
      card_key = row.card_key,
      game = row.game,
      language = row.language,
      expansion_key = row.expansion_key,
      expansion_name = row.expansion_name,
      name = row.name,
      name_en = row.name_en,
      number = row.number,
      sort_order = row.sort_order,
      image_small = row.image_small,
      image_large = row.image_large,
      snapshot = text,
      snapshot_version = row.snapshot_version,
      refreshed_at = row.refreshed_at,
    )
  }
}
