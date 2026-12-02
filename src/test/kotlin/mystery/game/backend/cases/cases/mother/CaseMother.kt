package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.CaseTitle
import mystery.game.backend.cases.cases.domain.Character
import mystery.game.backend.cases.cases.domain.PhoneEvent
import mystery.game.backend.cases.cases.domain.PurchaseId
import mystery.game.backend.cases.cases.domain.Stage
import mystery.game.backend.cases.cases.domain.Trigger
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.TestFaker
import mystery.game.backend.shared.mother.UserIdMother
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

object CaseMother {
    private const val FROM_EPOCH_MILLIS = 1_577_836_800_000L
    private const val TO_EPOCH_MILLIS = 1_893_456_000_000L

    fun random(
        id: CaseId = CaseIdMother.random(),
        caseReference: CaseReference = CaseReferenceMother.random(),
        ownerId: UserId = UserIdMother.random(),
        purchaseId: PurchaseId = PurchaseIdMother.random(),
        purchasedAt: OffsetDateTime = randomPurchasedAt(),
        title: CaseTitle = CaseTitleMother.random(),
        characters: List<Character> = CharacterMother.distinct(3),
        stages: List<Stage> = StageMother.distinct(3, characters.first().id),
        phoneEvents: List<PhoneEvent> = defaultPhoneEvents(stages, characters),
    ): Case =
        Case.create(
            id = id,
            caseReference = caseReference,
            ownerId = ownerId,
            purchaseId = purchaseId,
            purchasedAt = purchasedAt,
            now = purchasedAt,
            title = title,
            stages = stages,
            characters = characters,
            phoneEvents = phoneEvents,
        )

    fun randomPurchasedAt(): OffsetDateTime =
        OffsetDateTime.ofInstant(
            Instant.ofEpochMilli(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS)),
            ZoneOffset.UTC,
        )

    private fun defaultPhoneEvents(
        stages: List<Stage>,
        characters: List<Character>,
    ): List<PhoneEvent> =
        listOf(
            PhoneEventMother.random(
                id = PhoneEventIdMother.of("event-1"),
                trigger = Trigger.StageUnlocked(stages.first().id),
                action = PhoneActionMother.textMessage(sender = SenderMother.known(characters.first().id)),
            ),
            PhoneEventMother.random(
                id = PhoneEventIdMother.of("event-2"),
                trigger = Trigger.SolutionRevealed(stages.first().id),
                action = PhoneActionMother.call(caller = SenderMother.unknown()),
            ),
        )
}
