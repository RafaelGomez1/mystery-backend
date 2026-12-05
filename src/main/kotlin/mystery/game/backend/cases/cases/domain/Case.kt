package mystery.game.backend.cases.cases.domain

import mystery.game.backend.cases.cases.domain.exception.CasePurchaseConflict
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.cases.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.cases.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.cases.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.cases.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.cases.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageId
import mystery.game.backend.cases.cases.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.cases.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.cases.domain.exception.PurchaseDateInTheFuture
import mystery.game.backend.cases.cases.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class Case private constructor(
    val id: CaseId,
    val caseReference: CaseReference,
    val ownerId: UserId,
    val purchaseId: PurchaseId,
    val purchasedAt: OffsetDateTime,
    val title: CaseTitle,
    val stages: List<Stage>,
    val characters: List<Character>,
    val phoneEvents: List<PhoneEvent>,
) {
    fun requireOwnedBy(userId: UserId) {
        if (ownerId != userId) throw CasePurchaseConflict(purchaseId)
    }

    fun phoneEventsFor(trigger: Trigger): List<PhoneEvent> = phoneEvents.filter { it.trigger == trigger }

    fun coverDocument(): DocumentReference = DocumentReference.Cover(caseReference)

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
            ownerId: UserId,
            purchaseId: PurchaseId,
            purchasedAt: OffsetDateTime,
            now: OffsetDateTime,
            title: CaseTitle,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
        ): Case {
            val purchased = purchasedAt.utc()
            if (purchased.isAfter(now.utc())) throw PurchaseDateInTheFuture(purchaseId)
            requireStagesAndCharacters(stages, characters)
            val ordered = stages.orderedByNumber()
            requireChallengesConsistent(ordered, characters)
            requirePhoneEventsConsistent(phoneEvents, ordered, characters)
            return Case(id, caseReference, ownerId, purchaseId, purchased, title, ordered, characters, phoneEvents)
        }

        fun restore(
            id: CaseId,
            caseReference: CaseReference,
            ownerId: UserId,
            purchaseId: PurchaseId,
            purchasedAt: OffsetDateTime,
            title: CaseTitle,
            stages: List<Stage>,
            characters: List<Character>,
            phoneEvents: List<PhoneEvent>,
        ): Case =
            Case(id, caseReference, ownerId, purchaseId, purchasedAt.utc(), title, stages.orderedByNumber(), characters, phoneEvents)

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

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
