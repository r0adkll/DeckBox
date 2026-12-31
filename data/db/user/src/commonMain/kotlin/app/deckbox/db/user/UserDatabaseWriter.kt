package app.deckbox.db.user

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The only way to write to the [UserDatabase]. Writes run one at a time, in the order they arrive. Design 0001,
 * section 5.4.
 */
interface UserDatabaseWriter {

  /**
   * Runs [block] in one transaction and returns its result. If [block] throws, nothing is written.
   *
   * A write that was accepted is carried out even if the caller is cancelled while it waits, so leaving a screen does
   * not lose it.
   *
   * @throws WriteRefusedException if [writeExclusively] is waiting or running. The write is not retried.
   */
  suspend fun <T> write(block: UserDatabase.() -> T): T

  /**
   * Refuses new writes, waits for those already queued, and then runs [block]. Writes are accepted again when it
   * ends. For deleting the user's data (design 0007, section 8).
   *
   * [block] is not in a transaction, so that it can also run `VACUUM` and do work outside the database. It goes on if
   * the caller is cancelled. It must not call [write], which would be refused.
   *
   * @throws WritesPendingException if the queued writes take longer than [queueTimeout]. [block] has not run.
   * @throws WriteRefusedException if another exclusive write is waiting or running
   */
  suspend fun <T> writeExclusively(
    queueTimeout: Duration = 30.seconds,
    block: suspend (UserDatabase) -> T,
  ): T
}

/** The user's data is being deleted, so the write was not accepted. */
class WriteRefusedException : IllegalStateException("The user database is not accepting writes")

/** The writes that were already queued did not finish in time. */
class WritesPendingException : IllegalStateException("Earlier writes to the user database are still running")

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class QueueingUserDatabaseWriter(
  private val database: UserDatabase,
  private val dispatcherProvider: DispatcherProvider,
) : UserDatabaseWriter {

  private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.databaseWrite)
  private val queue = Channel<suspend () -> Unit>(Channel.UNLIMITED)

  /** Makes "is it refused?" and "put it in the queue" one step. */
  private val gate = Mutex()
  private var refusing = false

  init {
    scope.launch {
      for (work in queue) work()
    }
  }

  override suspend fun <T> write(block: UserDatabase.() -> T): T {
    val result = CompletableDeferred<Result<T>>()
    enqueue {
      result.complete(runCatching { database.transactionWithResult { database.block() } })
    }
    return result.await().getOrThrow()
  }

  override suspend fun <T> writeExclusively(
    queueTimeout: Duration,
    block: suspend (UserDatabase) -> T,
  ): T {
    val reached = CompletableDeferred<Unit>()
    val finished = CompletableDeferred<Unit>()
    // Holds the queue from the moment the earlier writes are done
    enqueue(refuseLater = true) {
      reached.complete(Unit)
      finished.await()
    }
    // Waits on another dispatcher, because a slow write occupies the only thread of `databaseWrite`
    return scope.async(dispatcherProvider.io) {
      try {
        withTimeoutOrNull(queueTimeout) { reached.await() } ?: throw WritesPendingException()
        withContext(dispatcherProvider.databaseWrite) { block(database) }
      } finally {
        finished.complete(Unit)
        withContext(NonCancellable) {
          gate.withLock { refusing = false }
        }
      }
    }.await()
  }

  private suspend fun enqueue(refuseLater: Boolean = false, work: suspend () -> Unit) {
    gate.withLock {
      if (refusing) throw WriteRefusedException()
      refusing = refuseLater
      queue.trySend(work).getOrThrow()
    }
  }
}
