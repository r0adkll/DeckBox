package app.deckbox.core.cards

import kotlinx.datetime.Instant

/**
 * A number of copies of one card that the user owns. Design 0001, sections 5.3 and 5.5.
 *
 * @property id a client-generated UUID, stable across devices
 */
data class CollectionEntry(
  val id: String,
  val identity: Identity,
  val count: Int,
  val createdAt: Instant,
  val updatedAt: Instant,
) {

  /**
   * What makes an entry distinct. Absent values are equal to each other, so there is one unrefined entry per card
   * and variant.
   *
   * @property variant the upstream variant name, which may no longer be among the card's variants
   * @property condition optional raw condition: NM, LP, MP, HP or DM
   * @property gradeCompany optional grading company, set together with [grade]
   * @property grade optional grade; a graded entry has no [condition]
   * @throws IllegalArgumentException if only one of [gradeCompany] and [grade] is set, or if [grade] and
   * [condition] both are
   */
  data class Identity(
    val cardKey: CardKey,
    val variant: String,
    val condition: String? = null,
    val gradeCompany: String? = null,
    val grade: String? = null,
  ) {
    init {
      require((gradeCompany == null) == (grade == null)) { "A grade needs a grading company, and the reverse" }
      require(grade == null || condition == null) { "A graded entry has no condition" }
    }
  }
}
