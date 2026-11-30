package ai.opencode.feature.session

import ai.opencode.core.log.AppLog
import ai.opencode.core.store.Effect
import ai.opencode.core.store.Reduced
import ai.opencode.core.store.cancellable
import ai.opencode.feature.session.SessionFeature.Action
import ai.opencode.feature.session.SessionFeature.CancelID
import ai.opencode.feature.session.SessionFeature.State
import ai.opencode.server.OpenCodeClientError
import ai.opencode.server.model.OpenCodeFeatureFlags

// The server's feature flags for the session's folder, as the desktop reads them: asked for when the
// session opens or moves, again on reconnect and on `config.updated`. `location.shutdown` only marks
// them stale, since asking would boot the location again; a reconnect skips a stale one.

/** The server's `full_codemode` flag for the session's folder: off until it loads. */
val State.isFullCodeMode: Boolean get() = featureFlags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, session?.directory)

/** Asks for the session folder's flags; a reconnect skips a folder whose location shut down. */
internal fun SessionFeature.syncFeatureFlags(state: State, isReconnect: Boolean = false): Reduced<State, Action> {
    val directory = state.session?.directory ?: return Reduced(state)
    if (isReconnect && !state.featureFlags.refreshesOnReconnect(directory)) return Reduced(state)
    val flags = state.featureFlags.syncing(directory)
    val next = if (flags == state.featureFlags) state else state.copy(featureFlags = flags)
    return Reduced(next, fetchFeatureFlags(next, directory))
}

private fun SessionFeature.fetchFeatureFlags(state: State, directory: String): Effect<Action> {
    val client = openCodeClient
    val server = state.server
    val asked = state.featureFlags.canonical(directory)
    return Effect.run<Action> { send ->
        try {
            send(Action.FeatureFlagsResponse(directory, client.featureFlags(server, asked)))
        } catch (error: OpenCodeClientError) {
            AppLog.network.notice { "Couldn’t load feature flags: ${error.logSummary}" }
        }
    }.cancellable(CancelID.FeatureFlags, cancelInFlight = true)
}

/** Whether [directory] is the session's folder, by the server's name for either. */
private fun State.isSessionLocation(directory: String): Boolean {
    val own = session?.directory ?: return false
    return featureFlags.canonical(own) == featureFlags.canonical(directory)
}

internal fun SessionFeature.reduceFeatureFlags(state: State, action: Action): Reduced<State, Action>? = when (action) {
    is Action.FeatureFlagsRequested -> syncFeatureFlags(state, action.isReconnect)

    is Action.FeatureFlagsResponse -> {
        val flags = state.featureFlags.loaded(action.directory, action.flags)
        Reduced(if (flags == state.featureFlags) state else state.copy(featureFlags = flags))
    }

    is Action.ConfigChanged ->
        if (!state.isSessionLocation(action.directory)) {
            Reduced(state)
        } else {
            val (flags, refetches) = state.featureFlags.configChanged(action.directory)
            val next = if (flags == state.featureFlags) state else state.copy(featureFlags = flags)
            val directory = next.session?.directory
            Reduced(next, if (refetches && directory != null) fetchFeatureFlags(next, directory) else Effect.none())
        }

    is Action.LocationShutDown ->
        if (!state.isSessionLocation(action.directory)) {
            Reduced(state)
        } else {
            val flags = state.featureFlags.shutDown(action.directory)
            Reduced(if (flags == state.featureFlags) state else state.copy(featureFlags = flags))
        }

    else -> null
}
