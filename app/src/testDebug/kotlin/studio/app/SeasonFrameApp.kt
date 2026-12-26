package studio.app

import studio.apps.chat.timeline.RenderedFallbacks

internal class SeasonFrameApp :
    FrameApp(),
    RenderedFallbackOwner {
    override val renderedFallbacks = RenderedFallbacks()
    private var mounted = false
    private var reported = false

    override fun renderedFallbacksMounted() {
        mounted = true
    }

    fun reportRenderedFallbacks() {
        check(mounted) { "The season fallback collector was never mounted" }
        check(!reported) { "The season fallback count was already reported" }
        reported = true
        // Snapshot membership includes playback, episode, row, lane and original wire kind.
        val uses = renderedFallbacks.snapshot()
        check(uses.all { it.episode in FIRST..SEASON_LENGTH && it.kind in allowedKinds[it.lane].orEmpty() }) {
            "Unreviewed fallback route"
        }
        val counts =
            allowedKinds.keys.associateWith { lane ->
                val rows = uses.filter { it.lane == lane }
                rows.groupingBy { it.kind }.eachCount().toSortedMap()
            }
        System.out.appendLine("renderedFallbacks=${uses.size} renderedFallbacksByLaneAndKind=$counts")
    }
}

private const val FIRST = 1

// Only reviewed protocol kinds may reach the runner's output.
private val allowedKinds =
    mapOf(
        "body" to setOf("photo", "voice"),
        "event" to
            setOf(
                "app.notice",
                "banners",
                "call.dialing",
                "call.ended",
                "call.missed",
                "card",
                "draft.deleted",
                "email",
                "group.added",
                "group.created",
                "group.joined",
                "group.left",
                "group.removed",
                "ledger.open",
                "ledger.synced",
                "msg.delayed",
                "msg.deleted",
                "msg.media",
                "msg.private",
                "perm.request",
                "presence.online",
                "presence.seen",
                "recorder.off",
                "recorder.on",
                "reminder",
                "ride.shared",
                "ride.update",
                "typing.start",
                "typing.stop",
            ),
    )
