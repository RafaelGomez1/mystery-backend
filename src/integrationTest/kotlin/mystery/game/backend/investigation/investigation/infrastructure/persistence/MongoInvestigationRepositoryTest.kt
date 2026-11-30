package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.investigation.domain.port.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.port.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.port.SearchInvestigationsCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationIdMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.mother.UserIdMother
import org.bson.Document
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.index.Index
import org.springframework.data.mongodb.core.index.IndexInfo
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoInvestigationRepository::class)
class MongoInvestigationRepositoryTest(
    @Autowired private val repository: InvestigationRepository,
    @Autowired private val jpaRepository: JpaInvestigationRepository,
    @Autowired private val template: ReactiveMongoTemplate,
) {
    @BeforeEach
    fun setUp() {
        runTest { jpaRepository.deleteAll() }
    }

    // --- round trips through the port ---

    @Test
    fun `save then find round-trips an ongoing investigation`() = runTest {
        assertRoundTrip(InvestigationMother.ongoing(progress = progressWithHints(2)))
    }

    @Test
    fun `save then find round-trips a paused investigation`() = runTest {
        assertRoundTrip(InvestigationMother.paused(progress = progressWithHints(1)))
    }

    @Test
    fun `save then find round-trips a canceled investigation`() = runTest {
        assertRoundTrip(InvestigationMother.canceled(progress = progressWithHints(3)))
    }

    @Test
    fun `save then find round-trips a finished investigation`() = runTest {
        assertRoundTrip(InvestigationMother.finished(progress = progressWithHints(4)))
    }

    @Test
    fun `saving the same id twice replaces the stored investigation`() = runTest {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val first = InvestigationMother.ongoing(id = id, caseId = caseId, userId = userId)
        val second = InvestigationMother.finished(id = id, caseId = caseId, userId = userId, progress = progressWithHints(2))

        repository.save(first)
        repository.save(second)

        assertEquals(second, repository.find(FindInvestigationCriteria.ById(id)))
        assertEquals(1, jpaRepository.count())
    }

    @Test
    fun `find returns null for an unknown id`() = runTest {
        repository.save(InvestigationMother.random())

        assertNull(repository.find(FindInvestigationCriteria.ById(InvestigationIdMother.random())))
    }

    @Test
    fun `search by case returns only the investigations of that case`() = runTest {
        val caseId = CaseIdMother.random()
        val inCaseA = InvestigationMother.random(caseId = caseId)
        val inCaseB = InvestigationMother.paused(caseId = caseId)
        val otherCase = InvestigationMother.random(caseId = CaseIdMother.random())
        listOf(inCaseA, inCaseB, otherCase).forEach { repository.save(it) }

        val found = repository.search(SearchInvestigationsCriteria.ByCase(caseId))

        assertEquals(2, found.size)
        assertEquals(setOf(inCaseA, inCaseB), found.toSet())
    }

    @Test
    fun `search by user returns only the investigations of that user`() = runTest {
        val userId = UserIdMother.random()
        val ofUserA = InvestigationMother.random(userId = userId)
        val ofUserB = InvestigationMother.finished(userId = userId)
        val otherUser = InvestigationMother.random(userId = UserIdMother.random())
        listOf(ofUserA, ofUserB, otherUser).forEach { repository.save(it) }

        val found = repository.search(SearchInvestigationsCriteria.ByUser(userId))

        assertEquals(2, found.size)
        assertEquals(setOf(ofUserA, ofUserB), found.toSet())
    }

    @Test
    fun `search returns an empty list when nothing matches`() = runTest {
        repository.save(InvestigationMother.random())

        assertEquals(emptyList(), repository.search(SearchInvestigationsCriteria.ByCase(CaseIdMother.random())))
        assertEquals(emptyList(), repository.search(SearchInvestigationsCriteria.ByUser(UserIdMother.random())))
    }

    // --- raw document shape ---

    @Test
    fun `a finished investigation is stored with its start and finish dates`() = runTest {
        val investigation = InvestigationMother.finished(progress = progressWithHints(3))
        repository.save(investigation)

        val raw = rawDocument(investigation)
        val finishedAt = (investigation.status as InvestigationStatus.Finished).at.toInstant()

        assertEquals(investigation.id.value.toString(), raw["_id"])
        assertEquals(investigation.caseId.value.toString(), raw["caseId"])
        assertEquals(investigation.userId.value.toString(), raw["userId"])
        assertEquals("FINISHED", raw["status"])
        assertEquals(investigation.startedAt.toInstant(), raw.getDate("startedAt").toInstant())
        assertEquals(finishedAt, raw.getDate("statusAt").toInstant())
        assertEquals(finishedAt, raw.getDate("finishedAt").toInstant())
        assertFalse(raw.containsKey("canceledAt"))
        val progress = assertNotNull(raw.get("progress", Document::class.java))
        assertEquals(investigation.progress.currentStage.value, progress["stage"])
        assertIs<Int>(progress["hintsUsed"])
        assertEquals(3, progress["hintsUsed"])
    }

    @Test
    fun `an ongoing paused or canceled investigation is stored without finishedAt`() = runTest {
        val investigations = listOf(InvestigationMother.ongoing(), InvestigationMother.paused(), InvestigationMother.canceled())
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertFalse(rawDocument(it).containsKey("finishedAt"), "finishedAt for ${it.status}") }
    }

    @Test
    fun `non-canceled investigations are stored without canceledAt`() = runTest {
        val investigations = listOf(InvestigationMother.ongoing(), InvestigationMother.paused(), InvestigationMother.finished())
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertFalse(rawDocument(it).containsKey("canceledAt"), "canceledAt for ${it.status}") }
    }

    @Test
    fun `a canceled investigation is stored with its cancel date`() = runTest {
        val investigation = InvestigationMother.canceled()
        repository.save(investigation)

        val raw = rawDocument(investigation)
        val canceledAt = (investigation.status as InvestigationStatus.Canceled).at.toInstant()

        assertEquals("CANCELED", raw["status"])
        assertEquals(canceledAt, raw.getDate("statusAt").toInstant())
        assertEquals(canceledAt, raw.getDate("canceledAt").toInstant())
        assertTrue(raw.containsKey("startedAt"))
    }

    // --- corrupt data ---

    @Test
    fun `find fails with IllegalStateException when the stored status is unknown`() = runTest {
        val investigation = InvestigationMother.random()
        jpaRepository.save(investigation.toDocument().copy(status = "ARCHIVED"))

        assertFailsWith<IllegalStateException> { repository.find(FindInvestigationCriteria.ById(investigation.id)) }
    }

    @Test
    fun `find fails with IllegalStateException when the stored hintsUsed is negative`() = runTest {
        val investigation = InvestigationMother.random()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(hintsUsed = -1)))

        assertFailsWith<IllegalStateException> { repository.find(FindInvestigationCriteria.ById(investigation.id)) }
    }

    @Test
    fun `search fails with IllegalStateException when one stored document is corrupt`() = runTest {
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.random(caseId = caseId))
        jpaRepository.save(InvestigationMother.random(caseId = caseId).toDocument().copy(status = "ARCHIVED"))

        assertFailsWith<IllegalStateException> { repository.search(SearchInvestigationsCriteria.ByCase(caseId)) }
    }

    // --- driver failures ---

    @Test
    fun `a driver failure surfaces unchanged and not as a domain exception`() = runTest {
        // No mocking: provoke a real DuplicateKeyException with a temporary unique index on startedAt.
        val indexOps = template.indexOps(JpaInvestigation::class.java)
        val indexName = "test_unique_startedAt"
        indexOps.createIndex(Index().on("startedAt", Sort.Direction.ASC).unique().named(indexName)).awaitSingle()
        try {
            val startedAt = InvestigationMother.random().startedAt
            repository.save(InvestigationMother.ongoing(startedAt = startedAt))

            assertFailsWith<DuplicateKeyException> {
                repository.save(InvestigationMother.ongoing(startedAt = startedAt))
            }
        } finally {
            indexOps.dropIndex(indexName).awaitSingleOrNull()
        }
    }

    // --- indexes ---

    @Test
    fun `caseId and userId are indexed without a unique constraint`() = runTest {
        val caseIdIndex = awaitIndexOn("caseId")
        val userIdIndex = awaitIndexOn("userId")

        assertFalse(caseIdIndex.isUnique)
        assertFalse(userIdIndex.isUnique)
    }

    // --- helpers ---

    private suspend fun assertRoundTrip(investigation: Investigation) {
        repository.save(investigation)

        assertEquals(investigation, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    private fun progressWithHints(hints: Int): Progress = ProgressMother.random().copy(hintsUsed = HintCountMother.of(hints))

    private suspend fun rawDocument(investigation: Investigation): Document =
        assertNotNull(
            template.findById(investigation.id.value.toString(), Document::class.java, "investigations").awaitSingleOrNull(),
            "no raw document for ${investigation.id}",
        )

    // Index creation at startup is asynchronous in the reactive stack: poll (real time) until the index appears.
    private suspend fun awaitIndexOn(field: String): IndexInfo =
        withContext(Dispatchers.Default) {
            withTimeout(INDEX_TIMEOUT_MS) {
                var found: IndexInfo? = null
                while (found == null) {
                    val indexes = template.indexOps(JpaInvestigation::class.java).getIndexInfo().collectList().awaitSingle()
                    found = indexes.firstOrNull { index -> index.indexFields.map { it.key } == listOf(field) }
                    if (found == null) delay(POLL_MS)
                }
                found
            }
        }

    private companion object {
        const val INDEX_TIMEOUT_MS = 10_000L
        const val POLL_MS = 100L
    }
}
