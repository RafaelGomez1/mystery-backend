package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.CurrencyCode
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCurrency
import mystery.game.backend.cases.catalogue.domain.exception.InvalidPrice
import mystery.game.backend.shared.casecontent.CaseTitle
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
        return creator(
            price,
            title,
            parser.stages(command.stages),
            parser.characters(command.characters),
            parser.phoneEvents(command.phoneEvents),
        )
    }
}
