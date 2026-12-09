package mystery.game.backend.cases.document.application.store

class StoreDocumentCommand(
    val catalogueCaseId: String,
    val kind: String,
    val targetId: String?,
    val content: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is StoreDocumentCommand &&
            catalogueCaseId == other.catalogueCaseId &&
            kind == other.kind &&
            targetId == other.targetId &&
            content.contentEquals(other.content)

    override fun hashCode(): Int = listOf(catalogueCaseId, kind, targetId, content.contentHashCode()).hashCode()

    override fun toString(): String = "StoreDocumentCommand(catalogueCaseId=$catalogueCaseId, kind=$kind, targetId=$targetId, bytes=${content.size})"
}
