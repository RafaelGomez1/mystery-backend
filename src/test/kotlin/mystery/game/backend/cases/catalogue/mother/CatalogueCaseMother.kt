package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.mother.CaseContentMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.TestFaker
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

object CatalogueCaseMother {
    private const val FROM_EPOCH_MILLIS = 1_577_836_800_000L
    private const val TO_EPOCH_MILLIS = 1_893_456_000_000L

    fun random(
        id: CatalogueCaseId = CatalogueCaseIdMother.random(),
        caseReference: CaseReference = CaseReferenceMother.random(),
        price: Price = PriceMother.random(),
        title: CaseTitle = CaseTitleMother.random(),
        characters: List<Character> = CaseContentMother.characters(),
        stages: List<Stage> = CaseContentMother.stages(characters),
        phoneEvents: List<PhoneEvent> = CaseContentMother.phoneEvents(stages, characters),
        availability: Availability = Availability.Draft,
    ): CatalogueCase {
        val draft =
            CatalogueCase.create(
                id = id,
                caseReference = caseReference,
                price = price,
                title = title,
                stages = stages,
                characters = characters,
                phoneEvents = phoneEvents,
            )
        return when (availability) {
            is Availability.Draft -> draft
            is Availability.Live -> draft.publish(availability.since)
            is Availability.Deleted -> draft.delete(availability.at)
        }
    }

    fun draft(
        id: CatalogueCaseId = CatalogueCaseIdMother.random(),
        caseReference: CaseReference = CaseReferenceMother.random(),
        price: Price = PriceMother.random(),
        title: CaseTitle = CaseTitleMother.random(),
        characters: List<Character> = CaseContentMother.characters(),
        stages: List<Stage> = CaseContentMother.stages(characters),
        phoneEvents: List<PhoneEvent> = CaseContentMother.phoneEvents(stages, characters),
    ): CatalogueCase = random(id, caseReference, price, title, characters, stages, phoneEvents, Availability.Draft)

    fun live(
        id: CatalogueCaseId = CatalogueCaseIdMother.random(),
        caseReference: CaseReference = CaseReferenceMother.random(),
        price: Price = PriceMother.random(),
        title: CaseTitle = CaseTitleMother.random(),
        characters: List<Character> = CaseContentMother.characters(),
        stages: List<Stage> = CaseContentMother.stages(characters),
        phoneEvents: List<PhoneEvent> = CaseContentMother.phoneEvents(stages, characters),
        since: OffsetDateTime = randomInstant(),
    ): CatalogueCase = random(id, caseReference, price, title, characters, stages, phoneEvents, Availability.Live(since))

    fun deleted(
        id: CatalogueCaseId = CatalogueCaseIdMother.random(),
        caseReference: CaseReference = CaseReferenceMother.random(),
        price: Price = PriceMother.random(),
        title: CaseTitle = CaseTitleMother.random(),
        characters: List<Character> = CaseContentMother.characters(),
        stages: List<Stage> = CaseContentMother.stages(characters),
        phoneEvents: List<PhoneEvent> = CaseContentMother.phoneEvents(stages, characters),
        at: OffsetDateTime = randomInstant(),
    ): CatalogueCase = random(id, caseReference, price, title, characters, stages, phoneEvents, Availability.Deleted(at))

    fun randomInstant(): OffsetDateTime =
        OffsetDateTime.ofInstant(
            Instant.ofEpochMilli(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS)),
            ZoneOffset.UTC,
        )
}
