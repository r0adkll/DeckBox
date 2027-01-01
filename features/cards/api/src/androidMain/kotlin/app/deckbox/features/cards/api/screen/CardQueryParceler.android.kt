package app.deckbox.features.cards.api.screen

import android.os.Parcel
import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.search.CardQuery
import kotlinx.parcelize.Parceler

actual object CardQueryParceler : Parceler<CardQuery> {
  override fun create(parcel: Parcel): CardQuery =
    ContractJson.decodeFromString(CardQuery.serializer(), checkNotNull(parcel.readString()))

  override fun CardQuery.write(parcel: Parcel, flags: Int) =
    parcel.writeString(ContractJson.encodeToString(CardQuery.serializer(), this))
}
