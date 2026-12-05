package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQuery
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommand
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.investigation.events.domain.ParticipantRole
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQuery
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import org.slf4j.LoggerFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class InvestigationEventFeed(
    private val search: SearchInvestigationEventsQueryHandler,
    private val latest: FindLatestSequenceQueryHandler,
    private val promote: PromoteDueDelayedEventsCommandHandler,
    private val seats: SearchSeatsQueryHandler,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val pollInterval: Duration = 1.seconds,
    private val retryDelay: Duration = 1.seconds,
    private val seatCheckInterval: Duration = 5.seconds,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {
    private val log = LoggerFactory.getLogger(InvestigationEventFeed::class.java)
    private val lock = Mutex()
    private val hubs = mutableMapOf<String, Hub>()

    // The reads before the stream exists validate the input and check the database, so errors still get a status code.
    suspend fun subscribe(
        investigationId: String,
        memberId: String,
        role: ParticipantRole,
        lastEventId: Long?,
    ): Flow<FeedEvent> {
        promote.handle(PromoteDueDelayedEventsCommand(investigationId))
        val latestAtConnect = latest.handle(FindLatestSequenceQuery(investigationId)).value
        if (lastEventId != null) search.handle(SearchInvestigationEventsQuery(investigationId, lastEventId, 1))
        return flow {
            val subscription = join(investigationId, memberId, latestAtConnect)
            try {
                val events =
                    flow {
                        if (lastEventId != null) emitAll(replay(investigationId, lastEventId, subscription.joinedAt, role))
                        if (!hasEndedAt(investigationId, subscription.joinedAt)) {
                            emitAll(subscription.events.receiveAsFlow().filter { it.isVisibleTo(role) }.map { FeedEvent.Live(it) })
                        }
                    }
                emitAll(events.transformWhile { emit(it); !it.event.isTerminal() })
            } finally {
                leave(investigationId, subscription)
            }
        }
    }

    // An investigation that ended before this subscriber joined never publishes its terminal event again, so without
    // this check the stream would stay open and silent.
    private suspend fun hasEndedAt(
        investigationId: String,
        joinedAt: Long,
    ): Boolean {
        if (joinedAt <= 0) return false
        val last = search.handle(SearchInvestigationEventsQuery(investigationId, joinedAt - 1, 1)).firstOrNull()
        return last != null && last.sequence.value == joinedAt && last.isTerminal()
    }

    suspend fun activeInvestigations(): Int = lock.withLock { hubs.size }

    fun close() {
        scope.cancel()
    }

    // Joining reads the hub's position and registers the subscriber in one step, so every event after that position
    // reaches the subscriber's channel and every event up to it comes from the database: nothing is lost or repeated.
    // The channel is only drained once replay ends, so a replay during which more than BUFFER events arrive is
    // disconnected afterwards; with the few events a game produces that cannot happen in practice.
    private suspend fun join(
        investigationId: String,
        memberId: String,
        latestAtConnect: Long,
    ): Subscription =
        lock.withLock {
            val hub = hubs.getOrPut(investigationId) { startHub(investigationId, latestAtConnect) }
            val subscription = Subscription(hub, memberId, joinedAt = hub.publishedUpTo, events = Channel(BUFFER))
            hub.subscribers += subscription
            subscription
        }

    private fun startHub(
        investigationId: String,
        from: Long,
    ): Hub {
        val hub = Hub(publishedUpTo = from)
        hub.poller = scope.launch { poll(investigationId, hub) }
        return hub
    }

    private suspend fun leave(
        investigationId: String,
        subscription: Subscription,
    ) {
        withContext(NonCancellable) {
            lock.withLock {
                val hub = subscription.hub
                hub.subscribers -= subscription
                subscription.events.close()
                if (hub.subscribers.isEmpty()) stop(investigationId, hub)
            }
        }
    }

    private fun stop(
        investigationId: String,
        hub: Hub,
    ) {
        hub.poller.cancel()
        hubs.remove(investigationId, hub)
    }

    private fun replay(
        investigationId: String,
        after: Long,
        upTo: Long,
        role: ParticipantRole,
    ): Flow<FeedEvent> =
        flow {
            var cursor = after
            while (cursor < upTo) {
                val page =
                    search.handle(SearchInvestigationEventsQuery(investigationId, cursor, PAGE))
                        .takeWhile { it.sequence.value <= upTo }
                if (page.isEmpty()) break
                page.filter { it.isVisibleTo(role) }.forEach { emit(FeedEvent.Replayed(it)) }
                cursor = page.last().sequence.value
            }
        }

    // Publishing in order is only safe because sequence numbers are allocated inside the recording transaction: a
    // later sequence can never become visible before an earlier one, so advancing to the last event seen skips nothing.
    private suspend fun poll(
        investigationId: String,
        hub: Hub,
    ) {
        var failures = 0
        var lastSeatCheck = timeSource.markNow()
        flow<Nothing> {
            while (true) {
                if (lastSeatCheck.elapsedNow() >= seatCheckInterval) {
                    closeRemovedSeats(investigationId, hub)
                    lastSeatCheck = timeSource.markNow()
                }
                promote.handle(PromoteDueDelayedEventsCommand(investigationId))
                val page = search.handle(SearchInvestigationEventsQuery(investigationId, hub.publishedUpTo, PAGE))
                failures = 0
                publish(investigationId, hub, page)
                if (page.size < PAGE) delay(pollInterval)
            }
        }.retryWhen { cause, _ ->
            failures++
            if (failures == 1) {
                log.warn("Polling the events of investigation {} failed, retrying", investigationId, cause)
            } else {
                log.warn("Polling the events of investigation {} failed {} times in a row: {}", investigationId, failures, cause.message)
            }
            if (failures >= MAX_CONSECUTIVE_FAILURES) {
                false
            } else {
                delay(retryDelay)
                true
            }
        }.catch {
            giveUp(investigationId, hub)
        }.collect()
    }

    // A subscriber that is too far behind is disconnected instead of holding the others back;
    // its client reconnects with the last event id and the missed events come from the database.
    private suspend fun publish(
        investigationId: String,
        hub: Hub,
        events: List<InvestigationEvent>,
    ) {
        lock.withLock {
            events.forEach { event ->
                val tooSlow = hub.subscribers.filterNot { it.events.trySend(event).isSuccess }
                tooSlow.forEach { it.events.close() }
                hub.subscribers -= tooSlow.toSet()
                hub.publishedUpTo = event.sequence.value
            }
            if (hub.subscribers.isEmpty()) stop(investigationId, hub)
        }
    }

    // Only subscribers connected before the read are judged: a member who registered and connected after it would be
    // missing from the result and must not be disconnected. The client of a closed stream reconnects and is refused.
    private suspend fun closeRemovedSeats(
        investigationId: String,
        hub: Hub,
    ) {
        val connected = lock.withLock { hub.subscribers.toSet() }
        val seated = seats.handle(SearchSeatsQuery(investigationId))
        lock.withLock {
            val removed = connected.filter { it in hub.subscribers && !seated.isSeated(it.memberId) }
            removed.forEach { it.events.close() }
            hub.subscribers -= removed.toSet()
            if (hub.subscribers.isEmpty()) stop(investigationId, hub)
        }
    }

    // After repeated failures the subscribers are disconnected: their clients reconnect and get a real status code.
    private suspend fun giveUp(
        investigationId: String,
        hub: Hub,
    ) {
        lock.withLock {
            hub.subscribers.forEach { it.events.close() }
            hub.subscribers.clear()
            stop(investigationId, hub)
        }
    }

    private class Subscription(
        val hub: Hub,
        val memberId: String,
        val joinedAt: Long,
        val events: Channel<InvestigationEvent>,
    )

    private class Hub(
        var publishedUpTo: Long,
    ) {
        val subscribers = mutableSetOf<Subscription>()
        lateinit var poller: Job
    }

    private companion object {
        const val PAGE = PageSize.MAX
        const val BUFFER = 1000
        const val MAX_CONSECUTIVE_FAILURES = 10
    }
}
