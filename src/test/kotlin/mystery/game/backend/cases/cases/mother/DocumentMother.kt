package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.shared.mother.TestFaker

object DocumentMother {
    fun random(): Document = of(ByteArray(TestFaker.faker.random.nextInt(1..64)) { TestFaker.faker.random.nextInt(0..255).toByte() })

    fun of(bytes: ByteArray): Document = Document.createOrElse(bytes) { error("Invalid test document") }
}
