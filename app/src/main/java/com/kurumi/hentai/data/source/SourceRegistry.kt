package com.kurumi.hentai.data.source

/**
 * The ordered set of installed plugins. [defaultId] names the fallback source: the catalogue
 * used when no choice is stored, and the one an unknown persisted id resolves to.
 *
 * A persisted id that no longer exists (for example a removed plugin) resolves to
 * [default], so an upgrade never leaves the app without a source.
 */
class SourceRegistry(
    installed: List<SourcePlugin>,
    defaultId: String = installed.first().id,
) {

    init {
        require(installed.isNotEmpty()) { "At least one source plugin is required" }
        require(installed.distinctBy { it.id }.size == installed.size) { "Duplicate source ids" }
    }

    val plugins: List<SourcePlugin> = installed.toList()

    val infos: List<SourceInfo> = plugins.map(SourcePlugin::toInfo)

    val default: SourcePlugin = plugins.firstOrNull { it.id == defaultId } ?: plugins.first()

    fun resolve(id: String?): SourcePlugin =
        plugins.firstOrNull { it.id == id } ?: default
}
