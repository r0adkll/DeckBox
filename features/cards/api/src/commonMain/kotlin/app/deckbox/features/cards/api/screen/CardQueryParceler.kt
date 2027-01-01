package app.deckbox.features.cards.api.screen

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.screens.CommonParceler

/** For a screen that holds a search. The query is written as JSON. */
expect object CardQueryParceler : CommonParceler<CardQuery>
