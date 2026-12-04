package mystery.game.backend.investigation.phone.infrastructure.caserules

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.PhoneEvent
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.PhoneActionMother
import mystery.game.backend.cases.cases.mother.PhoneEventMother
import mystery.game.backend.cases.cases.mother.SenderMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.investigation.phone.mother.AudioUrlMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother as CasesPhoneEventIdMother

class CasesPhoneAudioTest {
    private val repository = FakeCaseRepository()
    private val phoneAudio = CasesPhoneAudio(FindCaseOutlineQueryHandler(repository, FakeDocumentClient()))
    private val owner = UserIdMother.random()

    private fun callEvent(
        id: String,
        stage: StageId,
    ): PhoneEvent = PhoneEventMother.random(id = CasesPhoneEventIdMother.of(id), trigger = PhoneEventMother.stageUnlocked(stage), action = PhoneActionMother.call(caller = SenderMother.unknown()))

    private suspend fun storedCase(vararg eventIds: String): Case {
        val characters = CharacterMother.distinct(3)
        val stages = StageMother.distinct(3, characters.first().id)
        val case = CaseMother.random(ownerId = owner, characters = characters, stages = stages, phoneEvents = eventIds.map { callEvent(it, stages.first().id) })
        repository.save(case)
        return case
    }

    private fun urlOf(
        case: Case,
        id: String,
    ): AudioUrl =
        AudioUrlMother.of(FakeDocumentClient.urlFor(DocumentReference.Phone(case.caseReference, CasesPhoneEventIdMother.of(id))).value)

    @Test
    fun `the urls of known phone events are mapped to the phone language`() =
        runTest {
            val case = storedCase("call-1", "voice-1")

            val urls = phoneAudio.urlsOf(case.id, owner, listOf(PhoneEventIdMother.of("call-1"), PhoneEventIdMother.of("voice-1")))

            assertEquals(
                mapOf(
                    PhoneEventIdMother.of("call-1") to urlOf(case, "call-1"),
                    PhoneEventIdMother.of("voice-1") to urlOf(case, "voice-1"),
                ),
                urls,
            )
        }

    @Test
    fun `unknown phone event ids are omitted`() =
        runTest {
            val case = storedCase("call-1")

            val urls = phoneAudio.urlsOf(case.id, owner, listOf(PhoneEventIdMother.of("call-1"), PhoneEventIdMother.of("ghost")))

            assertEquals(mapOf(PhoneEventIdMother.of("call-1") to urlOf(case, "call-1")), urls)
        }

    @Test
    fun `a case of another owner gives null`() =
        runTest {
            val case = storedCase("call-1")

            assertNull(phoneAudio.urlsOf(case.id, UserIdMother.random(), listOf(PhoneEventIdMother.of("call-1"))))
        }

    @Test
    fun `an unknown case gives null`() =
        runTest {
            assertNull(phoneAudio.urlsOf(CaseIdMother.random(), owner, listOf(PhoneEventIdMother.of("call-1"))))
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { phoneAudio.urlsOf(CaseIdMother.random(), owner, listOf(PhoneEventIdMother.of("call-1"))) }
        }
}
