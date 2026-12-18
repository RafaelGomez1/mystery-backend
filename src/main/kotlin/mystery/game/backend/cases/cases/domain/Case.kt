package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.StageEvidence
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class Case private constructor(
    val id: CaseId,
    val caseReference: CaseReference,
    val catalogueCaseId: CatalogueCaseId,
    val ownerId: UserId,
    val purchasedAt: OffsetDateTime,
    val title: CaseTitle,
    val genre: Genre,
    val duration: EstimatedDuration,
    val intro: Intro,
    val stages: List<Stage>,
    val characters: List<Character>,
    val phoneEvents: List<PhoneEvent>,
) {
    fun phoneEventsFor(trigger: Trigger): List<PhoneEvent> = phoneEvents.filter { it.trigger == trigger }

    fun coverDocument(): DocumentReference = DocumentReference.Cover(caseReference)

    fun culprit(): CharacterId =
        when (val challenge = stages.last().challenge) {
            is Challenge.CulpritSelection -> challenge.culprit
            is Challenge.Question -> throw IllegalStateException("Case ${id.value} does not end with a culprit selection")
        }

    fun evidencesUpTo(number: StageNumber): List<StageEvidence> =
        stages
            .filter { it.number <= number }
            .flatMap { stage -> stage.evidences.map { StageEvidence(stage.id, stage.number, it) } }

    companion object {
        fun create(
            id: CaseId,
            caseReference: CaseReference,
            catalogueCaseId: CatalogueCaseId,
            ownerId: UserId,
            purchasedAt: OffsetDateTime,
            title: CaseTitle,
            genre: Genre,
            duration: EstimatedDuration,
            intro: Intro,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
        ): Case = Case(id, caseReference, catalogueCaseId, ownerId, purchasedAt.utc(), title, genre, duration, intro, stages, characters, phoneEvents)

        fun restore(
            id: CaseId,
            caseReference: CaseReference,
            catalogueCaseId: CatalogueCaseId,
            ownerId: UserId,
            purchasedAt: OffsetDateTime,
            title: CaseTitle,
            genre: Genre,
            duration: EstimatedDuration,
            intro: Intro,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
        ): Case = Case(id, caseReference, catalogueCaseId, ownerId, purchasedAt.utc(), title, genre, duration, intro, stages, characters, phoneEvents)

        private fun OffsetDateTime.utc(): OffsetDateTime = withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
