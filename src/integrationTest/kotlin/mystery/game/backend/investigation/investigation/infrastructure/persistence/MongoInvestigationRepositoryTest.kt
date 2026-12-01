package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.investigation.domain.ExistsInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationIdMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoInvestigationRepository::class)
class MongoInvestigationRepositoryTest(
    @Autowired private val repository: InvestigationRepository,
    @Autowired private val jpaRepository: JpaInvestigationRepository,
) {
    @BeforeEach
    fun setUp() {
        if (!indexesReady) {
            runTest { awaitIndexes() }
            indexesReady = true
        }
    }

    @Test
    fun `save then find round-trips an ongoing investigation`() = runTest {
        assertActiveRoundTrip(InvestigationMother.ongoing(progress = progressWithHints(2)))
    }

    @Test
    fun `save then find round-trips a paused investigation`() = runTest {
        assertActiveRoundTrip(InvestigationMother.paused(progress = progressWithHints(1)))
    }

    @Test
    fun `a canceled investigation is stored and restored unchanged`() = runTest {
        assertInactiveRoundTrip(InvestigationMother.canceled(progress = progressWithHints(3)))
    }

    @Test
    fun `a finished investigation is stored and restored unchanged`() = runTest {
        assertInactiveRoundTrip(InvestigationMother.finished(progress = progressWithHints(4)))
    }

    @Test
    fun `saving the same id twice replaces the stored investigation`() = runTest {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()
        val first = InvestigationMother.ongoing(id = id, caseId = caseId, userId = userId, displayCode = displayCode)
        val second =
            InvestigationMother.finished(
                id = id,
                caseId = caseId,
                userId = userId,
                displayCode = displayCode,
                progress = progressWithHints(2),
            )

        repository.save(first)
        repository.save(second)

        assertEquals(second, stored(second).toDomain())
        assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `exists is true for the display code of a stored investigation`() = runTest {
        val displayCode = DisplayCodeMother.random()
        repository.save(InvestigationMother.ongoing(displayCode = displayCode))

        assertTrue(repository.exists(ExistsInvestigationCriteria.ByDisplayCode(displayCode)))
    }

    @Test
    fun `exists is true for the display code of a finished or canceled investigation`() = runTest {
        val finishedCode = DisplayCodeMother.random()
        val canceledCode = DisplayCodeMother.random()
        repository.save(InvestigationMother.finished(displayCode = finishedCode))
        repository.save(InvestigationMother.canceled(displayCode = canceledCode))

        assertTrue(repository.exists(ExistsInvestigationCriteria.ByDisplayCode(finishedCode)))
        assertTrue(repository.exists(ExistsInvestigationCriteria.ByDisplayCode(canceledCode)))
    }

    @Test
    fun `exists is false for an unknown display code and other investigations do not match`() = runTest {
        repository.save(InvestigationMother.ongoing(displayCode = DisplayCodeMother.of("00000001")))
        repository.save(InvestigationMother.finished(displayCode = DisplayCodeMother.of("00000002")))

        assertFalse(repository.exists(ExistsInvestigationCriteria.ByDisplayCode(DisplayCodeMother.of("00000003"))))
    }

    @Test
    fun `find active by user and case returns an ongoing investigation`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        val expected = InvestigationMother.ongoing(userId = userId, caseId = caseId)
        repository.save(expected)

        assertEquals(expected, repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `find active by user and case returns a paused investigation`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        val expected = InvestigationMother.paused(userId = userId, caseId = caseId)
        repository.save(expected)

        assertEquals(expected, repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `find active by user and case ignores finished and canceled investigations`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.finished(userId = userId, caseId = caseId))
        repository.save(InvestigationMother.canceled(userId = userId, caseId = caseId))

        assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `find active by user and case ignores other users and other cases`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.ongoing(userId = userId, caseId = CaseIdMother.random()))
        repository.save(InvestigationMother.ongoing(userId = UserIdMother.random(), caseId = caseId))

        assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `replacing an active investigation by its canceled version removes the active key`() = runTest {
        val id = InvestigationIdMother.random()
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        val displayCode = DisplayCodeMother.random()
        repository.save(
            InvestigationMother.ongoing(id = id, userId = userId, caseId = caseId, displayCode = displayCode),
        )
        val canceled =
            InvestigationMother.canceled(id = id, userId = userId, caseId = caseId, displayCode = displayCode)

        repository.save(canceled)

        assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
        assertNull(stored(canceled).activeKey)
    }

    @Test
    fun `an active investigation is stored with its display code and active key`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        val paused = InvestigationMother.paused()
        repository.save(ongoing)
        repository.save(paused)

        listOf(ongoing, paused).forEach {
            val document = stored(it)
            assertEquals(it.id.value.toString(), document.id)
            assertEquals(it.caseId.value.toString(), document.caseId)
            assertEquals(it.userId.value.toString(), document.userId)
            assertEquals(it.displayCode.value, document.displayCode)
            assertEquals("${it.userId.value}:${it.caseId.value}", document.activeKey)
        }
    }

    @Test
    fun `a finished or canceled investigation is stored without an active key`() = runTest {
        val finished = InvestigationMother.finished()
        val canceled = InvestigationMother.canceled()
        repository.save(finished)
        repository.save(canceled)

        listOf(finished, canceled).forEach {
            val document = stored(it)
            assertEquals(it.displayCode.value, document.displayCode)
            assertNull(document.activeKey, "activeKey for ${it.status}")
        }
    }

    @Test
    fun `a finished investigation is stored with its start and finish dates`() = runTest {
        val investigation = InvestigationMother.finished(progress = progressWithHints(3))
        repository.save(investigation)

        val document = stored(investigation)
        val finishedAt = (investigation.status as InvestigationStatus.Finished).at.toInstant()

        assertEquals("FINISHED", document.status)
        assertEquals(investigation.startedAt.toInstant(), document.startedAt)
        assertEquals(finishedAt, document.statusAt)
        assertEquals(finishedAt, document.finishedAt)
        assertNull(document.canceledAt)
        assertEquals(investigation.progress.currentStage.value, document.progress.stage)
        assertEquals(3, document.progress.hintsUsed)
    }

    @Test
    fun `an ongoing paused or canceled investigation is stored without finishedAt`() = runTest {
        val investigations =
            listOf(InvestigationMother.ongoing(), InvestigationMother.paused(), InvestigationMother.canceled())
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertNull(stored(it).finishedAt, "finishedAt for ${it.status}") }
    }

    @Test
    fun `non-canceled investigations are stored without canceledAt`() = runTest {
        val investigations =
            listOf(InvestigationMother.ongoing(), InvestigationMother.paused(), InvestigationMother.finished())
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertNull(stored(it).canceledAt, "canceledAt for ${it.status}") }
    }

    @Test
    fun `a canceled investigation is stored with its cancel date`() = runTest {
        val investigation = InvestigationMother.canceled()
        repository.save(investigation)

        val document = stored(investigation)
        val canceledAt = (investigation.status as InvestigationStatus.Canceled).at.toInstant()

        assertEquals("CANCELED", document.status)
        assertEquals(canceledAt, document.statusAt)
        assertEquals(canceledAt, document.canceledAt)
        assertNull(document.finishedAt)
    }

    @Test
    fun `find fails with IllegalStateException when the stored status is unknown`() = runTest {
        val investigation = InvestigationMother.ongoing()
        jpaRepository.save(investigation.toDocument().copy(status = "ARCHIVED"))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when the stored hintsUsed is negative`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(hintsUsed = -1)))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when the stored display code is invalid`() = runTest {
        val investigation = InvestigationMother.ongoing()
        jpaRepository.save(investigation.toDocument().copy(displayCode = "abc"))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `a second active investigation for the same user and case fails with a driver exception`() =
        runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.ongoing(userId = userId, caseId = caseId))

        assertFailsWith<DuplicateKeyException> {
            repository.save(InvestigationMother.paused(userId = userId, caseId = caseId))
        }
    }

    @Test
    fun `finished and canceled investigations of the same user and case never block each other`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        val inactive =
            listOf(
                InvestigationMother.finished(userId = userId, caseId = caseId),
                InvestigationMother.canceled(userId = userId, caseId = caseId),
                InvestigationMother.finished(userId = userId, caseId = caseId),
            )

        inactive.forEach { repository.save(it) }

        inactive.forEach { assertEquals(it, stored(it).toDomain()) }
    }

    @Test
    fun `a new active investigation can be stored after finished or canceled ones`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.finished(userId = userId, caseId = caseId))
        repository.save(InvestigationMother.canceled(userId = userId, caseId = caseId))
        val active = InvestigationMother.ongoing(userId = userId, caseId = caseId)

        repository.save(active)

        assertEquals(active, repository.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
    }

    @Test
    fun `active investigations of different cases or different users coexist`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        val investigations =
            listOf(
                InvestigationMother.ongoing(userId = userId, caseId = caseId),
                InvestigationMother.ongoing(userId = userId, caseId = CaseIdMother.random()),
                InvestigationMother.ongoing(userId = UserIdMother.random(), caseId = caseId),
            )

        investigations.forEach { repository.save(it) }

        investigations.forEach {
            assertEquals(it, repository.find(FindInvestigationCriteria.ActiveByUserAndCase(it.userId, it.caseId)))
        }
    }

    @Test
    fun `two investigations with the same display code fail with a driver exception`() = runTest {
        val displayCode = DisplayCodeMother.random()
        repository.save(InvestigationMother.finished(displayCode = displayCode))

        assertFailsWith<DuplicateKeyException> {
            repository.save(InvestigationMother.finished(displayCode = displayCode))
        }
    }

    private suspend fun assertActiveRoundTrip(investigation: Investigation) {
        repository.save(investigation)

        assertEquals(
            investigation,
            repository.find(FindInvestigationCriteria.ActiveByUserAndCase(investigation.userId, investigation.caseId)),
        )
    }

    private suspend fun assertInactiveRoundTrip(investigation: Investigation) {
        repository.save(investigation)

        assertEquals(investigation, stored(investigation).toDomain())
    }

    private fun activeOf(investigation: Investigation) =
        FindInvestigationCriteria.ActiveByUserAndCase(investigation.userId, investigation.caseId)

    private suspend fun stored(investigation: Investigation): JpaInvestigation =
        assertNotNull(
            jpaRepository.findById(investigation.id.value.toString()),
            "nothing stored for ${investigation.id}",
        )

    private fun progressWithHints(hints: Int): Progress =
        ProgressMother.random().copy(hintsUsed = HintCountMother.of(hints))

    private suspend fun awaitIndexes() {
        withContext(Dispatchers.Default) {
            withTimeout(INDEX_TIMEOUT_MS) {
                while (!rejectsDuplicateDisplayCode() || !rejectsSecondActiveInvestigation()) delay(POLL_MS)
            }
        }
    }

    private suspend fun rejectsDuplicateDisplayCode(): Boolean {
        val displayCode = DisplayCodeMother.random()
        repository.save(InvestigationMother.finished(displayCode = displayCode))
        return isRejected { repository.save(InvestigationMother.finished(displayCode = displayCode)) }
    }

    private suspend fun rejectsSecondActiveInvestigation(): Boolean {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.ongoing(userId = userId, caseId = caseId))
        return isRejected { repository.save(InvestigationMother.ongoing(userId = userId, caseId = caseId)) }
    }

    private suspend fun isRejected(save: suspend () -> Unit): Boolean =
        try {
            save()
            false
        } catch (_: DuplicateKeyException) {
            true
        }

    private companion object {
        const val INDEX_TIMEOUT_MS = 10_000L
        const val POLL_MS = 100L

        @Volatile
        var indexesReady = false
    }
}
