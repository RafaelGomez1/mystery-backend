package mystery.game.backend.cases.catalogue.domain

import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.catalogue.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.catalogue.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.catalogue.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.catalogue.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.catalogue.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Sender
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.id.StageId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class CatalogueCase private constructor(
    val id: CatalogueCaseId,
    val caseReference: CaseReference,
    val price: Price,
    val title: CaseTitle,
    val genre: Genre,
    val difficulty: Difficulty,
    val players: PlayerCount,
    val duration: EstimatedDuration,
    val synopsis: Synopsis,
    val intro: Intro,
    val stages: List<Stage>,
    val characters: List<Character>,
    val phoneEvents: List<PhoneEvent>,
    val availability: Availability,
) {
    fun publish(at: OffsetDateTime): CatalogueCase =
        when (availability) {
            is Availability.Draft -> copy(availability = Availability.Live(at.utc()))
            is Availability.Live -> this
            is Availability.Deleted -> throw CatalogueCaseNotFound(id)
        }

    fun delete(at: OffsetDateTime): CatalogueCase =
        when (availability) {
            is Availability.Draft, is Availability.Live -> copy(availability = Availability.Deleted(at.utc()))
            is Availability.Deleted -> this
        }

    fun coverDocument(): DocumentReference = DocumentReference.Cover(caseReference)

    fun introDocument(): DocumentReference = DocumentReference.Intro(caseReference)

    fun characterDocument(characterId: CharacterId): DocumentReference {
        if (characters.none { it.id == characterId }) throw DocumentTargetNotFound(id, "character ${characterId.value}")
        return DocumentReference.Character(caseReference, characterId)
    }

    fun evidenceDocument(evidenceId: EvidenceId): DocumentReference {
        if (stages.none { stage -> stage.evidences.any { it.id == evidenceId } }) {
            throw DocumentTargetNotFound(id, "evidence ${evidenceId.value}")
        }
        return DocumentReference.Evidence(caseReference, evidenceId)
    }

    fun phoneDocument(phoneEventId: PhoneEventId): DocumentReference {
        if (phoneEvents.none { it.id == phoneEventId }) throw DocumentTargetNotFound(id, "phone event ${phoneEventId.value}")
        return DocumentReference.Phone(caseReference, phoneEventId)
    }

    companion object {
        fun create(
            id: CatalogueCaseId,
            caseReference: CaseReference,
            price: Price,
            title: CaseTitle,
            genre: Genre,
            difficulty: Difficulty,
            players: PlayerCount,
            duration: EstimatedDuration,
            synopsis: Synopsis,
            intro: Intro,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
        ): CatalogueCase {
            requireStagesAndCharacters(stages, characters)
            if (stages.any { it.id == intro.id }) throw DuplicateStageId(intro.id)
            val ordered = stages.orderedByNumber()
            requireChallengesConsistent(ordered, characters)
            requirePhoneEventsConsistent(phoneEvents, ordered, characters)
            return CatalogueCase(
                id, caseReference, price, title, genre, difficulty, players, duration, synopsis, intro,
                ordered, characters, phoneEvents, Availability.Draft,
            )
        }

        fun restore(
            id: CatalogueCaseId,
            caseReference: CaseReference,
            price: Price,
            title: CaseTitle,
            genre: Genre,
            difficulty: Difficulty,
            players: PlayerCount,
            duration: EstimatedDuration,
            synopsis: Synopsis,
            intro: Intro,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
            availability: Availability,
        ): CatalogueCase =
            CatalogueCase(
                id, caseReference, price, title, genre, difficulty, players, duration, synopsis, intro,
                stages.orderedByNumber(), characters, phoneEvents, availability,
            )

        private fun List<Stage>.orderedByNumber(): List<Stage> =
            sortedBy { it.number }.map { stage -> stage.copy(hints = stage.hints.sortedBy { it.number }) }

        private fun requireStagesAndCharacters(
            stages: List<Stage>,
            characters: List<Character>,
        ) {
            if (stages.isEmpty()) throw CaseWithoutStages()
            if (characters.isEmpty()) throw CaseWithoutCharacters()
            stages.firstDuplicate { it.id }?.let { throw DuplicateStageId(it) }
            stages.firstDuplicate { it.number }?.let { throw DuplicateStageNumber(it) }
            if (stages.map { it.number.value }.sorted() != (1..stages.size).toList()) throw StageNumbersNotConsecutive()
            characters.firstDuplicate { it.id }?.let { throw DuplicateCharacterId(it) }
            stages.forEach { stage ->
                stage.hints.firstDuplicate { it.id }?.let { throw DuplicateHintId(stage.id, it) }
                stage.hints.firstDuplicate { it.number }?.let { throw DuplicateHintNumber(stage.id, it) }
                if (stage.hints.map { it.number.value }.sorted() != (1..stage.hints.size).toList()) {
                    throw HintNumbersNotConsecutive(stage.id)
                }
            }
            val seenEvidences = HashSet<EvidenceId>()
            stages.forEach { stage ->
                stage.evidences.forEach { evidence ->
                    if (!seenEvidences.add(evidence.id)) throw DuplicateEvidenceId(evidence.id, stage.id)
                }
            }
        }

        private fun requireChallengesConsistent(
            stages: List<Stage>,
            characters: List<Character>,
        ) {
            val characterIds = characters.map { it.id }.toSet()
            stages.forEach { stage ->
                when (val challenge = stage.challenge) {
                    is Challenge.Question -> Unit
                    is Challenge.CulpritSelection -> {
                        if (stage != stages.last()) throw CulpritSelectionNotOnLastStage(stage.id)
                        if (challenge.culprit !in characterIds) throw CulpritNotACharacter(challenge.culprit)
                    }
                }
            }
            if (stages.last().challenge !is Challenge.CulpritSelection) throw CaseWithoutCulpritSelection()
        }

        private fun requirePhoneEventsConsistent(
            phoneEvents: List<PhoneEvent>,
            stages: List<Stage>,
            characters: List<Character>,
        ) {
            phoneEvents.firstDuplicate { it.id }?.let { throw DuplicatePhoneEventId(it) }
            val stagesById = stages.associateBy { it.id }
            val characterIds = characters.map { it.id }.toSet()
            phoneEvents.forEach { event ->
                requireTriggerReferencesExist(event, stagesById)
                requireSendersAreCharacters(event, characterIds)
            }
        }

        private fun requireTriggerReferencesExist(
            event: PhoneEvent,
            stagesById: Map<StageId, Stage>,
        ) {
            fun stageOf(id: StageId): Stage = stagesById[id] ?: throw PhoneEventReferencesUnknownStage(event.id, id)
            when (val trigger = event.trigger) {
                is Trigger.StageUnlocked -> stageOf(trigger.stage)
                is Trigger.SolutionRevealed -> stageOf(trigger.stage)
                is Trigger.HintRevealed ->
                    if (stageOf(trigger.stage).hints.none { it.id == trigger.hint }) {
                        throw PhoneEventReferencesUnknownHint(event.id, trigger.stage, trigger.hint)
                    }
            }
        }

        private fun requireSendersAreCharacters(
            event: PhoneEvent,
            characterIds: Set<CharacterId>,
        ) {
            val sender =
                when (val action = event.action) {
                    is PhoneAction.Message -> action.sender
                    is PhoneAction.Call -> action.caller
                }
            when (sender) {
                is Sender.Known ->
                    if (sender.character !in characterIds) {
                        throw PhoneEventReferencesUnknownCharacter(event.id, sender.character)
                    }
                is Sender.Unknown -> Unit
            }
        }

        private fun <T, K> List<T>.firstDuplicate(key: (T) -> K): K? {
            val seen = HashSet<K>()
            return map(key).firstOrNull { !seen.add(it) }
        }
    }
}

private fun OffsetDateTime.utc(): OffsetDateTime = withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
