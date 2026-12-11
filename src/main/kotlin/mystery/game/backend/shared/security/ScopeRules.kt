package mystery.game.backend.shared.security

import mystery.game.backend.shared.rest.API_PREFIX
import org.springframework.http.HttpMethod

data class ScopeRule(
    val method: HttpMethod,
    val pattern: String,
    val scope: String,
) {
    val methods: List<HttpMethod> = if (method == HttpMethod.GET) listOf(HttpMethod.GET, HttpMethod.HEAD) else listOf(method)
}

private const val CASES_PATH = "$API_PREFIX/cases"
private const val CATALOGUE_CASES_PATH = "$API_PREFIX/catalogue/cases"
internal const val INVESTIGATIONS_PATH = "$API_PREFIX/investigations"
internal const val MEMBERS_PATH = "$INVESTIGATIONS_PATH/*/members"
private const val BOARD_NOTES_PATH = "$INVESTIGATIONS_PATH/*/board/notes"

val SCOPE_RULES =
    listOf(
        ScopeRule(HttpMethod.POST, CASES_PATH, "cases:create"),
        ScopeRule(HttpMethod.GET, CASES_PATH, "cases:search"),
        ScopeRule(HttpMethod.POST, CATALOGUE_CASES_PATH, "catalogue:create"),
        ScopeRule(HttpMethod.GET, CATALOGUE_CASES_PATH, "catalogue:search"),
        ScopeRule(HttpMethod.GET, "$CATALOGUE_CASES_PATH/*", "catalogue:find"),
        ScopeRule(HttpMethod.POST, "$CATALOGUE_CASES_PATH/*/publish", "catalogue:publish"),
        ScopeRule(HttpMethod.DELETE, "$CATALOGUE_CASES_PATH/*", "catalogue:delete"),
        ScopeRule(HttpMethod.POST, INVESTIGATIONS_PATH, "investigations:create"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/abandon", "investigations:abandon"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/solve", "investigations:solve"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/accusation/start", "investigations:start-accusation"),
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
