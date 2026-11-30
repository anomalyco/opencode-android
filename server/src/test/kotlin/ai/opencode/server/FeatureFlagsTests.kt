package ai.opencode.server

import ai.opencode.core.testing.TestIsolationRule
import ai.opencode.server.live.decodeStreamFrame
import ai.opencode.server.model.LocationFlags
import ai.opencode.server.model.OpenCodeFeatureFlags
import ai.opencode.server.testing.WireFixture
import ai.opencode.server.testing.WireFixture.Reply
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

/** The server's feature flags (`GET /api/experimental/flag`), as OpenCode's `solid-flag.test.ts` reads them. */
class FeatureFlagsTests {
    @get:Rule val isolation = TestIsolationRule()

    private suspend fun <T> withFixture(fixture: WireFixture, block: suspend (WireFixture) -> T): T =
        try { block(fixture) } finally { fixture.close() }

    private suspend fun expectClientError(block: suspend () -> Unit): OpenCodeClientError {
        try {
            block()
        } catch (error: OpenCodeClientError) {
            return error
        }
        fail("Expected an OpenCodeClientError")
        throw AssertionError()
    }

    @Test
    fun readsALocationsFlagsUnderTheDirectoryTheServerAnsweredFor() = runTest {
        val body = """{"location":{"directory":"/real"},"data":{"full_codemode":true,"other":false}}"""
        withFixture(WireFixture { Reply.Json(200, body) }) { fixture ->
            val flags = OpenCodeClient.liveValue.featureFlags(fixture.server, "/alias")
            val request = fixture.requests.single()
            assertEquals("GET /api/experimental/flag", request.route)
            assertEquals("/alias", request.queryValue("location[directory]"))
            assertEquals("/real", flags.directory)
            assertTrue(flags[OpenCodeFeatureFlags.FULL_CODEMODE])
            assertFalse(flags["other"])
            assertFalse("An unknown flag is off", flags["unknown"])
        }
    }

    @Test
    fun anOlderServerWithoutTheEndpointReportsEveryFlagOff() = runTest {
        withFixture(WireFixture { Reply.status(404) }) { fixture ->
            val flags = OpenCodeClient.liveValue.featureFlags(fixture.server, "/project")
            assertEquals(OpenCodeFeatureFlags.none("/project"), flags)
            assertFalse(flags[OpenCodeFeatureFlags.FULL_CODEMODE])
        }
    }

    @Test
    fun aMissingLocationStillFails() = runTest {
        val body = """{"_tag":"LocationNotFoundError","location":{"directory":"/gone"},"message":"Location not found: /gone"}"""
        withFixture(WireFixture { Reply.Json(404, body) }) { fixture ->
            val error = expectClientError { OpenCodeClient.liveValue.featureFlags(fixture.server, "/gone") }
            assertTrue(error.isLocationMissing)
        }
    }

    @Test
    fun serverErrorsAndMalformedResponsesStillFail() = runTest {
        for (reply in listOf(Reply.Json(502, "<html>Bad Gateway</html>", mapOf("Content-Type" to "text/html")), Reply.Json(200, "{"))) {
            withFixture(WireFixture { reply }) { fixture ->
                expectClientError { OpenCodeClient.liveValue.featureFlags(fixture.server, "/project") }
            }
        }
    }

    @Test
    fun configUpdatesAndShutdownsDecodeWithTheirLocation() {
        val location = ""","location":{"directory":"/tmp/demo"}"""
        assertEquals(OpenCodeServerEvent.ConfigChanged("/tmp/demo"), decodeStreamFrame("""{"type":"config.updated"$location,"data":{}}"""))
        assertEquals(OpenCodeServerEvent.LocationShutDown("/tmp/demo"), decodeStreamFrame("""{"type":"location.shutdown"$location,"data":{}}"""))
        assertNull("No location, nothing to act on", decodeStreamFrame("""{"type":"config.updated","data":{}}"""))
        assertNull(decodeStreamFrame("""{"type":"location.shutdown","location":{"directory":7},"data":{}}"""))
    }

    @Test
    fun syncsAndReadsALocationsFlags() {
        var flags = LocationFlags()
        assertFalse("Off until it loads", flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/project"))
        flags = flags.loaded("/project", OpenCodeFeatureFlags("/project", mapOf("full_codemode" to true)))
        assertTrue(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/project"))
        assertFalse(flags.isOn("unknown", "/project"))
        assertFalse(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, null))
    }

    @Test
    fun keepsEachLocationsFlagsApart() {
        val flags = LocationFlags()
            .loaded("/on", OpenCodeFeatureFlags("/on", mapOf("full_codemode" to true)))
            .loaded("/off", OpenCodeFeatureFlags("/off", mapOf("full_codemode" to false)))
        assertTrue(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/on"))
        assertFalse(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/off"))
    }

    @Test
    fun locationShutdownMarksFlagsStaleWithoutAskingAgainUntilTheLocationSyncs() {
        var flags = LocationFlags().loaded("/project", OpenCodeFeatureFlags("/project", mapOf("full_codemode" to true)))
        assertTrue(flags.refreshesOnReconnect("/project"))

        flags = flags.shutDown("/project")
        assertFalse("A reconnect would boot the location again", flags.refreshesOnReconnect("/project"))
        assertTrue("The last value stays until the location syncs again", flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/project"))

        flags = flags.syncing("/project")
        assertTrue(flags.refreshesOnReconnect("/project"))
    }

    @Test
    fun configUpdatedFromALocationThatShutDownRefreshesItsFlagsAgain() {
        val loaded = LocationFlags().loaded("/project", OpenCodeFeatureFlags("/project", mapOf("full_codemode" to true)))
        val (woken, refetches) = loaded.shutDown("/project").configChanged("/project")
        assertTrue(refetches)
        assertTrue(woken.refreshesOnReconnect("/project"))
        assertEquals(loaded, woken)

        val (_, unloaded) = LocationFlags().configChanged("/elsewhere")
        assertFalse("Flags never asked for aren't asked for on a config change", unloaded)
    }

    @Test
    fun flagsSyncedThroughAnotherDirectoryStayUnderTheCanonicalOneThroughConfigShutdownAndReconnect() {
        var flags = LocationFlags().loaded("/alias", OpenCodeFeatureFlags("/real", mapOf("full_codemode" to true)))
        assertEquals(setOf("/real"), flags.flags.keys)
        assertEquals("/real", flags.canonical("/alias"))
        assertTrue(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/alias"))

        flags = flags.loaded("/alias", OpenCodeFeatureFlags("/real", mapOf("full_codemode" to false)))
        assertFalse(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/real"))
        assertFalse(flags.isOn(OpenCodeFeatureFlags.FULL_CODEMODE, "/alias"))

        flags = flags.shutDown("/real")
        assertFalse(flags.refreshesOnReconnect("/alias"))
        assertTrue(flags.configChanged("/real").second)
    }
}
