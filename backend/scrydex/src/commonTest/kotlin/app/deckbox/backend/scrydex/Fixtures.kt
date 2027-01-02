package app.deckbox.backend.scrydex

/**
 * Answers written by hand in the shapes that `docs/research/scrydex-live-verification.md` describes. **No card,
 * expansion, price or figure here is real, and none may be copied from a real answer:** Scrydex has not said yet whether
 * samples may be published.
 */
object Fixtures {

  /** An English card with two variants, one of them without prices. */
  val englishCard = """
    {
      "id": "zz1-7",
      "name": "Inkwell Moth",
      "supertype": "Pokémon",
      "subtypes": ["Stage 1"],
      "types": ["Grass"],
      "hp": "70",
      "evolves_from": ["Paper Grub"],
      "rules": null,
      "abilities": [{"type": "Ability", "name": "Blot", "text": "An invented ability."}],
      "attacks": [
        {"cost": ["Grass", "Colorless"], "converted_energy_cost": 2, "name": "Smudge", "text": null, "damage": "30+"},
        {"cost": ["Colorless"], "converted_energy_cost": 1, "name": "Fold", "text": "", "damage": null}
      ],
      "weaknesses": [{"type": "Fire", "value": "×2"}],
      "resistances": null,
      "retreat_cost": ["Colorless"],
      "converted_retreat_cost": 1,
      "national_pokedex_numbers": [99901],
      "flavor_text": "It was never printed.",
      "regulation_mark": "Q",
      "number": "7",
      "printed_number": "7/12",
      "rarity": "Common",
      "rarity_code": "C",
      "artist": "Nobody",
      "legalities": [
        {"format": "Standard", "status": "Legal"},
        {"format": "Expanded", "status": "Not Legal"}
      ],
      "images": [{
        "type": "front",
        "small": "https://images.example/zz1-7/small",
        "medium": "https://images.example/zz1-7/medium",
        "large": "https://images.example/zz1-7/large"
      }],
      "expansion": {
        "id": "zz1",
        "name": "Paper Harbor",
        "code": "PHB",
        "series": "Imaginary",
        "total": 14,
        "printed_total": 12,
        "language": "English",
        "language_code": "EN",
        "release_date": "2001/02/03",
        "is_online_only": false,
        "logo": "https://images.example/zz1-logo/logo",
        "symbol": "https://images.example/zz1-symbol/symbol"
      },
      "language": "English",
      "language_code": "EN",
      "expansion_sort_order": 7,
      "variants": [
        {
          "name": "normal",
          "origin": "zz1",
          "marketplaces": [{"name": "nowhere", "product_id": "0"}],
          "images": [],
          "prices": [
            {
              "type": "raw", "condition": "NM", "grade": null, "company": null, "is_perfect": false,
              "is_signed": false, "is_error": false, "low": 1.11, "market": 2.22, "currency": "USD"
            },
            {"type": "raw", "condition": "LP", "is_signed": true, "market": 3, "currency": "USD"}
          ]
        },
        {"name": "inventedStampHolofoil ", "images": null, "prices": []}
      ]
    }
  """.trimIndent()

  /** A Japanese card, with a near-mint price in two currencies. */
  val japaneseCard = """
    {
      "id": "zz2_ja-3",
      "name": "ダミーカード",
      "supertype": "ポケモン",
      "subtypes": ["たね"],
      "hp": "50",
      "attacks": [{"cost": ["水"], "converted_energy_cost": 1, "name": "ためし", "text": null, "damage": null}],
      "number": "3",
      "language": "Japanese",
      "language_code": "JA",
      "expansion": {
        "id": "zz2_ja", "name": "みほん", "code": null, "translation": {"en": {"name": "Specimen"}}
      },
      "variants": [{
        "name": "normal",
        "prices": [
          {
            "type": "raw", "condition": "NM", "low": 111, "mid": 222, "high": 333, "market": 222, "currency": "JPY",
            "source_currency": "JPY"
          },
          {"type": "raw", "condition": "NM", "market": 1.11, "currency": "USD"}
        ]
      }],
      "translation": {
        "en": {
          "name": "Dummy Card",
          "supertype": "Pokémon",
          "subtypes": ["Basic"],
          "attacks": [{"cost": ["Water"], "name": "Trial", "text": null, "damage": ""}],
          "rules": null,
          "rarity": "Common"
        }
      }
    }
  """.trimIndent()

  val expansion = """
    {
      "id": "zz2_ja", "name": "みほん", "code": null, "series": "Imaginary", "total": 5, "printed_total": 4,
      "language": "Japanese", "language_code": "JA", "release_date": "2001/02/03", "is_online_only": null,
      "translation": {"en": {"name": "Specimen"}}
    }
  """.trimIndent()

  val usage = """
    {
      "data": {
        "total_credits_consumed": 12,
        "credits_remaining": 34,
        "allocated_credits": 46,
        "overage_credits_consumed": 0,
        "credit_cap": 46,
        "period_start": "2001-02-03T04:05:06.789Z",
        "period_end": "2001-03-03T04:05:06.789Z",
        "daily_usage": [{"date": "2001-02-03", "credits": 12}]
      }
    }
  """.trimIndent()

  fun one(item: String) = """{"data": $item}"""

  fun page(vararg items: String, page: Int = 1, totalCount: Int = items.size) =
    """
      {
        "data": [${items.joinToString()}],
        "page": $page, "page_size": 100, "count": ${items.size}, "total_count": $totalCount
      }
    """.trimIndent()

  const val INVALID_CREDENTIALS = """{"error": {"message": "An invented sentence", "code": "INVALID_CREDENTIALS"}}"""

  /** From the docs: nobody has seen it. */
  const val CREDIT_CAP_HIT = """{"error": "CREDIT_CAP_HIT", "message": "An invented sentence"}"""
}
