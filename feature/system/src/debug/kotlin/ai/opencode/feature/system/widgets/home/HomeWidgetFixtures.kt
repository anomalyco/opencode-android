package ai.opencode.feature.system.widgets.home

import ai.opencode.feature.system.notifications.PushMessage

/** The lab's saved widget data, by name. */
internal object HomeWidgetFixtures {
    private const val SERVER = "lab"
    private const val REF = "lab-ref"
    private const val MINUTE = 60_000L

    fun named(name: String?): HomeWidgetData? {
        val now = System.currentTimeMillis()
        return when (name) {
            "unpaired" -> HomeWidgetData()
            "empty" -> data(HomeWidgetData.Server(syncedAt = now))
            "busy" -> data(HomeWidgetData.Server(sessions(now), listOf(permission(now), question(now)), syncedAt = now))
            "question" -> data(HomeWidgetData.Server(sessions(now), listOf(question(now)), syncedAt = now))
            "stale" -> data(HomeWidgetData.Server(sessions(now), listOf(permission(now)), syncedAt = now - 20 * MINUTE))
            "caught-up" -> data(
                HomeWidgetData.Server(
                    sessions(now).filter { it.status != HomeWidgetData.Status.NeedsInput },
                    syncedAt = now,
                ),
            )
            "offline" -> data(HomeWidgetData.Server(sessions(now), listOf(permission(now)), syncedAt = now - 20 * MINUTE, refreshFailedAt = now))
            "single" -> data(HomeWidgetData.Server(sessions(now).filter { it.id == "ses_physics" }, syncedAt = now))
            "mockup" -> data(HomeWidgetData.Server(mockup(now), listOf(permission(now).let { it.copy(message = it.message.copy(sessionID = "ses_swipe")) }), syncedAt = now))
            else -> null
        }
    }

    private fun data(server: HomeWidgetData.Server) = HomeWidgetData(currentServerKey = SERVER, servers = mapOf(SERVER to server))

    private fun sessions(now: Long): List<HomeWidgetData.Session> = listOf(
        session("ses_checkout", "Fix checkout rounding", "storefront", 0xFFEE7330, 0xFF723D22, HomeWidgetData.Status.NeedsInput, now - MINUTE),
        session("ses_branch", "Release notes for 2.4", "opencode", 0xFF3250DF, 0xFF263FA9, HomeWidgetData.Status.NeedsInput, now - 3 * MINUTE),
        session("ses_physics", "Catch Up card physics", "opencode-android", 0xFF2EAF5A, 0xFF196130, HomeWidgetData.Status.Working, now - 2 * MINUTE),
        session("ses_readme", "Tidy the README", "opencode", 0xFF3250DF, 0xFF263FA9, HomeWidgetData.Status.Unread, now - 4 * MINUTE),
        session("ses_webhooks", "Migrate the billing webhooks to the new queue and retire the old worker", "storefront", 0xFFEE7330, 0xFF723D22, HomeWidgetData.Status.Failed, now - 26 * MINUTE),
        session("ses_docs", "Port the push spec notes", null, null, null, HomeWidgetData.Status.Idle, now - 62 * MINUTE),
        session("ses_old", "Rename the theme tokens", "console", 0xFF623BE2, 0xFF361F83, HomeWidgetData.Status.Idle, now - 26 * 60 * MINUTE),
    )

    /** The sessions in issue #287's Sessions mockup. */
    private fun mockup(now: Long): List<HomeWidgetData.Session> = listOf(
        session("ses_swipe", "Port Catch Up swipe physics", "android", 0xFF623BE2, 0xFF623BE2, HomeWidgetData.Status.NeedsInput, now - MINUTE),
        session("ses_cart", "Fix cart total rounding", "storefront", 0xFFEE7330, 0xFFEE7330, HomeWidgetData.Status.Working, now - 2 * MINUTE),
        session("ses_sse", "Triage flaky SSE reconnect", "opencode", 0xFF3250DF, 0xFF3250DF, HomeWidgetData.Status.Unread, now - 4 * MINUTE),
        session("ses_notes", "Draft 2.4 release notes", "docs", 0xFF1A9CC2, 0xFF1A9CC2, HomeWidgetData.Status.Idle, now - 60 * MINUTE),
    )

    private fun session(
        id: String, title: String, project: String?, light: Long?, dark: Long?, status: HomeWidgetData.Status, updatedAt: Long,
    ) = HomeWidgetData.Session(id, title, project, light?.toInt(), dark?.toInt(), status, updatedAt)

    private fun permission(now: Long) = HomeWidgetData.Request(
        key = "$REF:per_push",
        ref = REF,
        message = PushMessage(
            version = 1, type = "permission", id = "per_push", time = now - MINUTE, sessionID = "ses_checkout",
            directory = "/work/storefront", title = "Fix checkout rounding", body = "Needs permission: shell",
            permission = PushMessage.Permission(
                requestID = "per_push", replySessionID = "ses_checkout", action = "shell",
                resources = listOf("git push origin catch-up-physics"), decisions = listOf("once", "always", "reject"),
            ),
        ),
    )

    private fun question(now: Long) = HomeWidgetData.Request(
        key = "$REF:frm_branch",
        ref = REF,
        message = PushMessage(
            version = 1, type = "form", id = "frm_branch", time = now - 3 * MINUTE, sessionID = "ses_branch",
            directory = "/work/opencode", title = "Release notes for 2.4", body = "Which branch should I base this on?",
            form = PushMessage.Form(
                formID = "frm_branch", replySessionID = "ses_branch", fieldCount = 1, inlineReply = true,
                fields = listOf(
                    PushMessage.Field(
                        key = "branch", type = "string", title = "Which branch should I base this on?", custom = true,
                        options = listOf(PushMessage.Option("dev"), PushMessage.Option("release/2.4")),
                    ),
                ),
            ),
        ),
    )
}
