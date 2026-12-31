package app.deckbox.common.screens

import android.os.Parcel
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import kotlinx.parcelize.Parceler

actual object CardKeyParceler : Parceler<CardKey> {
  override fun create(parcel: Parcel): CardKey = CardKey(checkNotNull(parcel.readString()))
  override fun CardKey.write(parcel: Parcel, flags: Int) = parcel.writeString(value)
}

actual object ExpansionKeyParceler : Parceler<ExpansionKey> {
  override fun create(parcel: Parcel): ExpansionKey = ExpansionKey(checkNotNull(parcel.readString()))
  override fun ExpansionKey.write(parcel: Parcel, flags: Int) = parcel.writeString(value)
}
