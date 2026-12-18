package mystery.game.backend.cases.cases.infrastructure.database

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.CharacterName
import mystery.game.backend.shared.casecontent.Delay
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.Evidence
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.casecontent.EvidenceName
import mystery.game.backend.shared.casecontent.Hint
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.casecontent.HintText
import mystery.game.backend.shared.casecontent.MessageContent
import mystery.game.backend.shared.casecontent.MessageText
import mystery.game.backend.shared.casecontent.ObjectKey
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.casecontent.QuestionText
import mystery.game.backend.shared.casecontent.Sender
import mystery.game.backend.shared.casecontent.SenderLabel
import mystery.game.backend.shared.casecontent.SolutionText
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.StageTitle
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.casecontent.WalkthroughText
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "cases")
@CompoundIndex(name = "owner_catalogue_case", def = "{'ownerId': 1, 'catalogueCaseId': 1}", unique = true)
data class JpaCase(
    @Id val id: String,
    val caseReference: String,
    val catalogueCaseId: String,
    val ownerId: String,
    val purchasedAt: Instant,
    val title: String,
    val genre: String,
    val durationMinutes: Int,
    val intro: JpaIntro,
    val stages: List<JpaStage>,
    val characters: List<JpaCharacter>,
    val phoneEvents: List<JpaPhoneEvent>,
)

data class JpaIntro(
    val id: String,
    val title: String,
)

data class JpaStage(
    val id: String,
    val number: Int,
    val title: String,
    val challenge: JpaChallenge,
    val hints: List<JpaHint>,
    val evidences: List<JpaEvidence>,
)

data class JpaEvidence(
    val id: String,
    val name: String,
)

data class JpaHint(
    val id: String,
    val number: Int?,
    val text: String,
)

data class JpaChallenge(
    val type: String,
    val text: String?,
    val solution: String?,
    val culprit: String?,
    val walkthrough: String?,
)

data class JpaCharacter(
    val id: String,
    val name: String,
)

data class JpaPhoneEvent(
    val id: String,
    val trigger: JpaTrigger,
    val delaySeconds: Long,
    val action: JpaPhoneAction,
)

data class JpaTrigger(
    val type: String,
    val stage: String,
    val hint: String?,
)

data class JpaPhoneAction(
    val type: String,
    val sender: JpaSender,
    val content: JpaMessageContent?,
    val recording: String?,
)

data class JpaMessageContent(
    val type: String,
    val text: String?,
    val key: String?,
)

data class JpaSender(
    val type: String,
    val character: String?,
    val label: String?,
)

private const val QUESTION = "QUESTION"
private const val CULPRIT_SELECTION = "CULPRIT_SELECTION"
private const val STAGE_UNLOCKED = "STAGE_UNLOCKED"
private const val HINT_REVEALED = "HINT_REVEALED"
private const val SOLUTION_REVEALED = "SOLUTION_REVEALED"
private const val MESSAGE = "MESSAGE"
private const val CALL = "CALL"
private const val TEXT = "TEXT"
private const val IMAGE = "IMAGE"
private const val VOICE_NOTE = "VOICE_NOTE"
private const val KNOWN = "KNOWN"
private const val UNKNOWN = "UNKNOWN"

fun Case.toDocument(): JpaCase =
    JpaCase(
        id = id.value.toString(),
        caseReference = caseReference.value,
        catalogueCaseId = catalogueCaseId.value.toString(),
        ownerId = ownerId.value.toString(),
        purchasedAt = purchasedAt.toInstant(),
        title = title.value,
        genre = genre.name,
        durationMinutes = duration.minutes,
        intro = JpaIntro(intro.id.value, intro.title.value),
        stages = stages.map { it.toDocument() },
        characters = characters.map { JpaCharacter(it.id.value, it.name.value) },
        phoneEvents = phoneEvents.map { it.toDocument() },
    )

