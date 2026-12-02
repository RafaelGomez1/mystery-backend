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
internal const val INVESTIGATIONS_PATH = "$API_PREFIX/investigations"
internal const val MEMBERS_PATH = "$INVESTIGATIONS_PATH/*/members"

val SCOPE_RULES =
    listOf(
        ScopeRule(HttpMethod.GET, CASES_PATH, "cases:search"),
        ScopeRule(HttpMethod.POST, INVESTIGATIONS_PATH, "investigations:create"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/completion", "investigations:finish"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/hints/*/reveal", "investigations:reveal-hint"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/reveal", "investigations:reveal-solution"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/stages/*/unlock", "investigations:unlock-next-stage"),
        ScopeRule(HttpMethod.POST, "$INVESTIGATIONS_PATH/*/invite-code", "investigations:issue-invite-code"),
        ScopeRule(HttpMethod.POST, "$MEMBERS_PATH/lead", "members:register-lead"),
        ScopeRule(HttpMethod.GET, MEMBERS_PATH, "members:search"),
        ScopeRule(HttpMethod.DELETE, "$MEMBERS_PATH/*", "members:remove"),
    )
