package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.shared.mother.TestFaker

object DocumentMother {
    fun random(): Document = of(ByteArray(TestFaker.faker.random.nextInt(1..64)) { TestFaker.faker.random.nextInt(0..255).toByte() })

    fun mp4(size: Int = TestFaker.faker.random.nextInt(16..64)): Document = of(mp4Bytes(size))

    fun mp4Bytes(size: Int): ByteArray = ByteArray(size).also { MP4_HEADER.copyInto(it) }

    fun of(bytes: ByteArray): Document = Document.createOrElse(bytes) { error("Invalid test document") }

    private val MP4_HEADER = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
}
