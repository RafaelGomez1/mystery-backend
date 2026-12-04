package mystery.game.backend.cases.document.mother

import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.shared.mother.TestFaker

object DocumentKindMother {
    fun cover(): DocumentKind = DocumentKind.Cover

    fun character(): DocumentKind = DocumentKind.Character

    fun evidence(): DocumentKind = DocumentKind.Evidence

    fun phone(): DocumentKind = DocumentKind.Phone

    fun random(): DocumentKind =
        when (TestFaker.faker.random.nextInt(0..3)) {
            0 -> cover()
            1 -> character()
            2 -> evidence()
            else -> phone()
        }

    fun of(raw: String): DocumentKind = DocumentKind.createOrElse(raw) { error("Invalid test document kind: $raw") }
}