private fun Stage.toDocument(): JpaStage =
    JpaStage(
        id = id.value,
        number = number.value,
        title = title.value,
        challenge =
            when (val current = challenge) {
                is Challenge.Question ->
                    JpaChallenge(QUESTION, current.text.value, current.solution.value, null, current.walkthrough?.value)
                is Challenge.CulpritSelection ->
                    JpaChallenge(CULPRIT_SELECTION, null, null, current.culprit.value, current.walkthrough.value)
            },
        hints = hints.map { JpaHint(it.id.value.toString(), it.number.value, it.text.value) },
        evidences = evidences.map { JpaEvidence(it.id.value.toString(), it.name.value) },
    )

private fun PhoneEvent.toDocument(): JpaPhoneEvent =
    JpaPhoneEvent(
        id = id.value,
        trigger =
            when (val current = trigger) {
                is Trigger.StageUnlocked -> JpaTrigger(STAGE_UNLOCKED, current.stage.value, null)
                is Trigger.HintRevealed -> JpaTrigger(HINT_REVEALED, current.stage.value, current.hint.value.toString())
                is Trigger.SolutionRevealed -> JpaTrigger(SOLUTION_REVEALED, current.stage.value, null)
            },
        delaySeconds = delay.value.seconds,
        action =
            when (val current = action) {
                is PhoneAction.Message -> JpaPhoneAction(MESSAGE, current.sender.toDocument(), current.content.toDocument(), null)
                is PhoneAction.Call -> JpaPhoneAction(CALL, current.caller.toDocument(), null, current.recording.value)
            },
    )

private fun Sender.toDocument(): JpaSender =
    when (this) {
        is Sender.Known -> JpaSender(KNOWN, character.value, null)
        is Sender.Unknown -> JpaSender(UNKNOWN, null, label.value)
    }

private fun MessageContent.toDocument(): JpaMessageContent =
    when (this) {
        is MessageContent.Text -> JpaMessageContent(TEXT, text.value, null)
        is MessageContent.Image -> JpaMessageContent(IMAGE, null, key.value)
        is MessageContent.VoiceNote -> JpaMessageContent(VOICE_NOTE, null, key.value)
    }

