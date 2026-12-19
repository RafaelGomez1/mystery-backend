package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.Difficulty
import mystery.game.backend.cases.catalogue.domain.ExistsCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.PlayerCount
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.cases.catalogue.domain.Synopsis
import mystery.game.backend.cases.catalogue.domain.exception.CaseReferenceAlreadyTaken
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.IdGenerator

private const val MAX_REFERENCE_ATTEMPTS = 5

class CatalogueCaseCreator(
    private val repository: CatalogueCaseRepository,
    private val referenceGenerator: CaseReferenceGenerator,
    private val idGenerator: IdGenerator,
) {
    suspend operator fun invoke(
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
    ): CreateCatalogueCaseResult {
        val case =
            CatalogueCase.create(
                id = CatalogueCaseId.from(idGenerator.generateId()),
                caseReference = freeReference(),
                price = price,
                title = title,
                genre = genre,
                difficulty = difficulty,
                players = players,
                duration = duration,
                synopsis = synopsis,
                intro = intro,
                stages = stages,
                characters = characters,
                phoneEvents = phoneEvents,
            )
        repository.save(case)
        return CreateCatalogueCaseResult(case.id, case.caseReference)
    }

    private suspend fun freeReference(): CaseReference {
        repeat(MAX_REFERENCE_ATTEMPTS) {
            val candidate = referenceGenerator.generate()
            if (!repository.exists(ExistsCatalogueCaseCriteria.ByReference(candidate))) return candidate
        }
        throw CaseReferenceAlreadyTaken()
    }
}
