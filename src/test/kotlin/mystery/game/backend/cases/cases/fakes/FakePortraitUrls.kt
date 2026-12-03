package mystery.game.backend.cases.cases.fakes

import mystery.game.backend.cases.cases.domain.ObjectKey
import mystery.game.backend.cases.cases.domain.PortraitUrl
import mystery.game.backend.cases.cases.domain.PortraitUrls

class FakePortraitUrls : PortraitUrls {
    override suspend fun urlOf(portrait: ObjectKey): PortraitUrl = urlFor(portrait)

    companion object {
        fun urlFor(portrait: ObjectKey): PortraitUrl = PortraitUrl.createOrElse("https://fake.test/${portrait.value}") { error("invalid") }
    }
}
