package ai.opencode.server.model

import ai.opencode.server.model.OpenCodeJSONValue.Str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A Code Mode script's steps as a group header counts them (OpenCode's `facts.test.ts`, `scriptSteps`). */
class ScriptStepsTests {
    private fun step(tool: String, input: Map<String, String> = emptyMap(), status: String = "completed"): OpenCodeJSONValue =
        OpenCodeJSONValue.Object(
            mapOf(
                "tool" to Str(tool),
                "status" to Str(status),
                "input" to OpenCodeJSONValue.Object(input.mapValues { Str(it.value) }),
            ),
        )

    private fun script(steps: List<OpenCodeJSONValue>, metadata: Map<String, OpenCodeJSONValue> = emptyMap()) = OpenCodeToolCall(
        callID = "x1", name = "execute", status = OpenCodeToolCall.Status.Completed, input = OpenCodeJSONValue.Object(emptyMap()),
        output = emptyList(), metadata = metadata + ("toolCalls" to OpenCodeJSONValue.Array(steps)),
    )

    @Test fun countsAScriptsStepsAsDirectCallsOfTheirTool() {
        val steps = listOf(
            step("read", mapOf("path" to "/repo/a.ts")),
            step("read", mapOf("path" to "/repo/b.ts")),
            step("shell", mapOf("command" to "ls")),
            step("edit", mapOf("path" to "/repo/c.ts")),
            step("Bun", mapOf("method" to "write", "path" to "/repo/c.ts")),
            step("Bun", mapOf("method" to "file", "path" to "/repo/a.ts")),
            step("Bun", mapOf("method" to "other", "path" to "/repo/d.ts")),
        )
        assertEquals(listOf("read", "read", "shell", "edit", "edit", "read", null), steps.map(ScriptSteps::countedTool))
        assertEquals(6, script(steps).countedScriptSteps)
    }

    @Test fun liveBunStepsCountAsRecorded() {
        val steps = listOf(
            step("read", mapOf("path" to "/repo/a.ts")),
            step("write", mapOf("path" to "/repo/b.ts")),
            step("glob", mapOf("pattern" to "src/**/*.ts")),
        )
        assertEquals(listOf("read", "write", "glob"), steps.map(ScriptSteps::countedTool))
        assertEquals(3, script(steps).countedScriptSteps)
    }

    @Test fun aScriptWithNoStepsToCountCountsNone() {
        assertEquals(0, script(emptyList()).countedScriptSteps)
        assertEquals(0, script(listOf(step("Bun", mapOf("method" to "spawn")))).countedScriptSteps)
        assertNull("Only running, completed and failed steps count", ScriptSteps.countedTool(step("read", status = "pending")))
        assertNull(ScriptSteps.countedTool(Str("read")))
        assertEquals("A call without toolCalls has no steps", 0, script(emptyList()).copy(metadata = emptyMap()).countedScriptSteps)
    }

    @Test fun boundingKeepsTheLatestStepsAndStillCountsEveryOne() {
        val steps = (0 until 250).map { index ->
            if (index % 5 == 0) step("Bun", mapOf("method" to "spawn")) else step("read", mapOf("path" to "/repo/$index.ts"))
        }
        val bounded = script(emptyList()).copy(metadata = OpenCodeToolBounds.metadata(mapOf("toolCalls" to OpenCodeJSONValue.Array(steps))))
        assertEquals(ScriptSteps.LIMIT, bounded.scriptSteps.size)
        assertEquals("The latest steps stay", steps.last(), bounded.scriptSteps.last())
        assertEquals(150, bounded.omittedScriptSteps)
        assertEquals(200, bounded.countedScriptSteps)
        assertEquals("Bounding again changes nothing", bounded.metadata, OpenCodeToolBounds.metadata(bounded.metadata))
    }
}
