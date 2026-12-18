package mystery.game.backend.cases.catalogue.infrastructure.database

import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CurrencyCode
import mystery.game.backend.cases.catalogue.domain.Difficulty
import mystery.game.backend.cases.catalogue.domain.PlayerCount
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.cases.catalogue.domain.Synopsis
import mystery.game.backend.shared.id.CaseReference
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
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "catalogue_cases")
data class JpaCatalogueCase(
    @Id val id: String,
    @Indexed(unique = true) val caseReference: String,
    val price: JpaPrice,
    val title: String,
    val genre: String,
    val difficulty: String,
    val players: JpaPlayers,
    val durationMinutes: Int,
    val synopsis: String,
    val intro: JpaCatalogueIntro,
    val stages: List<JpaCatalogueStage>,
    val characters: List<JpaCatalogueCharacter>,
    val phoneEvents: List<JpaCataloguePhoneEvent>,
    val availability: String,
    val liveSince: Instant?,
    val deletedAt: Instant?,
)

data class JpaPrice(
    val amountMinor: Long,
    val currency: String,
)

data class JpaPlayers(
    val min: Int,
    val max: Int,
)

data class JpaCatalogueIntro(
    val id: String,
    val title: String,
)

data class JpaCatalogueStage(
    val id: String,
    val number: Int,
    val title: String,
    val challenge: JpaCatalogueChallenge,
    val hints: List<JpaCatalogueHint>,
    val evidences: List<JpaCatalogueEvidence>,
)

data class JpaCatalogueEvidence(
    val id: String,
    val name: String,
)

data class JpaCatalogueHint(
    val id: String,
    val number: Int?,
    val text: String,
)

data class JpaCatalogueChallenge(
    val type: String,
    val text: String?,
    val solution: String?,
    val culprit: String?,
    val walkthrough: String?,
)

data class JpaCatalogueCharacter(
    val id: String,
    val name: String,
)

data class JpaCataloguePhoneEvent(
    val id: String,
    val trigger: JpaCatalogueTrigger,
    val delaySeconds: Long,
    val action: JpaCataloguePhoneAction,
)

data class JpaCatalogueTrigger(
    val type: String,
    val stage: String,
    val hint: String?,
)

data class JpaCataloguePhoneAction(
    val type: String,
    val sender: JpaCatalogueSender,
    val content: JpaCatalogueMessageContent?,
    val recording: String?,
)

data class JpaCatalogueMessageContent(
    val type: String,
    val text: String?,
    val key: String?,
)

data class JpaCatalogueSender(
    val type: String,
    val character: String?,
    val label: String?,
)

private const val DRAFT = "DRAFT"
private const val LIVE = "LIVE"
private const val DELETED = "DELETED"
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

fun CatalogueCase.toDocument(): JpaCatalogueCase =
    JpaCatalogueCase(
        id = id.value.toString(),
        caseReference = caseReference.value,
        price = JpaPrice(price.amountMinor, price.currency.value),
        title = title.value,
        genre = genre.name,
        difficulty = difficulty.name,
        players = JpaPlayers(players.min, players.max),
        durationMinutes = duration.minutes,
        synopsis = synopsis.value,
        intro = JpaCatalogueIntro(intro.id.value, intro.title.value),
        stages = stages.map { it.toDocument() },
        characters = characters.map { JpaCatalogueCharacter(it.id.value, it.name.value) },
        phoneEvents = phoneEvents.map { it.toDocument() },
        availability =
            when (availability) {
                is Availability.Draft -> DRAFT
                is Availability.Live -> LIVE
                is Availability.Deleted -> DELETED
            },
        liveSince = (availability as? Availability.Live)?.since?.toInstant(),
        deletedAt = (availability as? Availability.Deleted)?.at?.toInstant(),
    )

private fun Stage.toDocument(): JpaCatalogueStage =
    JpaCatalogueStage(
        id = id.value,
        number = number.value,
        title = title.value,
        challenge =
            when (val current = challenge) {
                is Challenge.Question ->
                    JpaCatalogueChallenge(QUESTION, current.text.value, current.solution.value, null, current.walkthrough?.value)
                is Challenge.CulpritSelection ->
                    JpaCatalogueChallenge(CULPRIT_SELECTION, null, null, current.culprit.value, current.walkthrough.value)
            },
        hints = hints.map { JpaCatalogueHint(it.id.value.toString(), it.number.value, it.text.value) },
        evidences = evidences.map { JpaCatalogueEvidence(it.id.value.toString(), it.name.value) },
    )

private fun PhoneEvent.toDocument(): JpaCataloguePhoneEvent =
    JpaCataloguePhoneEvent(
        id = id.value,
        trigger =
            when (val current = trigger) {
                is Trigger.StageUnlocked -> JpaCatalogueTrigger(STAGE_UNLOCKED, current.stage.value, null)
                is Trigger.HintRevealed -> JpaCatalogueTrigger(HINT_REVEALED, current.stage.value, current.hint.value.toString())
                is Trigger.SolutionRevealed -> JpaCatalogueTrigger(SOLUTION_REVEALED, current.stage.value, null)
            },
        delaySeconds = delay.value.seconds,
        action =
            when (val current = action) {
                is PhoneAction.Message -> JpaCataloguePhoneAction(MESSAGE, current.sender.toDocument(), current.content.toDocument(), null)
                is PhoneAction.Call -> JpaCataloguePhoneAction(CALL, current.caller.toDocument(), null, current.recording.value)
            },
    )

