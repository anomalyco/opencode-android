package ai.opencode.server.model

/**
 * `GET /api/experimental/flag`: the resolved flags a location reports for its clients, under the
 * directory the server answered for. A flag not listed is off.
 */
data class OpenCodeFeatureFlags(val directory: String?, val values: Map<String, Boolean>) {
    operator fun get(key: String): Boolean = values[key] == true

    companion object {
        /** Code Mode's flat execute layout and step-counted group headers. */
        const val FULL_CODEMODE = "full_codemode"

        /** A server older than the endpoint: every flag is off. */
        fun none(directory: String?): OpenCodeFeatureFlags = OpenCodeFeatureFlags(directory, emptyMap())
    }
}

/**
 * Each location's flags, kept under the directory the server calls it by. A location that shut
 * down (`location.shutdown`) is dormant: it keeps its last flags, and a reconnect doesn't ask for
 * them again, since asking would boot it. A sync or `config.updated` wakes it.
 */
data class LocationFlags(
    val flags: Map<String, Map<String, Boolean>> = emptyMap(),
    /** The server's own directory for each other directory flags were asked for under. */
    val canonicalDirectories: Map<String, String> = emptyMap(),
    val dormant: Set<String> = emptySet(),
) {
    fun canonical(directory: String): String = canonicalDirectories[directory] ?: directory

    /** The location's flags, or null before they load. */
    fun list(directory: String): Map<String, Boolean>? = flags[directory] ?: flags[canonical(directory)]

    /** An unknown flag, or one whose location hasn't loaded, is off. */
    fun isOn(key: String, directory: String?): Boolean = directory != null && list(directory)?.get(key) == true

    fun isDormant(directory: String): Boolean = canonical(directory) in dormant

    /** A sync of the location begins: it is awake again. */
    fun syncing(directory: String): LocationFlags {
        val key = canonical(directory)
        return if (key in dormant) copy(dormant = dormant - key) else this
    }

    /** What the server answered for [requested], stored under the directory it answered for. */
    fun loaded(requested: String, response: OpenCodeFeatureFlags): LocationFlags {
        val key = response.directory?.nonEmpty ?: canonical(requested)
        val aliases = if (key != requested && canonicalDirectories[requested] != key) canonicalDirectories + (requested to key) else canonicalDirectories
        if (flags[key] == response.values && aliases == canonicalDirectories) return this
        return copy(flags = flags + (key to response.values), canonicalDirectories = aliases)
    }

    /** `location.shutdown`: keep the flags, but don't ask for them again until something syncs the location. */
    fun shutDown(directory: String): LocationFlags {
        val key = canonical(directory)
        return if (key in dormant) this else copy(dormant = dormant + key)
    }

    /**
     * `config.updated`: only a running location reports it, so asking boots nothing. Wakes the
     * location; returns whether its flags should be asked for again (only once they've loaded).
     */
    fun configChanged(directory: String): Pair<LocationFlags, Boolean> = syncing(directory) to (list(directory) != null)

    /** Whether a reconnect asks for the location's flags again: not while it is dormant. */
    fun refreshesOnReconnect(directory: String): Boolean = !isDormant(directory)
}
