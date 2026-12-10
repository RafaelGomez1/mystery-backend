package mystery.game.backend.shared.database

import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.cases.cases.infrastructure.database.MongoCaseRepository
import mystery.game.backend.cases.catalogue.infrastructure.database.MongoCatalogueCaseRepository
import mystery.game.backend.investigation.board.infrastructure.database.MongoBoardRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.members.infrastructure.database.MongoMemberRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.user.user.infrastructure.database.MongoUserRepository
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoBoardRepository::class,
    MongoInvestigationRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoDelayedEventRepository::class,
    MongoPhoneRepository::class,
    MongoUserRepository::class,
    MongoCaseRepository::class,
    MongoCatalogueCaseRepository::class,
    MongoMemberRepository::class,
)
abstract class AbstractMongoAdapterTest
