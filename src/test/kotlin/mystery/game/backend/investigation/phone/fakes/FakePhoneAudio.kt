package mystery.game.backend.investigation.phone.fakes

import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.investigation.phone.domain.PhoneAudio
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FakePhoneAudio : PhoneAudio {
    private val urlsByCase = mutableMapOf<Pair<UserId, CaseId>, Map<PhoneEventId, AudioUrl>>()
    private val errors = mutableListOf<Throwable>()
    private val requests = mutableListOf<List<PhoneEventId>>()

    fun withAudio(
        ownerId: UserId,
        caseId: CaseId,
        urls: Map<PhoneEventId, AudioUrl>,
    ) {
        urlsByCase[ownerId to caseId] = urls
    }

    fun shouldFailWith(error: Throwable) {
        errors += error
    }

    override suspend fun urlsOf(
        caseId: CaseId,
        ownerId: UserId,
        phoneEventIds: List<PhoneEventId>,
    ): Map<PhoneEventId, AudioUrl>? {
        requests += phoneEventIds
        if (errors.isNotEmpty()) throw errors.removeAt(0)
        val declared = urlsByCase[ownerId to caseId] ?: return null
        return declared.filterKeys { it in phoneEventIds }
    }

    fun assertRequestedOnly(ids: Set<PhoneEventId>) {
        check(requests.isNotEmpty()) { "the audio port was never asked" }
        assertEquals(ids, requests.last().toSet())
        assertEquals(ids.size, requests.last().size)
    }

    fun assertNotCalled() {
        assertTrue(requests.isEmpty(), "the audio port was asked for ${requests.flatten()}")
    }

    fun resetFake() {
        requests.clear()
        urlsByCase.clear()
        errors.clear()
    }
}
