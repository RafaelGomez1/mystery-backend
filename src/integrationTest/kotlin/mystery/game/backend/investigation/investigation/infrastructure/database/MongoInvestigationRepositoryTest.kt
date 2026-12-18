package mystery.game.backend.investigation.investigation.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.ExistsInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.mother.AccusationPhaseMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.RevealedHintMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DuplicateKeyException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MongoInvestigationRepositoryTest(
    @Autowired private val repository: InvestigationRepository,
    @Autowired private val jpaRepository: JpaInvestigationRepository,
) : AbstractMongoAdapterTest() {
    @Test
    fun `save then find round-trips an ongoing investigation`() = runTest {
        assertActiveRoundTrip(InvestigationMother.ongoing(progress = progressWithHints(2)))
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
    fun `an ongoing investigation that becomes finished is restored as finished and leaves the active lookups`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        repository.save(ongoing)
        val finished =
            InvestigationMother.finished(
                id = ongoing.id,
                caseId = ongoing.caseId,
                userId = ongoing.userId,
                displayCode = ongoing.displayCode,
                startedAt = ongoing.startedAt,
                progress = ongoing.progress,
            )

        repository.save(finished)

        assertEquals(finished, repository.find(FindInvestigationCriteria.ById(ongoing.id)))
        assertNull(repository.find(activeOf(ongoing)))
        assertNull(repository.find(FindInvestigationCriteria.ActiveByDisplayCode(ongoing.displayCode)))
    }

    @Test
    fun `an ongoing investigation that becomes canceled is restored as canceled with its cancel date and no active key`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        repository.save(ongoing)
        val canceled =
            InvestigationMother.canceled(
                id = ongoing.id,
                caseId = ongoing.caseId,
                userId = ongoing.userId,
                displayCode = ongoing.displayCode,
                startedAt = ongoing.startedAt,
                progress = ongoing.progress,
            )

        repository.save(canceled)

        assertEquals(canceled, repository.find(FindInvestigationCriteria.ById(ongoing.id)))
        assertNull(repository.find(activeOf(ongoing)))
        val document = stored(canceled)
        assertEquals((canceled.status as InvestigationStatus.Canceled).at.toInstant(), document.canceledAt)
        assertNull(document.activeKey)
    }

    @Test
    fun `the numbered hints of the current stage round-trip through the store`() = runTest {
        val stageHints = StageHintsMother.consecutive(3)
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(stageHints = stageHints))

        repository.save(investigation)

        assertEquals(stageHints, repository.find(FindInvestigationCriteria.ById(investigation.id))!!.progress.stageHints)
        assertEquals(investigation, repository.find(activeOf(investigation)))
    }

    @Test
    fun `an investigation whose stage has no hints round-trips with an empty hint list`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(stageHints = StageHintsMother.none()))

        repository.save(investigation)

        assertEquals(investigation, repository.find(activeOf(investigation)))
        assertEquals(emptyList(), stored(investigation).progress.stageHints)
    }

    @Test
    fun `the hints of the current stage are stored with number, id and text`() = runTest {
        val stageHints = StageHintsMother.consecutive(2)
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(stageHints = stageHints))
        repository.save(investigation)

        assertEquals(
            stageHints.hints.map { JpaStageHint(it.number.value, it.id.value.toString(), it.text.value) },
            stored(investigation).progress.stageHints,
        )
    }

    @Test
    fun `unlocking a stage replaces the stored hints with those of the new stage`() = runTest {
        val original = InvestigationMother.ongoing(progress = ProgressMother.random(stageHints = StageHintsMother.consecutive(2)))
        repository.save(original)
        val nextHints = StageHintsMother.consecutive(3)
        val unlocked =
            InvestigationMother.ongoing(
                id = original.id,
                caseId = original.caseId,
                userId = original.userId,
                displayCode = original.displayCode,
                startedAt = original.startedAt,
                since = (original.status as InvestigationStatus.Ongoing).since,
                progress = original.progress.copy(currentStage = StageIdMother.random(), stageHints = nextHints),
            )

        repository.save(unlocked)

        assertEquals(nextHints, repository.find(activeOf(original))!!.progress.stageHints)
    }

    @Test
    fun `find fails with IllegalStateException when the stored hints repeat a number`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        val hint = JpaStageHint(1, HintIdMother.random().value.toString(), "A hint")
        val other = JpaStageHint(1, HintIdMother.random().value.toString(), "Another hint")
        jpaRepository.save(document.copy(progress = document.progress.copy(stageHints = listOf(hint, other))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when the stored hint numbers are not consecutive`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        val first = JpaStageHint(1, HintIdMother.random().value.toString(), "A hint")
        val third = JpaStageHint(3, HintIdMother.random().value.toString(), "Another hint")
        jpaRepository.save(document.copy(progress = document.progress.copy(stageHints = listOf(first, third))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when a stored hint number is below one`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        val hint = JpaStageHint(0, HintIdMother.random().value.toString(), "A hint")
        jpaRepository.save(document.copy(progress = document.progress.copy(stageHints = listOf(hint))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when a stored hint id is not a uuid`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(
            document.copy(progress = document.progress.copy(stageHints = listOf(JpaStageHint(1, "not-a-uuid", "A hint")))),
        )

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `revealed hints round-trip through the store`() = runTest {
        val stage = StageIdMother.random()
        val revealed = setOf(RevealedHintMother.random(stage), RevealedHintMother.random(stage), RevealedHintMother.random())
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(currentStage = stage, revealedHints = revealed))

        repository.save(investigation)

        assertEquals(revealed, repository.find(FindInvestigationCriteria.ById(investigation.id))!!.progress.revealedHints)
        assertEquals(investigation, repository.find(activeOf(investigation)))
    }

    @Test
    fun `a revealed hint added to a stored investigation replaces the stored one`() = runTest {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()
        val stage = StageIdMother.random()
        val hint = RevealedHintMother.random(stage)
        val original = InvestigationMother.ongoing(id, caseId, userId, displayCode, progress = ProgressMother.random(stage))
        val revealed = InvestigationMother.ongoing(
            id,
            caseId,
            userId,
            displayCode,
            startedAt = original.startedAt,
            since = (original.status as InvestigationStatus.Ongoing).since,
            progress = ProgressMother.random(currentStage = stage, hintsUsed = original.progress.hintsUsed, revealedHints = setOf(hint)),
        )
        repository.save(original)

        repository.save(revealed)

        assertEquals(setOf(hint), repository.find(activeOf(original))!!.progress.revealedHints)
    }

    @Test
    fun `revealed hints are stored as stage and hint ids`() = runTest {
        val hint = RevealedHintMother.random()
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(revealedHints = setOf(hint)))
        repository.save(investigation)

        assertEquals(
            listOf(JpaRevealedHint(hint.stage.value, hint.hint.value.toString())),
            stored(investigation).progress.revealedHints,
        )
    }

    @Test
    fun `find fails with IllegalStateException when a stored revealed hint is not a uuid`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(
            document.copy(progress = document.progress.copy(revealedHints = listOf(JpaRevealedHint("stage-1", "not-a-uuid")))),
        )

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `revealed solutions round-trip through the store`() = runTest {
        val revealed = setOf(StageIdMother.random(), StageIdMother.random())
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(revealedSolutions = revealed))

        repository.save(investigation)

        assertEquals(revealed, repository.find(FindInvestigationCriteria.ById(investigation.id))!!.progress.revealedSolutions)
        assertEquals(investigation, repository.find(activeOf(investigation)))
    }

    @Test
    fun `revealed solutions are stored as stage ids`() = runTest {
        val stage = StageIdMother.random()
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(revealedSolutions = setOf(stage)))
        repository.save(investigation)

        assertEquals(listOf(stage.value), stored(investigation).progress.revealedSolutions)
    }

    @Test
    fun `an investigation without revealed solutions is stored with an empty list`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(revealedSolutions = emptySet()))
        repository.save(investigation)

        assertEquals(emptyList(), stored(investigation).progress.revealedSolutions)
    }

    @Test
    fun `a stage unlocked on a stored investigation replaces the stored progress`() = runTest {
        val first = StageIdMother.random()
        val second = StageIdMother.random()
        val original =
            InvestigationMother.ongoing(progress = ProgressMother.random(currentStage = first, revealedSolutions = setOf(first)))
        repository.save(original)
        val unlocked =
            InvestigationMother.ongoing(
                id = original.id,
                caseId = original.caseId,
                userId = original.userId,
                displayCode = original.displayCode,
                startedAt = original.startedAt,
                since = (original.status as InvestigationStatus.Ongoing).since,
                progress = original.progress.copy(currentStage = second),
            )

        repository.save(unlocked)

        val found = repository.find(FindInvestigationCriteria.ById(original.id))!!
        assertEquals(second, found.progress.currentStage)
        assertEquals(setOf(first), found.progress.revealedSolutions)
    }

    @Test
    fun `find fails with IllegalStateException when a stored revealed solution stage is invalid`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(revealedSolutions = listOf(" "))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `an intro that is not started round-trips through the store`() = runTest {
        assertIntroRoundTrip(IntroPhaseMother.notStarted())
    }

    @Test
    fun `a started intro round-trips through the store`() = runTest {
        assertIntroRoundTrip(IntroPhaseMother.started())
    }

    @Test
    fun `a finished intro round-trips through the store`() = runTest {
        assertIntroRoundTrip(IntroPhaseMother.finished())
    }

    @Test
    fun `the intro phase is stored with its name and date`() = runTest {
        val started = IntroPhase.Started(InvestigationMother.randomStartedAt())
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(intro = started))
        repository.save(investigation)

        assertEquals(JpaIntro("STARTED", started.at.toInstant()), stored(investigation).progress.intro)
    }

    @Test
    fun `an intro that is not started is stored without a date`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(intro = IntroPhaseMother.notStarted()))
        repository.save(investigation)

        assertEquals(JpaIntro("NOT_STARTED", null), stored(investigation).progress.intro)
    }

    @Test
    fun `starting the intro on a stored investigation replaces the stored phase`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(intro = IntroPhaseMother.notStarted()))
        repository.save(investigation)
        val started =
            InvestigationMother.ongoing(
                id = investigation.id,
                caseId = investigation.caseId,
                userId = investigation.userId,
                displayCode = investigation.displayCode,
                progress = ProgressMother.random(intro = IntroPhaseMother.started()),
            )

        repository.save(started)

        assertEquals(started, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    @Test
    fun `find fails with IllegalStateException when the stored intro phase is unknown`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(intro = JpaIntro("PAUSED", null))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `find fails with IllegalStateException when a stored started intro has no date`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(intro = JpaIntro("STARTED", null))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `a started accusation round-trips through the store`() = runTest {
        val investigation =
            InvestigationMother.ongoing(progress = ProgressMother.random(accusation = AccusationPhaseMother.started()))

        repository.save(investigation)

        assertEquals(investigation, repository.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(investigation, repository.find(activeOf(investigation)))
    }

    @Test
    fun `an accusation that is not started round-trips through the store`() = runTest {
        val investigation =
            InvestigationMother.ongoing(progress = ProgressMother.random(accusation = AccusationPhaseMother.notStarted()))

        repository.save(investigation)

        assertEquals(investigation, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    @Test
    fun `the accused characters round-trip through the store in the order of the accusations`() = runTest {
        val accused = listOf(CharacterIdMother.of("zoe"), CharacterIdMother.of("ada"))
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(accusedCharacters = accused))

        repository.save(investigation)

        assertEquals(accused, repository.find(FindInvestigationCriteria.ById(investigation.id))!!.progress.accusedCharacters)
        assertEquals(investigation, repository.find(activeOf(investigation)))
    }

    @Test
    fun `starting the accusation on a stored investigation replaces the stored phase`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(accusation = AccusationPhaseMother.notStarted()))
        repository.save(investigation)
        val started =
            InvestigationMother.ongoing(
                id = investigation.id,
                caseId = investigation.caseId,
                userId = investigation.userId,
                displayCode = investigation.displayCode,
                startedAt = investigation.startedAt,
                progress = investigation.progress.copy(accusation = AccusationPhaseMother.started()),
            )

        repository.save(started)

        assertEquals(started, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    @Test
    fun `a wrong accusation added to a stored investigation replaces the stored accused characters`() = runTest {
        val investigation =
            InvestigationMother.ongoing(progress = ProgressMother.random(accusedCharacters = listOf(CharacterIdMother.of("ada"))))
        repository.save(investigation)
        val accusedAgain =
            InvestigationMother.ongoing(
                id = investigation.id,
                caseId = investigation.caseId,
                userId = investigation.userId,
                displayCode = investigation.displayCode,
                startedAt = investigation.startedAt,
                progress = investigation.progress.copy(accusedCharacters = listOf(CharacterIdMother.of("ada"), CharacterIdMother.of("bob"))),
            )

        repository.save(accusedAgain)

        assertEquals(accusedAgain, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    @Test
    fun `the accusation is stored as a start instant and the accused characters as ids`() = runTest {
        val started = AccusationPhaseMother.started() as AccusationPhase.Started
        val investigation =
            InvestigationMother.ongoing(
                progress =
                    ProgressMother.random(
                        accusation = started,
                        accusedCharacters = listOf(CharacterIdMother.of("zoe"), CharacterIdMother.of("ada")),
                    ),
            )
        repository.save(investigation)

        val progress = stored(investigation).progress

        assertEquals(started.at.toInstant(), progress.accusationStartedAt)
        assertEquals(listOf("zoe", "ada"), progress.accusedCharacters)
    }

    @Test
    fun `an accusation that is not started is stored without a start instant and with no accused characters`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random())
        repository.save(investigation)

        val progress = stored(investigation).progress

        assertNull(progress.accusationStartedAt)
        assertEquals(emptyList(), progress.accusedCharacters)
    }

    @Test
    fun `a legacy stored investigation without the accusation fields loads as not started with no accused characters`() = runTest {
        val investigation =
            InvestigationMother.ongoing(
                progress = ProgressMother.random(accusation = AccusationPhaseMother.notStarted(), accusedCharacters = emptyList()),
            )
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(accusationStartedAt = null, accusedCharacters = emptyList())))

        val found = repository.find(FindInvestigationCriteria.ById(investigation.id))!!

        assertEquals(AccusationPhase.NotStarted, found.progress.accusation)
        assertEquals(emptyList(), found.progress.accusedCharacters)
        assertEquals(investigation, found)
    }

    @Test
    fun `find fails with IllegalStateException when a stored accused character is invalid`() = runTest {
        val investigation = InvestigationMother.ongoing()
        val document = investigation.toDocument()
        jpaRepository.save(document.copy(progress = document.progress.copy(accusedCharacters = listOf("ada", " "))))

        assertFailsWith<IllegalStateException> { repository.find(activeOf(investigation)) }
    }

    @Test
    fun `saving the same id twice replaces the stored investigation`() = runTest {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()
        val first = InvestigationMother.ongoing(id = id, caseId = caseId, userId = userId, displayCode = displayCode)
        val second =
            InvestigationMother.ongoing(
                id = id,
                caseId = caseId,
                userId = userId,
                displayCode = displayCode,
                progress = progressWithHints(2),
            )

        repository.save(first)
        repository.save(second)

        assertEquals(second, repository.find(activeOf(second)))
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
    fun `replacing an active investigation by a canceled one frees the user and case`() = runTest {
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
        val next = InvestigationMother.ongoing(userId = userId, caseId = caseId)
        repository.save(next)

        assertEquals(next, repository.find(activeOf(next)))
    }

    @Test
    fun `an active investigation is stored with its display code and active key`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        repository.save(ongoing)

        listOf(ongoing).forEach {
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
    fun `an ongoing or canceled investigation is stored without finishedAt`() = runTest {
        val investigations =
            listOf(InvestigationMother.ongoing(), InvestigationMother.canceled())
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertNull(stored(it).finishedAt, "finishedAt for ${it.status}") }
    }

    @Test
    fun `non-canceled investigations are stored without canceledAt`() = runTest {
        val investigations =
            listOf(InvestigationMother.ongoing(), InvestigationMother.finished())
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
    fun `a second active investigation for the same user and case fails with a driver exception`() = runTest {
        val userId = UserIdMother.random()
        val caseId = CaseIdMother.random()
        repository.save(InvestigationMother.ongoing(userId = userId, caseId = caseId))

        assertFailsWith<DuplicateKeyException> {
            repository.save(InvestigationMother.ongoing(userId = userId, caseId = caseId))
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

        inactive.forEach {
            assertTrue(repository.exists(ExistsInvestigationCriteria.ByDisplayCode(it.displayCode)))
        }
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

    @Test
    fun `find by id returns an investigation of any status`() = runTest {
        val investigations =
            listOf(
                InvestigationMother.ongoing(),
                InvestigationMother.canceled(),
                InvestigationMother.finished(),
            )
        investigations.forEach { repository.save(it) }

        investigations.forEach { assertEquals(it, repository.find(FindInvestigationCriteria.ById(it.id)), "status ${it.status}") }
    }

    @Test
    fun `find by id returns null for an unknown id`() = runTest {
        repository.save(InvestigationMother.ongoing())

        assertNull(repository.find(FindInvestigationCriteria.ById(InvestigationIdMother.random())))
    }

    @Test
    fun `find by id and owner returns the investigation of any status to its owner`() = runTest {
        val investigations =
            listOf(
                InvestigationMother.ongoing(),
                InvestigationMother.canceled(),
                InvestigationMother.finished(),
            )
        investigations.forEach { repository.save(it) }

        investigations.forEach {
            assertEquals(it, repository.find(FindInvestigationCriteria.ByIdAndOwner(it.id, it.userId)), "status ${it.status}")
        }
    }

    @Test
    fun `find by id and owner returns null to another user`() = runTest {
        val investigation = InvestigationMother.ongoing()
        repository.save(investigation)

        assertNull(repository.find(FindInvestigationCriteria.ByIdAndOwner(investigation.id, UserIdMother.random())))
    }

    @Test
    fun `find by id and owner returns null for an unknown id`() = runTest {
        val investigation = InvestigationMother.ongoing()
        repository.save(investigation)

        assertNull(repository.find(FindInvestigationCriteria.ByIdAndOwner(InvestigationIdMother.random(), investigation.userId)))
    }

    @Test
    fun `find active by display code returns an ongoing investigation`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        repository.save(ongoing)

        assertEquals(ongoing, repository.find(FindInvestigationCriteria.ActiveByDisplayCode(ongoing.displayCode)))
    }

    @Test
    fun `find active by display code ignores finished and canceled investigations`() = runTest {
        val finished = InvestigationMother.finished()
        val canceled = InvestigationMother.canceled()
        repository.save(finished)
        repository.save(canceled)

        assertNull(repository.find(FindInvestigationCriteria.ActiveByDisplayCode(finished.displayCode)))
        assertNull(repository.find(FindInvestigationCriteria.ActiveByDisplayCode(canceled.displayCode)))
    }

    @Test
    fun `find active by display code returns null for an unknown code and does not match other codes`() = runTest {
        repository.save(InvestigationMother.ongoing(displayCode = DisplayCodeMother.of("00000011")))

        assertNull(repository.find(FindInvestigationCriteria.ActiveByDisplayCode(DisplayCodeMother.of("00000012"))))
    }

    @Test
    fun `an investigation that becomes inactive is no longer found by its display code`() = runTest {
        val ongoing = InvestigationMother.ongoing()
        repository.save(ongoing)
        val canceled =
            InvestigationMother.canceled(
                id = ongoing.id,
                caseId = ongoing.caseId,
                userId = ongoing.userId,
                displayCode = ongoing.displayCode,
            )

        repository.save(canceled)

        assertNull(repository.find(FindInvestigationCriteria.ActiveByDisplayCode(ongoing.displayCode)))
        assertEquals(canceled, repository.find(FindInvestigationCriteria.ById(ongoing.id)))
    }

    @Test
    fun `failed accusations round-trip through the store`() = runTest {
        (0..FailedAccusations.MAX_ACCUSATION_ATTEMPTS).forEach { failed ->
            val investigation =
                InvestigationMother.ongoing(progress = ProgressMother.random(failedAccusations = FailedAccusationsMother.of(failed)))

            repository.save(investigation)

            assertEquals(investigation, repository.find(FindInvestigationCriteria.ById(investigation.id)), "failed accusations $failed")
        }
    }

    @Test
    fun `an exhausted finished investigation round-trips through the store`() = runTest {
        val finished = InvestigationMother.finished(progress = ProgressMother.random(failedAccusations = FailedAccusationsMother.exhausted()))

        repository.save(finished)

        assertEquals(finished, repository.find(FindInvestigationCriteria.ById(finished.id)))
    }

    @Test
    fun `a new failed accusation replaces the stored count`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(failedAccusations = FailedAccusationsMother.of(1)))
        repository.save(investigation)
        val failedAgain =
            InvestigationMother.ongoing(
                id = investigation.id,
                caseId = investigation.caseId,
                userId = investigation.userId,
                displayCode = investigation.displayCode,
                startedAt = investigation.startedAt,
                progress = investigation.progress.copy(failedAccusations = FailedAccusationsMother.of(2)),
            )

        repository.save(failedAgain)

        assertEquals(failedAgain, repository.find(FindInvestigationCriteria.ById(investigation.id)))
    }

    @Test
    fun `failed accusations are stored as a plain count in the progress`() = runTest {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(failedAccusations = FailedAccusationsMother.of(2)))
        repository.save(investigation)

        assertEquals(2, stored(investigation).progress.failedAccusations)
    }

    @Test
    fun `find fails with IllegalStateException when the stored failed accusations are above the maximum or negative`() = runTest {
        listOf(FailedAccusations.MAX_ACCUSATION_ATTEMPTS + 1, -1).forEach { corrupt ->
            val investigation = InvestigationMother.ongoing()
            val document = investigation.toDocument()
            jpaRepository.save(document.copy(progress = document.progress.copy(failedAccusations = corrupt)))

            assertFailsWith<IllegalStateException>("failed accusations $corrupt") { repository.find(activeOf(investigation)) }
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

    private suspend fun assertIntroRoundTrip(intro: IntroPhase) {
        val investigation = InvestigationMother.ongoing(progress = ProgressMother.random(intro = intro))

        repository.save(investigation)

        assertEquals(intro, repository.find(FindInvestigationCriteria.ById(investigation.id))!!.progress.intro)
        assertEquals(investigation, repository.find(activeOf(investigation)))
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
}
