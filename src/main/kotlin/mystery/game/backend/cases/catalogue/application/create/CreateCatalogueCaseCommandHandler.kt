package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.CurrencyCode
import mystery.game.backend.cases.catalogue.domain.Difficulty
import mystery.game.backend.cases.catalogue.domain.PlayerCount
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.cases.catalogue.domain.Synopsis
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCurrency
import mystery.game.backend.cases.catalogue.domain.exception.InvalidPrice
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.id.IdGenerator

class CreateCatalogueCaseCommandHandler(
    repository: CatalogueCaseRepository,
    referenceGenerator: CaseReferenceGenerator,
    idGenerator: IdGenerator,
) {
    private val creator = CatalogueCaseCreator(repository, referenceGenerator, idGenerator)
    private val parser = CaseParser()

    suspend fun handle(command: CreateCatalogueCaseCommand): CreateCatalogueCaseResult {
        val currency = CurrencyCode.createOrElse(command.price.currency) { InvalidCurrency(command.price.currency) }
        val price = Price.createOrElse(command.price.amountMinor, currency) { InvalidPrice(command.price.amountMinor) }
        val title = CaseTitle.createOrElse(command.title) { InvalidCaseContent("title") }
        val genre = Genre.createOrElse(command.genre) { InvalidCaseContent("genre") }
        val difficulty = Difficulty.createOrElse(command.difficulty) { InvalidCaseContent("difficulty") }
        val players = PlayerCount.createOrElse(command.players.min, command.players.max) { InvalidCaseContent("players") }
        val duration = EstimatedDuration.createOrElse(command.durationMinutes) { InvalidCaseContent("durationMinutes") }
        val synopsis = Synopsis.createOrElse(command.synopsis) { InvalidCaseContent("synopsis") }
        return creator(
            price,
            title,
            genre,
            difficulty,
            players,
            duration,
            synopsis,
            parser.intro(command.intro),
            parser.stages(command.stages),
            parser.characters(command.characters),
            parser.phoneEvents(command.phoneEvents),
        )
    }
}
