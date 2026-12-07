package mystery.game.backend.investigation.members.infrastructure.database

import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.MemberTokenHash
import mystery.game.backend.shared.id.InvestigationId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "members")
data class JpaMember(
    @Id val id: String,
    @Indexed val investigationId: String,
    val role: String,
    val detectiveName: String?,
    @Indexed(unique = true, sparse = true) val detectiveKey: String?,
    @Indexed(unique = true, sparse = true) val leadKey: String?,
    @Indexed(unique = true, sparse = true) val displayKey: String?,
    @Indexed(unique = true) val tokenHash: String,
    val registeredAt: Instant,
)

internal fun detectiveKeyOf(
    investigationId: InvestigationId,
    name: DetectiveName,
): String = "${investigationId.value}:${name.value}"

internal fun displayKeyOf(investigationId: InvestigationId): String = investigationId.value.toString()

internal fun leadKeyOf(investigationId: InvestigationId): String = investigationId.value.toString()

private enum class StoredRole { LEAD, DISPLAY, DETECTIVE }

fun Member.toDocument(): JpaMember =
    when (val current = role) {
        is MemberRole.Lead ->
            JpaMember(
                id = id.value.toString(),
                investigationId = investigationId.value.toString(),
                role = StoredRole.LEAD.name,
                detectiveName = null,
                detectiveKey = null,
                leadKey = leadKeyOf(investigationId),
                displayKey = null,
                tokenHash = tokenHash.value,
                registeredAt = registeredAt.toInstant(),
            )
        is MemberRole.Display ->
            JpaMember(
                id = id.value.toString(),
                investigationId = investigationId.value.toString(),
                role = StoredRole.DISPLAY.name,
                detectiveName = null,
                detectiveKey = null,
                leadKey = null,
                displayKey = displayKeyOf(investigationId),
                tokenHash = tokenHash.value,
                registeredAt = registeredAt.toInstant(),
            )
        is MemberRole.Detective ->
            JpaMember(
                id = id.value.toString(),
                investigationId = investigationId.value.toString(),
                role = StoredRole.DETECTIVE.name,
                detectiveName = current.name.value,
                detectiveKey = detectiveKeyOf(investigationId, current.name),
                leadKey = null,
                displayKey = null,
                tokenHash = tokenHash.value,
                registeredAt = registeredAt.toInstant(),
            )
    }

fun JpaMember.toDomain(): Member {
    val storedRole =
        StoredRole.entries.firstOrNull { it.name == role }
            ?: throw IllegalStateException("Stored member $id has an unknown role: $role")
    return Member.restore(
        id = MemberId.createOrElse(id) { IllegalStateException("Stored member has an invalid id: $id") },
        investigationId =
            InvestigationId.createOrElse(investigationId) {
                IllegalStateException("Stored member $id has an invalid investigationId: $investigationId")
            },
        role =
            when (storedRole) {
                StoredRole.LEAD -> MemberRole.Lead
                StoredRole.DISPLAY -> MemberRole.Display
                StoredRole.DETECTIVE -> MemberRole.Detective(detectiveNameOrFail())
            },
        tokenHash = MemberTokenHash.createOrElse(tokenHash) { IllegalStateException("Stored member $id has an invalid token hash") },
        registeredAt = registeredAt.atOffset(ZoneOffset.UTC),
    )
}

private fun JpaMember.detectiveNameOrFail(): DetectiveName {
    val stored = detectiveName ?: throw IllegalStateException("Stored detective $id has no name")
    return DetectiveName.createOrElse(stored) { IllegalStateException("Stored detective $id has an invalid name: $stored") }
}
