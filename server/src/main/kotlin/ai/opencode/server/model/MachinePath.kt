package ai.opencode.server.model

/**
 * A file on one of the machines paired with the server, as the agent names it: `lnx:/home/kit/a.mp4`,
 * `win:C:\Users\kit\a.png`, `mac:~/a.png`. Same rules as the server's `EnvironmentPath.parse`.
 */
data class MachinePath(val machine: String, val path: String) {
    /** `machine:path` as the server's `path` query takes it: a drive or `~\` path with forward slashes. */
    val queryValue: String get() = "$machine:$slashed"

    private val slashed: String
        get() = if (drive.containsMatchIn(path) || path.startsWith("~\\")) path.replace('\\', '/') else path

    /** Where the server reads it: its folder's listing and its name there. Null for a root or home folder. */
    fun target(): AgentFileReference.Target? {
        val rest = slashed
        val separator = rest.lastIndexOfAny(charArrayOf('/', '\\'))
        if (separator < 0) return null
        val name = rest.substring(separator + 1)
        if (name.isEmpty() || name == "." || name == "..") return null
        var parent = rest.substring(0, separator)
        if (parent.isEmpty() || (parent.length == 2 && drive.containsMatchIn("$parent/"))) parent += rest[separator]
        return AgentFileReference.Target("$machine:$parent", name, queryValue, this)
    }

    companion object {
        private val machineName = Regex("^[a-z][a-z0-9-]{1,62}$")
        private val drive = Regex("^[A-Za-z]:[\\\\/]")

        /** The machine path [text] names, or null for a local path, a Windows drive (`C:` is too short a name), or a URL. */
        fun parse(text: String): MachinePath? {
            val colon = text.indexOf(':')
            if (colon < 0) return null
            val machine = text.substring(0, colon)
            if (machine == "local" || !machineName.matches(machine)) return null
            val rest = text.substring(colon + 1)
            if (rest.startsWith("//")) return null
            val absolute = rest.startsWith("/") || rest.startsWith("\\") || drive.containsMatchIn(rest) ||
                rest == "~" || rest.startsWith("~/") || rest.startsWith("~\\")
            return if (absolute) MachinePath(machine, rest) else null
        }
    }
}
