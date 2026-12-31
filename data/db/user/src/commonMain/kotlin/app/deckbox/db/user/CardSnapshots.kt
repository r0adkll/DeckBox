package app.deckbox.db.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.StoredJson
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * The version of the stored [Card] JSON, kept in `user_cards.snapshot_version`. Nothing reads it back yet: a snapshot
 * that does not decode is handled the same way whatever its version. Design 0001, section 5.2.
 */
internal const val SNAPSHOT_VERSION = 1

/**
 * Writes the snapshot of [card] if there is none. Call it in the same [UserDatabaseWriter.write] as the row that
 * refers to the card, and before that row. Design 0001, section 5.2.
 *
 * @throws IllegalArgumentException if [card] is [CardAttributes.Unreadable] and has no snapshot yet
 */
fun UserDatabase.ensureSnapshot(card: Card, now: Instant) {
  if (card.attributes == CardAttributes.Unreadable) {
    requireNotNull(userCardQueries.selectByKey(card.key).executeAsOneOrNull()) {
      "A card this build cannot read cannot be added to user data: ${card.key.value}"
    }
    return
  }
  userCardQueries.insertIfAbsent(card.toSnapshotRow(now))
}

/**
 * Replaces the snapshot of [card] with this fresh copy, if the user has the card. Design 0001, section 5.2.
 *
 * An unreadable copy changes nothing. A readable one replaces any stored snapshot, also one that does not decode. The
 * expansion's English name and code are kept if the fresh copy lacks them (section 8).
 *
 * @return whether a snapshot was replaced
 */
fun UserDatabase.refreshSnapshot(card: Card, now: Instant): Boolean = transactionWithResult {
  if (card.attributes == CardAttributes.Unreadable) return@transactionWithResult false
  val stored = userCardQueries.selectByKey(card.key).executeAsOneOrNull() ?: return@transactionWithResult false

  val row = card.keepingKnownExpansionValues(stored).toSnapshotRow(now)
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
    snapshot = row.snapshot,
    snapshot_version = row.snapshot_version,
    refreshed_at = row.refreshed_at,
  )
  true
}

/**
 * The card in this snapshot, without prices. If the snapshot does not decode, the failure is logged and the card is
 * built from the plain columns, with [CardAttributes.Unreadable]. Never throws. Design 0001, section 5.2.
 */
fun User_cards.toCard(): Card {
  val decoded = runCatching { StoredJson.decodeFromString<Card>(snapshot) }
    .mapCatching { card ->
      check(card.key == card_key) { "The snapshot is of ${card.key.value}" }
      check(card.attributes.belongTo(game)) { "The snapshot has another game's attributes" }
      card
    }
  return decoded.getOrElse { error ->
    bark("CardSnapshots", LogPriority.ERROR, error) { "Unreadable snapshot of ${card_key.value}" }
    toUnreadableCard()
  }
}

private fun CardAttributes.belongTo(game: Game): Boolean = when (this) {
  is CardAttributes.Pokemon -> game == Game.Pokemon
  CardAttributes.Unreadable -> true
}

private fun User_cards.toUnreadableCard(): Card {
  val small = image_small ?: image_large
  val large = image_large ?: image_small
  return Card(
    key = card_key,
    name = name,
    nameEn = name_en,
    number = number,
    printedNumber = null,
    sortOrder = sort_order,
    rarity = null,
    rarityCode = null,
    artist = null,
    rules = emptyList(),
    images = if (small != null && large != null) {
      listOf(CardImage(type = FRONT, small = small, medium = large, large = large))
    } else {
      emptyList()
    },
    expansion = ExpansionSummary(key = expansion_key, name = expansion_name, nameEn = null, code = null),
    legalities = emptyMap(),
    variants = emptyList(),
    attributes = CardAttributes.Unreadable,
  )
}

private fun Card.toSnapshotRow(now: Instant): User_cards {
  require(attributes.belongTo(game)) { "The attributes of ${key.value} are of another game" }
  val image = images.firstOrNull { it.type == FRONT } ?: images.firstOrNull()
  return User_cards(
    card_key = key,
    game = game,
    language = language,
    expansion_key = expansion.key,
    expansion_name = expansion.name,
    name = name,
    name_en = nameEn,
    number = number,
    sort_order = sortOrder,
    image_small = image?.small,
    image_large = image?.large,
    snapshot = StoredJson.encodeToString(this),
    snapshot_version = SNAPSHOT_VERSION,
    refreshed_at = now,
  )
}

private fun Card.keepingKnownExpansionValues(stored: User_cards): Card {
  if (expansion.nameEn != null && expansion.code != null) return this
  // Only the expansion, since the rest of the stored snapshot may be what does not decode
  val known = runCatching { StoredJson.decodeFromString<SnapshotExpansion>(stored.snapshot).expansion }.getOrNull()
  if (known == null || known.key != expansion.key) return this
  return copy(
    expansion = expansion.copy(
      nameEn = expansion.nameEn ?: known.nameEn,
      code = expansion.code ?: known.code,
    ),
  )
}

@Serializable
private class SnapshotExpansion(val expansion: ExpansionSummary)

private const val FRONT = "front"
