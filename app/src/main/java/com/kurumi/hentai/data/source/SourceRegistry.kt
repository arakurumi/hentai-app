package com.kurumi.hentai.data.source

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
