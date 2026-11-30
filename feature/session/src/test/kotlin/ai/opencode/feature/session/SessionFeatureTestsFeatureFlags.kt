package ai.opencode.feature.session

import ai.opencode.feature.session.SessionFeature.Action
import ai.opencode.feature.session.SessionTestSupport.LockIsolated
import ai.opencode.feature.session.SessionTestSupport.increment
import ai.opencode.feature.session.SessionTestSupport.sessionTest
import ai.opencode.feature.session.SessionTestSupport.testSession
import ai.opencode.server.OpenCodeClient
import ai.opencode.server.model.OpenCodeFeatureFlags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The server's feature flags for the session's folder (OpenCode's `solid-flag.test.ts`). */
class SessionFeatureTestsFeatureFlags {
    private fun flags(enabled: Boolean, directory: String = "/project") = OpenCodeFeatureFlags(directory, mapOf("full_codemode" to enabled))

    @Test fun locationShutdownMarksFlagsStaleWithoutAskingAgainUntilConfigChanges() = sessionTest { h ->
        val asked = LockIsolated(0)
        val enabled = LockIsolated(true)
        val store = h.store(h.makeState(session = testSession())) {
            this[OpenCodeClient] = this[OpenCodeClient].copy(
                featureFlags = { _, directory ->
                    asked.increment()
                    flags(enabled.value, directory ?: "")
                },
            )
        }
        assertFalse("Off until the flags load", store.state.isFullCodeMode)

        store.send(Action.FeatureFlagsRequested())
        store.receive(Action.FeatureFlagsResponse("/project", flags(true))) {
            it.copy(featureFlags = it.featureFlags.loaded("/project", flags(true)))
        }
        assertTrue(store.state.isFullCodeMode)

        enabled.setValue(false)
        store.send(Action.LocationShutDown("/project")) { it.copy(featureFlags = it.featureFlags.shutDown("/project")) }
        store.send(Action.FeatureFlagsRequested(isReconnect = true))
        assertEquals("A reconnect doesn't boot a location that shut down", 1, asked.value)
        assertTrue("The last value stays", store.state.isFullCodeMode)

        store.send(Action.ConfigChanged("/project")) { it.copy(featureFlags = it.featureFlags.syncing("/project")) }
        store.receive(Action.FeatureFlagsResponse("/project", flags(false))) {
            it.copy(featureFlags = it.featureFlags.loaded("/project", flags(false)))
        }
        assertEquals(2, asked.value)
        assertFalse(store.state.isFullCodeMode)

        store.send(Action.FeatureFlagsRequested(isReconnect = true))
        store.receive(Action.FeatureFlagsResponse("/project", flags(false)))
        assertEquals("An awake location is asked again on reconnect", 3, asked.value)
    }

    @Test fun anotherLocationsEventsChangeNothing() = sessionTest { h ->
        val asked = LockIsolated(0)
        val store = h.store(h.makeState(session = testSession())) {
            this[OpenCodeClient] = this[OpenCodeClient].copy(featureFlags = { _, directory -> asked.increment(); flags(true, directory ?: "") })
        }
        store.send(Action.FeatureFlagsRequested())
        store.receive(Action.FeatureFlagsResponse("/project", flags(true))) {
            it.copy(featureFlags = it.featureFlags.loaded("/project", flags(true)))
        }
        store.send(Action.LocationShutDown("/elsewhere"))
        store.send(Action.ConfigChanged("/elsewhere"))
        assertEquals(1, asked.value)
    }
}
