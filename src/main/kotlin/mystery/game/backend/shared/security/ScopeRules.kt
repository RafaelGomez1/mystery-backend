package mystery.game.backend.shared.security

import mystery.game.backend.shared.rest.API_PREFIX
import org.springframework.http.HttpMethod

enum class Caller { USER, ADMIN }

data class ScopeRule(
    val method: HttpMethod,
    val pattern: String,
    val scope: String,
    val callers: Set<Caller> = setOf(Caller.USER),
) {
    val methods: List<HttpMethod> = if (method == HttpMethod.GET) listOf(HttpMethod.GET, HttpMethod.HEAD) else listOf(method)
}

private const val CASES_PATH = "$API_PREFIX/cases"
private const val CATALOGUE_CASES_PATH = "$API_PREFIX/catalogue/cases"
private const val CATALOGUE_DOCUMENTS_PATH = "$CATALOGUE_CASES_PATH/*/documents"
internal const val INVESTIGATIONS_PATH = "$API_PREFIX/investigations"
internal const val MEMBERS_PATH = "$INVESTIGATIONS_PATH/*/members"
private const val BOARD_NOTES_PATH = "$INVESTIGATIONS_PATH/*/board/notes"

val SCOPE_RULES =
    listOf(
        ScopeRule(HttpMethod.GET, CASES_PATH, "cases:search"),
        ScopeRule(HttpMethod.POST, CATALOGUE_CASES_PATH, "catalogue:create", setOf(Caller.ADMIN)),
        ScopeRule(HttpMethod.GET, CATALOGUE_CASES_PATH, "catalogue:search", setOf(Caller.USER, Caller.ADMIN)),
        ScopeRule(HttpMethod.POST, "$CATALOGUE_CASES_PATH/*/publish", "catalogue:publish", setOf(Caller.ADMIN)),
        ScopeRule(HttpMethod.POST, "$CATALOGUE_CASES_PATH/*/purchase", "catalogue:purchase"),
        ScopeRule(HttpMethod.GET, "$CATALOGUE_CASES_PATH/*", "catalogue:find"),
        ScopeRule(HttpMethod.DELETE, "$CATALOGUE_CASES_PATH/*", "catalogue:delete", setOf(Caller.ADMIN)),
        ScopeRule(HttpMethod.POST, CATALOGUE_DOCUMENTS_PATH, "documents:store", setOf(Caller.ADMIN)),
        ScopeRule(HttpMethod.DELETE, CATALOGUE_DOCUMENTS_PATH, "documents:delete", setOf(Caller.ADMIN)),
        ScopeRule(HttpMethod.POST, INVESTIGATIONS_PATH, "investigations:create"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/abandon", "investigations:abandon"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/solve", "investigations:solve"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/accusation/start", "investigations:start-accusation"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/intro/start", "investigations:start-intro"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/hints/*/reveal", "investigations:reveal-hint"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/reveal", "investigations:reveal-solution"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/unlock", "investigations:unlock-next-stage"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/invite-code", "investigations:issue-invite-code"),
        ScopeRule(HttpMethod.POST, "$MEMBERS_PATH/lead", "members:register-lead"),
        ScopeRule(HttpMethod.DELETE, "$MEMBERS_PATH/*", "members:remove"),
        ScopeRule(HttpMethod.POST, BOARD_NOTES_PATH, "board:add-note"),
        ScopeRule(HttpMethod.PATCH, "$BOARD_NOTES_PATH/*", "board:edit-note"),
        ScopeRule(HttpMethod.DELETE, "$BOARD_NOTES_PATH/*", "board:remove-note"),
    )

val ADMIN_SCOPE_RULES = SCOPE_RULES.filter { Caller.ADMIN in it.callers }
