package mystery.game.backend.investigation.events.infrastructure.rest.stream

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.UserIdMother
import java.time.OffsetDateTime
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.ParticipantRole
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class InvestigationEventFeedTest {
    private val repository = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val phones = FakePhoneRepository()
    private val investigations = FakeInvestigationRepository()
    private val members = FakeMemberRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val transactions = FakeTransactionRunner()
    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val start = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        delayedEvents.resetFake()
        phones.resetFake()
        investigations.resetFake()
        members.resetFake()
        allocator.resetFake()
        transactions.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
        phones.elements[investigationId] = PhoneMother.open(investigationId)
    }

    @Test
    fun `a due delayed event is promoted when a subscriber connects and a replay from before it delivers it`() =
        runTest {
            val due = delayed(visibleAt = start.minusSeconds(1))
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 0)
            passTime(2.seconds)

            delayedEvents.assertCount(0)
            subscription.sequences() shouldBe listOf(1L)
            subscription.replayed() shouldBe listOf(true)
            subscription.payloads() shouldBe listOf(announced(due))
        }

    @Test
    fun `a due delayed event is promoted on connect even when no backlog is requested`() =
        runTest {
            delayed(visibleAt = start.minusSeconds(1))
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            passTime(2.seconds)

            delayedEvents.assertCount(0)
            subscription.sequences() shouldBe emptyList()
            repository.search(latestAfterNone()).map { it.sequence.value } shouldBe listOf(1L)
        }

    @Test
    fun `a delayed event that becomes due while the stream is open is promoted by the poll and delivered live`() =
        runTest {
            val pending = delayed(visibleAt = start.plusSeconds(5))
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            passTime(3.seconds)
            subscription.sequences() shouldBe emptyList()
            delayedEvents.assertCount(1)

            passTime(4.seconds)

            delayedEvents.assertCount(0)
            subscription.sequences() shouldBe listOf(1L)
            subscription.replayed() shouldBe listOf(false)
            subscription.payloads() shouldBe listOf(announced(pending))
        }

    @Test
    fun `a failing promotion is retried like a failing poll and the event is delivered afterwards`() =
        runTest {
            val pending = delayed(visibleAt = start.plusSeconds(1))
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            delayedEvents.shouldFailWith(IllegalStateException("database unavailable"))

            passTime(5.seconds)

            subscription.sequences() shouldBe listOf(1L)
            subscription.payloads() shouldBe listOf(announced(pending))
        }

    @Test
    fun `a failing promotion while subscribing fails before any stream exists and starts no poll loop`() =
        runTest {
            delayedEvents.shouldFailWith(IllegalStateException("database unavailable"))
            val feed = newFeed()

            assertFailsWith<IllegalStateException> { feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null) }

            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `without a last event id the backlog is skipped and only new events arrive`() =
        runTest {
            record(1)
            record(2)
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            record(3)
            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(3L)
            subscription.replayed() shouldBe listOf(false)
        }

    @Test
    fun `with a last event id the missed events arrive replayed and the following ones live`() =
        runTest {
            record(1)
            record(2)
            record(3)
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 1)

            record(4)
            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(2L, 3L, 4L)
            subscription.replayed() shouldBe listOf(true, true, false)
        }

    @Test
    fun `catching up pages through more events than fit in one page`() =
        runTest {
            (1L..250L).forEach { record(it) }
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 0)

            passTime(2.seconds)

            subscription.sequences() shouldBe (1L..250L).toList()
        }

    @Test
    fun `each role receives only the events of its audience`() =
        runTest {
            val feed = newFeed()
            val display = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val lead = subscribe(feed, ParticipantRole.LEAD, lastEventId = null)
            val detective = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)

            record(1, InvestigationEventPayloadMother.stageSolutionRevealed(position = StagePosition.Last))
            record(2, InvestigationEventPayloadMother.stageUnlocked())
            passTime(2.seconds)

            display.sequences() shouldBe listOf(1L, 2L)
            lead.sequences() shouldBe listOf(1L, 2L)
            detective.sequences() shouldBe listOf(2L)
        }

    @Test
    fun `the accusation started event reaches the display only`() =
        runTest {
            val feed = newFeed()
            val display = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val lead = subscribe(feed, ParticipantRole.LEAD, lastEventId = null)
            val detective = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)

            record(1, InvestigationEventPayloadMother.accusationStarted())
            record(2, InvestigationEventPayloadMother.stageUnlocked())
            passTime(2.seconds)

            display.sequences() shouldBe listOf(1L, 2L)
            display.payloads().first() shouldBe InvestigationEventPayloadMother.accusationStarted()
            lead.sequences() shouldBe listOf(2L)
            detective.sequences() shouldBe listOf(2L)
        }

    @Test
    fun `a subscriber joining while others are connected gets no gap and no duplicate`() =
        runTest {
            val feed = newFeed()
            val first = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            record(1)
            record(2)
            record(3)
            passTime(2.seconds)

            val late = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 1)
            record(4)
            passTime(2.seconds)

            first.sequences() shouldBe listOf(1L, 2L, 3L, 4L)
            late.sequences() shouldBe listOf(2L, 3L, 4L)
        }

    @Test
    fun `an event committed but not yet polled when a subscriber joins is delivered once and as live`() =
        runTest {
            val feed = newFeed()
            subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            record(1)
            passTime(2.seconds)
            record(2)

            val late = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 0)
            passTime(2.seconds)

            late.sequences() shouldBe listOf(1L, 2L)
            late.replayed() shouldBe listOf(true, false)
        }

    @Test
    fun `many subscribers of one investigation share a single poll loop`() =
        runTest {
            val feed = newFeed()
            subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            passTime(5.seconds)
            val searchesWithOneSubscriber = searchesDuring(5.seconds)

            subscribe(feed, ParticipantRole.LEAD, lastEventId = null)
            subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            passTime(1.seconds)
            val searchesWithFourSubscribers = searchesDuring(5.seconds)

            searchesWithFourSubscribers shouldBe searchesWithOneSubscriber
        }

    @Test
    fun `when the last subscriber leaves the poll loop stops and the investigation is released`() =
        runTest {
            val feed = newFeed()
            val first = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val second = subscribe(feed, ParticipantRole.LEAD, lastEventId = null)
            passTime(2.seconds)
            feed.activeInvestigations() shouldBe 1

            first.job.cancelAndJoin()
            feed.activeInvestigations() shouldBe 1
            second.job.cancelAndJoin()

            feed.activeInvestigations() shouldBe 0
            searchesDuring(5.seconds) shouldBe 0
        }

    @Test
    fun `investigations are polled independently and released independently`() =
        runTest {
            val otherInvestigation = InvestigationIdMother.random()
            val feed = newFeed()
            val mine = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val other = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null, of = otherInvestigation)

            record(1)
            record(1, of = otherInvestigation)
            record(2, of = otherInvestigation)
            passTime(2.seconds)

            mine.sequences() shouldBe listOf(1L)
            other.sequences() shouldBe listOf(1L, 2L)
            feed.activeInvestigations() shouldBe 2
            other.job.cancelAndJoin()
            feed.activeInvestigations() shouldBe 1
        }

    @Test
    fun `a failed read is retried without skipping events`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            passTime(2.seconds)

            record(1)
            record(2)
            repository.shouldFailWith(IllegalStateException("database unavailable"))
            passTime(5.seconds)

            subscription.sequences() shouldBe listOf(1L, 2L)
        }

    @Test
    fun `an invalid investigation id fails the subscription and starts no poll loop`() =
        runTest {
            val feed = newFeed()

            assertFailsWith<InvalidInvestigationId> {
                feed.subscribe("not-an-investigation-id", seatedMemberId(), ParticipantRole.DISPLAY, null)
            }
            assertFailsWith<InvalidInvestigationId> {
                feed.subscribe("not-an-investigation-id", seatedMemberId(), ParticipantRole.DISPLAY, 3)
            }

            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `an invalid last event id fails the subscription and starts no poll loop`() =
        runTest {
            val feed = newFeed()

            assertFailsWith<InvalidSequenceNumber> {
                feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, -1)
            }

            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `a failing read while subscribing fails before any stream exists and starts no poll loop`() =
        runTest {
            val feed = newFeed()
            repository.shouldFailWith(IllegalStateException("database unavailable"))

            assertFailsWith<IllegalStateException> {
                feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            }

            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `an event recorded after subscribing but before the stream is collected is delivered once`() =
        runTest {
            val feed = newFeed()
            val events = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            record(1)
            val received = mutableListOf<FeedEvent>()
            backgroundScope.launch { events.toList(received) }

            passTime(3.seconds)

            received.map { it.event.sequence.value } shouldBe listOf(1L)
        }

    @Test
    fun `a slow subscriber does not hold back the others and still receives every event in order`() =
        runTest {
            val feed = newFeed()
            val fast = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val slowReceived = mutableListOf<Long>()
            val slowEvents = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            backgroundScope.launch {
                slowEvents.collect {
                    delay(1.seconds)
                    slowReceived += it.event.sequence.value
                }
            }
            runCurrent()

            (1L..400L).forEach { record(it) }
            passTime(3.seconds)

            fast.sequences() shouldBe (1L..400L).toList()

            passTime(500.seconds)

            slowReceived shouldBe (1L..400L).toList()
        }

    @Test
    fun `a subscriber too far behind is disconnected and resumes from the log without loss or repeats`() =
        runTest {
            val feed = newFeed()
            val received = mutableListOf<Long>()
            val slowEvents = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            val slowSubscriber =
                backgroundScope.launch {
                    slowEvents.collect {
                        delay(1.seconds)
                        received += it.event.sequence.value
                    }
                }
            runCurrent()

            (1L..1500L).forEach { record(it) }
            passTime(3.seconds)
            passTime(2000.seconds)

            slowSubscriber.isCompleted shouldBe true
            received.isNotEmpty() shouldBe true
            (received.size < 1500) shouldBe true
            val resumed = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = received.last())
            passTime(3.seconds)

            (received + resumed.sequences()) shouldBe (1L..1500L).toList()
        }

    @Test
    fun `a kicked subscriber that finishes after the others have left does not fail`() =
        runTest {
            val feed = newFeed()
            val slowEvents = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            val slow = backgroundScope.launch { slowEvents.collect { delay(1.seconds) } }
            val fast = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            runCurrent()

            (1L..1500L).forEach { record(it) }
            passTime(3.seconds)
            fast.job.cancelAndJoin()
            feed.activeInvestigations() shouldBe 0
            passTime(2000.seconds)

            slow.isCompleted shouldBe true
            slow.isCancelled shouldBe false
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `a hub whose subscribers were all disconnected stops polling at once`() =
        runTest {
            val feed = newFeed()
            val slowEvents = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            backgroundScope.launch { slowEvents.collect { delay(1.seconds) } }
            runCurrent()

            (1L..1500L).forEach { record(it) }
            passTime(3.seconds)

            feed.activeInvestigations() shouldBe 0
            searchesDuring(5.seconds) shouldBe 0
        }

    @Test
    fun `repeated poll failures disconnect the subscribers and release the investigation`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            repeat(10) { repository.shouldFailWith(IllegalStateException("database unavailable")) }

            passTime(60.seconds)

            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `fewer poll failures than the limit are survived`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            record(1)
            repeat(9) { repository.shouldFailWith(IllegalStateException("database unavailable")) }

            passTime(60.seconds)

            subscription.sequences() shouldBe listOf(1L)
            subscription.job.isActive shouldBe true
        }

    @Test
    fun `the stream of every role completes after the ended event and the events before it are delivered`() =
        runTest {
            val feed = newFeed()
            val subscriptions = ParticipantRole.entries.associateWith { subscribe(feed, it, lastEventId = null) }

            record(1)
            record(2, InvestigationEventPayloadMother.investigationEnded())
            passTime(2.seconds)

            subscriptions.values.forEach { subscription ->
                subscription.sequences() shouldBe listOf(1L, 2L)
                subscription.job.isCompleted shouldBe true
                subscription.job.isCancelled shouldBe false
            }
        }

    @Test
    fun `events recorded after the ended event are not delivered`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            record(1, InvestigationEventPayloadMother.investigationEnded())
            record(2)
            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(1L)
            subscription.job.isCompleted shouldBe true
        }

    @Test
    fun `the investigation is released once its streams completed after the ended event`() =
        runTest {
            val feed = newFeed()
            subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            feed.activeInvestigations() shouldBe 1

            record(1, InvestigationEventPayloadMother.investigationEnded())
            passTime(2.seconds)

            feed.activeInvestigations() shouldBe 0
            searchesDuring(5.seconds) shouldBe 0
        }

    @Test
    fun `the ended event of one investigation leaves the stream of another investigation open`() =
        runTest {
            val otherInvestigation = InvestigationIdMother.random()
            val feed = newFeed()
            val ended = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)
            val other = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null, of = otherInvestigation)

            record(1, InvestigationEventPayloadMother.investigationEnded())
            passTime(2.seconds)
            record(1, of = otherInvestigation)
            passTime(2.seconds)

            ended.job.isCompleted shouldBe true
            other.job.isActive shouldBe true
            other.sequences() shouldBe listOf(1L)
            feed.activeInvestigations() shouldBe 1
        }

    @Test
    fun `a replay stops at the ended event and the stream completes`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationEnded())
            record(3)
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = 0)

            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(1L, 2L)
            subscription.replayed() shouldBe listOf(true, true)
            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `subscribing after the ended event when no hub exists completes without emitting`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationEnded())
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            passTime(2.seconds)

            subscription.sequences() shouldBe emptyList()
            subscription.job.isCompleted shouldBe true
            subscription.job.isCancelled shouldBe false
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `subscribing after the ended event was published to a connected subscriber completes without emitting`() =
        runTest {
            val feed = newFeed()
            val slowEvents = feed.subscribe(investigationId.value.toString(), seatedMemberId(), ParticipantRole.DISPLAY, null)
            backgroundScope.launch { slowEvents.collect { delay(100.seconds) } }
            runCurrent()
            record(1)
            record(2, InvestigationEventPayloadMother.investigationEnded())
            passTime(2.seconds)
            feed.activeInvestigations() shouldBe 1

            val late = subscribe(feed, ParticipantRole.LEAD, lastEventId = null)
            passTime(2.seconds)

            late.sequences() shouldBe emptyList()
            late.job.isCompleted shouldBe true
            late.job.isCancelled shouldBe false
        }

    @Test
    fun `subscribing with the sequence of the ended event as last event id completes without emitting`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationEnded())
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 2)
            passTime(2.seconds)

            subscription.sequences() shouldBe emptyList()
            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `the stream of every role completes after the canceled event and the events before it are delivered`() =
        runTest {
            val feed = newFeed()
            val subscriptions = ParticipantRole.entries.associateWith { subscribe(feed, it, lastEventId = null) }

            record(1)
            record(2, InvestigationEventPayloadMother.investigationCanceled())
            passTime(2.seconds)

            subscriptions.values.forEach { subscription ->
                subscription.sequences() shouldBe listOf(1L, 2L)
                subscription.job.isCompleted shouldBe true
                subscription.job.isCancelled shouldBe false
            }
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `events recorded after the canceled event are not delivered`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            record(1, InvestigationEventPayloadMother.investigationCanceled())
            record(2)
            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(1L)
            subscription.job.isCompleted shouldBe true
        }

    @Test
    fun `a replay stops at the canceled event and the stream completes`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationCanceled())
            record(3)
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = 0)

            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(1L, 2L)
            subscription.replayed() shouldBe listOf(true, true)
            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `subscribing after the canceled event when no hub exists completes without emitting`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationCanceled())
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            passTime(2.seconds)

            subscription.sequences() shouldBe emptyList()
            subscription.job.isCompleted shouldBe true
            subscription.job.isCancelled shouldBe false
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `subscribing with the sequence of the canceled event as last event id completes without emitting`() =
        runTest {
            record(1)
            record(2, InvestigationEventPayloadMother.investigationCanceled())
            val feed = newFeed()

            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = 2)
            passTime(2.seconds)

            subscription.sequences() shouldBe emptyList()
            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `a failed accusation does not close the stream but the ended event after the last attempt does`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            record(1, InvestigationEventPayloadMother.accusationAttemptsExhausted())
            passTime(2.seconds)
            subscription.job.isActive shouldBe true
            record(2, InvestigationEventPayloadMother.investigationEnded())
            passTime(2.seconds)

            subscription.sequences() shouldBe listOf(1L, 2L)
            subscription.job.isCompleted shouldBe true
        }

    @Test
    fun `a late subscriber of an investigation that has not ended stays open`() =
        runTest {
            val otherInvestigation = InvestigationIdMother.random()
            record(1, InvestigationEventPayloadMother.investigationEnded())
            record(1, of = otherInvestigation)
            val feed = newFeed()

            val late = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null, of = otherInvestigation)
            record(2, of = otherInvestigation)
            passTime(2.seconds)

            late.job.isActive shouldBe true
            late.sequences() shouldBe listOf(2L)
        }

    @Test
    fun `a seated member keeps the stream open past several seat checks and still receives live events`() =
        runTest {
            val feed = newFeed()
            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)

            passTime(22.seconds)
            record(1)
            passTime(2.seconds)

            subscription.job.isActive shouldBe true
            subscription.sequences() shouldBe listOf(1L)
        }

    @Test
    fun `a removed member's stream completes within a seat check and the investigation is released`() =
        runTest {
            val feed = newFeed()
            val member = seat(ParticipantRole.DETECTIVE)
            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null, member = member)
            passTime(2.seconds)

            removeMember(member)
            passTime(6.seconds)

            subscription.job.isCompleted shouldBe true
            feed.activeInvestigations() shouldBe 0
        }

    @Test
    fun `removing one of two seats closes only that stream and the other keeps receiving events`() =
        runTest {
            val feed = newFeed()
            val removed = seat(ParticipantRole.DETECTIVE)
            val kept = seat(ParticipantRole.DETECTIVE)
            val closing = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null, member = removed)
            val staying = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null, member = kept)

            removeMember(removed)
            passTime(6.seconds)
            record(1)
            passTime(2.seconds)

            closing.job.isCompleted shouldBe true
            staying.job.isActive shouldBe true
            staying.sequences() shouldBe listOf(1L)
            feed.activeInvestigations() shouldBe 1
        }

    @Test
    fun `a member removed from another investigation does not affect this stream`() =
        runTest {
            val otherInvestigation = InvestigationIdMother.random()
            val feed = newFeed()
            val foreignMember = seat(ParticipantRole.DETECTIVE, of = otherInvestigation)
            val mine = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null)
            val foreign = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null, of = otherInvestigation, member = foreignMember)

            removeMember(foreignMember)
            passTime(6.seconds)
            record(1)
            passTime(2.seconds)

            foreign.job.isCompleted shouldBe true
            mine.job.isActive shouldBe true
            mine.sequences() shouldBe listOf(1L)
            feed.activeInvestigations() shouldBe 1
        }

    @Test
    fun `a display replaced by a new display closes the old stream only`() =
        runTest {
            val feed = newFeed()
            val oldDisplay = seat(ParticipantRole.DISPLAY)
            val old = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null, member = oldDisplay)
            removeMember(oldDisplay)
            val replacement = subscribe(feed, ParticipantRole.DISPLAY, lastEventId = null)

            passTime(6.seconds)
            record(1)
            passTime(2.seconds)

            old.job.isCompleted shouldBe true
            replacement.job.isActive shouldBe true
            replacement.sequences() shouldBe listOf(1L)
        }

    @Test
    fun `a failing seat read is retried like a failing poll and does not close a healthy stream`() =
        runTest {
            val feed = newFeed()
            val member = seat(ParticipantRole.DETECTIVE)
            val subscription = subscribe(feed, ParticipantRole.DETECTIVE, lastEventId = null, member = member)
            passTime(4.seconds)

            members.shouldFailWith(IllegalStateException("database unavailable"))
            passTime(3.seconds)
            record(1)
            passTime(2.seconds)

            subscription.job.isActive shouldBe true
            subscription.sequences() shouldBe listOf(1L)

            removeMember(member)
            passTime(6.seconds)

            subscription.job.isCompleted shouldBe true
        }

    private suspend fun removeMember(member: Member) {
        members.delete(DeleteMemberCriteria.ById(member.id))
    }

    private fun TestScope.newFeed() =
        InvestigationEventFeed(
            SearchInvestigationEventsQueryHandler(repository),
            FindLatestSequenceQueryHandler(repository),
            PromoteDueDelayedEventsCommandHandler(delayedEvents, repository, investigations, allocator, FakeIdGenerator(), virtualClock(), transactions, ReceivePhoneEntryCommandHandler(phones, virtualClock())),
            SearchSeatsQueryHandler(members),
            backgroundScope,
            timeSource = testTimeSource,
        )

    private fun TestScope.virtualClock(): Clock =
        object : Clock {
            override fun now(): OffsetDateTime = start.plusNanos(testScheduler.currentTime * NANOS_PER_MILLI)
        }

    private fun announced(event: DelayedEvent): InvestigationEventPayload =
        PhoneMessageReceived((event.payload as EventContent.PhoneMessage).phoneEventId)

    private fun delayed(visibleAt: OffsetDateTime): DelayedEvent =
        DelayedEventMother
            .random(
                investigationId = investigationId,
                ownerId = owner,
                payload = EventContentMother.phoneMessage(),
                visibleAt = visibleAt,
            ).also { delayedEvents.elements[it.id] = it }

    private fun latestAfterNone() =
        SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequenceMother.none(), PageSizeMother.of(10))

    private suspend fun record(
        sequence: Long,
        payload: InvestigationEventPayload = InvestigationEventPayloadMother.stageUnlocked(),
        of: InvestigationId = investigationId,
    ) {
        repository.save(InvestigationEventMother.of(payload, of, SequenceNumberMother.of(sequence)))
    }

    private suspend fun seat(
        role: ParticipantRole,
        of: InvestigationId = investigationId,
    ): Member {
        val member =
            when (role) {
                ParticipantRole.DISPLAY -> MemberMother.display(investigationId = of)
                ParticipantRole.LEAD -> MemberMother.lead(investigationId = of)
                ParticipantRole.DETECTIVE -> MemberMother.detective(investigationId = of)
            }
        members.save(member)
        return member
    }

    private suspend fun seatedMemberId(): String = seat(ParticipantRole.DISPLAY).id.value.toString()

    private fun TestScope.subscribe(
        feed: InvestigationEventFeed,
        role: ParticipantRole,
        lastEventId: Long?,
        of: InvestigationId = investigationId,
        member: Member? = null,
    ): Subscription {
        val received = mutableListOf<FeedEvent>()
        val memberId = (member ?: runBlocking { seat(role, of) }).id.value.toString()
        val job = backgroundScope.launch { feed.subscribe(of.value.toString(), memberId, role, lastEventId).toList(received) }
        runCurrent()
        return Subscription(job, received)
    }

    private fun TestScope.passTime(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    private fun TestScope.searchesDuring(duration: Duration): Int {
        val before = repository.searchesSoFar()
        passTime(duration)
        return repository.searchesSoFar() - before
    }

    private class Subscription(
        val job: Job,
        private val received: List<FeedEvent>,
    ) {
        fun sequences(): List<Long> = received.map { it.event.sequence.value }

        fun replayed(): List<Boolean> = received.map { it is FeedEvent.Replayed }

        fun payloads(): List<InvestigationEventPayload> = received.map { it.event.payload }
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
