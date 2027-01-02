package app.deckbox.core.catalog

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

private object AskedByUser : AbstractCoroutineContextElement(Key), CoroutineContext.Element {
  object Key : CoroutineContext.Key<AskedByUser>
}

/**
 * Makes the catalog requests of [block] as what they are: a tap on a button that named their cost. In
 * [CatalogMode.Direct] such a request is always sent. Without this, one that failed and was charged only gives its
 * failure again, because opening a screen must not pay twice. Design 0002, amendment 8, A2. In
 * [CatalogMode.Backend] it makes no difference.
 *
 * It travels in the coroutine's context. Whoever moves a request to another scope takes it along with
 * [askedByUserContext].
 */
suspend fun <T> askedByUser(block: suspend () -> T): T = withContext(AskedByUser) { block() }

/** Whether this runs in [askedByUser]. */
suspend fun isAskedByUser(): Boolean = currentCoroutineContext()[AskedByUser.Key] != null

/** For a coroutine in another scope that carries out a request of this one. */
suspend fun askedByUserContext(): CoroutineContext =
  currentCoroutineContext()[AskedByUser.Key] ?: EmptyCoroutineContext
