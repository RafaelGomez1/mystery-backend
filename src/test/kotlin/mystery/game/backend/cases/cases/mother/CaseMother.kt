package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.CaseContentMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.shared.mother.IntroMother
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
        catalogueCaseId: CatalogueCaseId = CatalogueCaseIdMother.random(),
        ownerId: UserId = UserIdMother.random(),
        purchasedAt: OffsetDateTime = randomPurchasedAt(),
        title: CaseTitle = CaseTitleMother.random(),
        genre: Genre = GenreMother.random(),
        duration: EstimatedDuration = EstimatedDurationMother.random(),
        intro: Intro = IntroMother.random(),
        characters: List<Character> = CaseContentMother.characters(),
        stages: List<Stage> = CaseContentMother.stages(characters),
        phoneEvents: List<PhoneEvent> = CaseContentMother.phoneEvents(stages, characters),
    ): Case =
        Case.create(
            id = id,
            caseReference = caseReference,
            catalogueCaseId = catalogueCaseId,
            ownerId = ownerId,
            purchasedAt = purchasedAt,
            title = title,
            genre = genre,
            duration = duration,
            intro = intro,
            stages = stages,
            characters = characters,
            phoneEvents = phoneEvents,
        )

    fun randomPurchasedAt(): OffsetDateTime =
        OffsetDateTime.ofInstant(
            Instant.ofEpochMilli(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS)),
            ZoneOffset.UTC,
        )
}
