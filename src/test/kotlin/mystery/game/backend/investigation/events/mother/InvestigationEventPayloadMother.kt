package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.AccusationSucceeded
import mystery.game.backend.investigation.events.domain.AttemptsLeft
import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.IntroStarted
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberId
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.NoteAddedToBoard
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteId
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.TestFaker
import kotlin.reflect.KClass

object InvestigationEventPayloadMother {
    val factories: Map<KClass<out InvestigationEventPayload>, () -> InvestigationEventPayload> =
        mapOf(
            StageUnlocked::class to { stageUnlocked() },
            StageSolutionRevealed::class to { stageSolutionRevealed() },
            HintRevealed::class to { hintRevealed() },
            InvestigationEnded::class to { investigationEnded() },
            InvestigationCanceled::class to { investigationCanceled() },
            AccusationStarted::class to { accusationStarted() },
            IntroStarted::class to { introStarted() },
            AccusationSucceeded::class to { accusationSucceeded() },
            AccusationFailed::class to { accusationFailed() },
            AccusationAttemptsExhausted::class to { accusationAttemptsExhausted() },
            PhoneMessageReceived::class to { phoneMessageReceived() },
            PhoneCallReceived::class to { phoneCallReceived() },
            NoteAddedToBoard::class to { noteAddedToBoard() },
            NoteEditedOnBoard::class to { noteEditedOnBoard() },
            NoteRemovedFromBoard::class to { noteRemovedFromBoard() },
            MemberJoined::class to { memberJoined() },
            MemberRemoved::class to { memberRemoved() },
        )

    fun all(): List<InvestigationEventPayload> = factories.values.map { it() }

    fun random(): InvestigationEventPayload {
        val factory = factories.values.toList()
        return factory[TestFaker.faker.random.nextInt(factory.indices)]()
    }

    fun investigationEnded(): InvestigationEnded = InvestigationEnded

    fun investigationCanceled(): InvestigationCanceled = InvestigationCanceled

    fun accusationStarted(): AccusationStarted = AccusationStarted

    fun introStarted(): IntroStarted = IntroStarted

    fun accusationSucceeded(
        character: CharacterId = CharacterIdMother.random(),
    ): AccusationSucceeded = AccusationSucceeded(character)

    fun accusationFailed(
        character: CharacterId = CharacterIdMother.random(),
        attemptsLeft: AttemptsLeft = AttemptsLeftMother.random(),
    ): AccusationFailed = AccusationFailed(character, attemptsLeft)

    fun accusationAttemptsExhausted(
        character: CharacterId = CharacterIdMother.random(),
    ): AccusationAttemptsExhausted = AccusationAttemptsExhausted(character)

    fun noteAddedToBoard(
        note: NoteId = NoteIdMother.random(),
    ): NoteAddedToBoard = NoteAddedToBoard(note)

    fun noteEditedOnBoard(
        note: NoteId = NoteIdMother.random(),
    ): NoteEditedOnBoard = NoteEditedOnBoard(note)

    fun noteRemovedFromBoard(
        note: NoteId = NoteIdMother.random(),
    ): NoteRemovedFromBoard = NoteRemovedFromBoard(note)

    fun memberJoined(
        member: MemberId = MemberIdMother.random(),
        role: JoinedRole = JoinedRoleMother.random(),
    ): MemberJoined = MemberJoined(member, role)

    fun memberRemoved(
        member: MemberId = MemberIdMother.random(),
    ): MemberRemoved = MemberRemoved(member)

    fun stageUnlocked(
        stage: StageId = StageIdMother.random(),
    ): StageUnlocked = StageUnlocked(stage)

    fun stageSolutionRevealed(
        stage: StageId = StageIdMother.random(),
        position: StagePosition = StagePositionMother.random(),
    ): StageSolutionRevealed = StageSolutionRevealed(stage, position)

    fun hintRevealed(
        stage: StageId = StageIdMother.random(),
        hint: HintId = HintIdMother.random(),
        hintNumber: HintNumber = HintNumberMother.random(),
    ): HintRevealed = HintRevealed(stage, hint, hintNumber)

    fun phoneMessageReceived(
        id: PhoneEventId = PhoneEventIdMother.random(),
    ): PhoneMessageReceived = PhoneMessageReceived(id)

    fun phoneCallReceived(
        id: PhoneEventId = PhoneEventIdMother.random(),
    ): PhoneCallReceived = PhoneCallReceived(id)
}