fun JpaCase.toDomain(): Case {
    fun invalid(field: String): () -> Throwable = { IllegalStateException("Stored case $id has an invalid $field") }

    fun <T> T?.required(field: String): T = this ?: throw invalid(field)()

    fun stageId(raw: String, field: String) = StageId.createOrElse(raw, invalid(field))

    fun characterId(raw: String, field: String) = CharacterId.createOrElse(raw, invalid(field))

    fun objectKey(raw: String, field: String) = ObjectKey.createOrElse(raw, invalid(field))

    fun sender(raw: JpaSender, field: String): Sender =
        when (raw.type) {
            KNOWN -> Sender.Known(characterId(raw.character.required("$field.character"), "$field.character"))
            UNKNOWN -> Sender.Unknown(SenderLabel.createOrElse(raw.label.required("$field.label"), invalid("$field.label")))
            else -> throw invalid("$field.type")()
        }

    fun content(raw: JpaMessageContent, field: String): MessageContent =
        when (raw.type) {
            TEXT -> MessageContent.Text(MessageText.createOrElse(raw.text.required("$field.text"), invalid("$field.text")))
            IMAGE -> MessageContent.Image(objectKey(raw.key.required("$field.key"), "$field.key"))
            VOICE_NOTE -> MessageContent.VoiceNote(objectKey(raw.key.required("$field.key"), "$field.key"))
            else -> throw invalid("$field.type")()
        }

    fun challenge(raw: JpaChallenge, field: String): Challenge =
        when (raw.type) {
            QUESTION ->
                Challenge.Question(
                    QuestionText.createOrElse(raw.text.required("$field.text"), invalid("$field.text")),
                    SolutionText.createOrElse(raw.solution.required("$field.solution"), invalid("$field.solution")),
                    raw.walkthrough?.let { WalkthroughText.createOrElse(it, invalid("$field.walkthrough")) },
                )
            CULPRIT_SELECTION ->
                Challenge.CulpritSelection(
                    characterId(raw.culprit.required("$field.culprit"), "$field.culprit"),
                    WalkthroughText.createOrElse(raw.walkthrough.required("$field.walkthrough"), invalid("$field.walkthrough")),
                )
            else -> throw invalid("$field.type")()
        }

    fun trigger(raw: JpaTrigger, field: String): Trigger =
        when (raw.type) {
            STAGE_UNLOCKED -> Trigger.StageUnlocked(stageId(raw.stage, "$field.stage"))
            SOLUTION_REVEALED -> Trigger.SolutionRevealed(stageId(raw.stage, "$field.stage"))
            HINT_REVEALED ->
                Trigger.HintRevealed(
                    stageId(raw.stage, "$field.stage"),
                    HintId.createOrElse(raw.hint.required("$field.hint"), invalid("$field.hint")),
                )
            else -> throw invalid("$field.type")()
        }

    fun action(raw: JpaPhoneAction, field: String): PhoneAction =
        when (raw.type) {
            MESSAGE ->
                PhoneAction.Message(sender(raw.sender, "$field.sender"), content(raw.content.required("$field.content"), "$field.content"))
            CALL ->
                PhoneAction.Call(sender(raw.sender, "$field.sender"), objectKey(raw.recording.required("$field.recording"), "$field.recording"))
            else -> throw invalid("$field.type")()
        }

    return Case.restore(
        id = CaseId.createOrElse(id, invalid("id")),
        caseReference = CaseReference.createOrElse(caseReference, invalid("caseReference")),
        catalogueCaseId = CatalogueCaseId.createOrElse(catalogueCaseId, invalid("catalogueCaseId")),
        ownerId = UserId.createOrElse(ownerId, invalid("ownerId")),
        purchasedAt = purchasedAt.atOffset(ZoneOffset.UTC),
        title = CaseTitle.createOrElse(title, invalid("title")),
        genre = Genre.createOrElse(genre, invalid("genre")),
        duration = EstimatedDuration.createOrElse(durationMinutes, invalid("durationMinutes")),
        intro = Intro(stageId(intro.id, "intro.id"), StageTitle.createOrElse(intro.title, invalid("intro.title"))),
        stages =
            stages.mapIndexed { index, stage ->
                val path = "stages[$index]"
                Stage(
                    id = stageId(stage.id, "$path.id"),
                    number = StageNumber.createOrElse(stage.number, invalid("$path.number")),
                    title = StageTitle.createOrElse(stage.title, invalid("$path.title")),
                    challenge = challenge(stage.challenge, "$path.challenge"),
                    hints =
                        stage.hints.mapIndexed { hintIndex, hint ->
                            Hint(
                                HintId.createOrElse(hint.id, invalid("$path.hints[$hintIndex].id")),
                                HintNumber.createOrElse(hint.number ?: (hintIndex + 1), invalid("$path.hints[$hintIndex].number")),
                                HintText.createOrElse(hint.text, invalid("$path.hints[$hintIndex].text")),
                            )
                        },
                    evidences =
                        stage.evidences.mapIndexed { evidenceIndex, evidence ->
                            Evidence(
                                EvidenceId.createOrElse(evidence.id, invalid("$path.evidences[$evidenceIndex].id")),
                                EvidenceName.createOrElse(evidence.name, invalid("$path.evidences[$evidenceIndex].name")),
                            )
                        },
                )
            },
        characters =
            characters.mapIndexed { index, character ->
                val path = "characters[$index]"
                Character(
                    characterId(character.id, "$path.id"),
                    CharacterName.createOrElse(character.name, invalid("$path.name")),
                )
            },
        phoneEvents =
            phoneEvents.mapIndexed { index, event ->
                val path = "phoneEvents[$index]"
                PhoneEvent(
                    id = PhoneEventId.createOrElse(event.id, invalid("$path.id")),
                    trigger = trigger(event.trigger, "$path.trigger"),
                    delay = Delay.createOrElse(event.delaySeconds, invalid("$path.delaySeconds")),
                    action = action(event.action, "$path.action"),
                )
            },
    )
}
