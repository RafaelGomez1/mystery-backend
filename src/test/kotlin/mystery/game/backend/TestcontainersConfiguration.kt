package mystery.game.backend

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.mongodb.MongoDBContainer
import org.testcontainers.utility.DockerImageName

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    fun mongoDbContainer(): MongoDBContainer = SharedMongoDbContainer.instance
}

object SharedMongoDbContainer {
    val instance: MongoDBContainer = KeepAliveMongoDbContainer()
}

// One container serves every Spring context of the test JVM: a closing or evicted context must not stop it.
// Testcontainers' Ryuk removes it when the JVM exits.
private class KeepAliveMongoDbContainer : MongoDBContainer(DockerImageName.parse("mongo:8.0")) {
    init {
        withReplicaSet()
    }

    override fun stop() = Unit
}
