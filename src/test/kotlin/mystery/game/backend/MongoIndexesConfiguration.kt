package mystery.game.backend

import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.index.MongoPersistentEntityIndexResolver
import org.springframework.data.mongodb.core.mapping.Document
import org.springframework.data.mongodb.core.mapping.MongoMappingContext

@TestConfiguration(proxyBeanMethods = false)
class MongoIndexesConfiguration {

    // Spring Data builds indexes asynchronously and only logs a failure, so a test that saves data first can
    // race the build and make a unique index impossible to create. Building them here finishes before any test.
    @Bean
    fun mongoIndexesReady(
        template: ReactiveMongoTemplate,
        mappingContext: MongoMappingContext,
    ): SmartInitializingSingleton =
        SmartInitializingSingleton {
            val resolver = MongoPersistentEntityIndexResolver(mappingContext)
            mappingContext.persistentEntities
                .filter { it.isAnnotationPresent(Document::class.java) }
                .flatMap { resolver.resolveIndexFor(it.typeInformation) }
                .forEach { template.indexOps(it.collection).createIndex(it).block() }
        }
}
