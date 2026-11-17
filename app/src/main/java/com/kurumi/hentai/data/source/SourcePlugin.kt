package com.kurumi.hentai.data.source

/** Persisted source identifiers. Never change a value once it has shipped. */
object SourceIds {
    const val HENTAI_TV = "hentai.tv"
    const val HANIME = "hanime.tv"
    const val HSTREAM = "hstream.moe"
}

/** Options a plugin may need when it builds its source. */
data class SourceOptions(val baseUrl: String = "")

/**
 * A catalogue backend packaged for the app.
 *
 * A plugin owns everything source-specific: its persisted [id], the label shown in Settings,
 * and the factory that creates its [VideoSource]. Add one by implementing this interface and
 * appending the instance to [installedSourcePlugins]; no repository or UI change is needed.
 */
interface SourcePlugin {

    /** Persisted identifier; see [SourceIds]. */
    val id: String

    /** Name shown in Settings and error messages. */
    val displayName: String

    /** True when the user must provide a base URL through [SourceOptions]. */
    val requiresBaseUrl: Boolean get() = false

    /** Builds the source. Called once per configuration change. */
    fun create(options: SourceOptions): VideoSource
}

/** Immutable, UI-facing description of a plugin (no factories). */
data class SourceInfo(
    val id: String,
    val displayName: String,
    val requiresBaseUrl: Boolean,
)

fun SourcePlugin.toInfo(): SourceInfo = SourceInfo(
    id = id,
    displayName = displayName,
    requiresBaseUrl = requiresBaseUrl,
)