private fun Sender.toDocument(): JpaCatalogueSender =
    when (this) {
        is Sender.Known -> JpaCatalogueSender(KNOWN, character.value, null)
        is Sender.Unknown -> JpaCatalogueSender(UNKNOWN, null, label.value)
    }

private fun MessageContent.toDocument(): JpaCatalogueMessageContent =
    when (this) {
        is MessageContent.Text -> JpaCatalogueMessageContent(TEXT, text.value, null)
        is MessageContent.Image -> JpaCatalogueMessageContent(IMAGE, null, key.value)
        is MessageContent.VoiceNote -> JpaCatalogueMessageContent(VOICE_NOTE, null, key.value)
    }

fun JpaCatalogueCase.toDomain(): CatalogueCase {
    fun invalid(field: String): () -> Throwable = { IllegalStateException("Stored catalogue case $id has an invalid $field") }

    fun <T> T?.required(field: String): T = this ?: throw invalid(field)()

    fun stageId(raw: String, field: String) = StageId.createOrElse(raw, invalid(field))

    fun characterId(raw: String, field: String) = CharacterId.createOrElse(raw, invalid(field))

    fun objectKey(raw: String, field: String) = ObjectKey.createOrElse(raw, invalid(field))

    fun sender(raw: JpaCatalogueSender, field: String): Sender =
        when (raw.type) {
            KNOWN -> Sender.Known(characterId(raw.character.required("$field.character"), "$field.character"))
            UNKNOWN -> Sender.Unknown(SenderLabel.createOrElse(raw.label.required("$field.label"), invalid("$field.label")))
            else -> throw invalid("$field.type")()
        }

    fun content(raw: JpaCatalogueMessageContent, field: String): MessageContent =
        when (raw.type) {
            TEXT -> MessageContent.Text(MessageText.createOrElse(raw.text.required("$field.text"), invalid("$field.text")))
            IMAGE -> MessageContent.Image(objectKey(raw.key.required("$field.key"), "$field.key"))
            VOICE_NOTE -> MessageContent.VoiceNote(objectKey(raw.key.required("$field.key"), "$field.key"))
            else -> throw invalid("$field.type")()
        }

    fun challenge(raw: JpaCatalogueChallenge, field: String): Challenge =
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

    fun trigger(raw: JpaCatalogueTrigger, field: String): Trigger =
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

    fun action(raw: JpaCataloguePhoneAction, field: String): PhoneAction =
        when (raw.type) {
            MESSAGE ->
                PhoneAction.Message(sender(raw.sender, "$field.sender"), content(raw.content.required("$field.content"), "$field.content"))
            CALL ->
                PhoneAction.Call(sender(raw.sender, "$field.sender"), objectKey(raw.recording.required("$field.recording"), "$field.recording"))
            else -> throw invalid("$field.type")()
        }

    fun restoredAvailability(): Availability =
        when (availability) {
            DRAFT ->
                if (liveSince == null && deletedAt == null) Availability.Draft else throw invalid("availability")()
            LIVE ->
                if (deletedAt == null) {
                    Availability.Live(liveSince.required("liveSince").atOffset(ZoneOffset.UTC))
                } else {
                    throw invalid("availability")()
                }
            DELETED ->
                if (liveSince == null) {
                    Availability.Deleted(deletedAt.required("deletedAt").atOffset(ZoneOffset.UTC))
                } else {
                    throw invalid("availability")()
                }
            else -> throw invalid("availability")()
        }

    return CatalogueCase.restore(
        id = CatalogueCaseId.createOrElse(id, invalid("id")),
        caseReference = CaseReference.createOrElse(caseReference, invalid("caseReference")),
        price =
            Price.createOrElse(
                price.amountMinor,
                CurrencyCode.createOrElse(price.currency, invalid("price.currency")),
                invalid("price.amountMinor"),
            ),
        title = CaseTitle.createOrElse(title, invalid("title")),
        genre = Genre.createOrElse(genre, invalid("genre")),
        difficulty = Difficulty.createOrElse(difficulty, invalid("difficulty")),
        players = PlayerCount.createOrElse(players.min, players.max, invalid("players")),
        duration = EstimatedDuration.createOrElse(durationMinutes, invalid("durationMinutes")),
        synopsis = Synopsis.createOrElse(synopsis, invalid("synopsis")),
        intro =
            Intro(
                id = stageId(intro.id, "intro.id"),
                title = StageTitle.createOrElse(intro.title, invalid("intro.title")),
            ),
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
        availability = restoredAvailability(),
    )
}
