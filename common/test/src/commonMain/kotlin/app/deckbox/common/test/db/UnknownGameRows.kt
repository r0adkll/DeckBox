package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult

/** The id of the deck and of the booster pack that [insertUnknownGameRows] adds. */
const val UNKNOWN_GAME_ID = "future"

private val inserts = listOf(
  """
  INSERT INTO user_cards VALUES (
    'futuregame:en:f1-1', 'futuregame', 'en', 'futuregame:en:f1', 'First', 'Card', NULL, '1', 1, 'small', 'large',
    '{}', 9, 5
  )
  """,
  "INSERT INTO decks VALUES ('future', 'futuregame', 'Deck', NULL, '[]', NULL, 5, 5, NULL)",
  "INSERT INTO deck_cards VALUES ('future-1', 'future', 'futuregame:en:f1-1', 'main', 2, 5, 5, NULL)",
  "INSERT INTO booster_packs VALUES ('future', 'futuregame', 'Pack', 5, 5, NULL)",
  "INSERT INTO booster_pack_cards VALUES ('future-1', 'future', 'futuregame:en:f1-1', 2, 5, 5, NULL)",
  "INSERT INTO favorites VALUES ('futuregame:en:f1-1', 5, 5, NULL)",
  "INSERT INTO collection_entries VALUES ('future-1', 'futuregame:en:f1-1', 'normal', NULL, NULL, NULL, 2, 5, 5, NULL)",
)

private val selects = listOf(
  "SELECT * FROM user_cards WHERE game = 'futuregame'" to 14,
  "SELECT * FROM decks WHERE id = 'future'" to 9,
  "SELECT * FROM deck_cards WHERE id = 'future-1'" to 8,
  "SELECT * FROM booster_packs WHERE id = 'future'" to 6,
  "SELECT * FROM booster_pack_cards WHERE id = 'future-1'" to 7,
  "SELECT * FROM favorites WHERE card_key = 'futuregame:en:f1-1'" to 4,
  "SELECT * FROM collection_entries WHERE id = 'future-1'" to 10,
)

/**
 * Adds one row to every table of the user database, of a game this build does not know, as a newer version of the app
 * would leave behind. Observers are not told.
 */
fun TestDatabases.insertUnknownGameRows() = inserts.forEach {
  userDriver.execute(identifier = null, it, parameters = 0)
}

/** Every column of the rows that [insertUnknownGameRows] added, as they are now. */
fun TestDatabases.unknownGameRows(): List<List<String?>> = selects.flatMap { (sql, columns) ->
  userDriver.executeQuery(
    identifier = null,
    sql = sql,
    mapper = { cursor ->
      val rows = mutableListOf<List<String?>>()
      while (cursor.next().value) rows += List(columns, cursor::getString)
      QueryResult.Value(rows)
    },
    parameters = 0,
  ).value
}
