package com.au.launcher.viewmodel

import com.au.launcher.api.GameModel
import com.au.launcher.utils.PackageUtils

internal val GameModel.launchPackage: String
    get() = packageName?.takeIf { it.isNotBlank() } ?: PackageUtils.getPackageNameFromId(id)

internal data class CatalogResult(
    val games: List<GameModel> = emptyList(),
    val installedIds: Set<String> = emptySet(),
    val installedCount: Int = 0,
    val loading: Boolean = true
)

/** Build normalized search fields once per catalog change, independently of typing. */
internal class GameCatalog(games: List<GameModel>, packages: Set<String>, private val loading: Boolean) {
    private val entries = games.filter { !it.isLocal || it.launchPackage in packages }.map { game ->
        val fields = listOf(game.name.zh, game.name.en, game.author.zh, game.author.en, game.engine)
        game to fields.joinToString("\n").lowercase()
    }
    private val installed = entries.mapNotNullTo(hashSetOf()) { (game, _) ->
        game.id.takeIf { game.launchPackage in packages }
    }

    fun filter(query: String, category: String): CatalogResult {
        val key = query.trim().lowercase()
        val matches = entries.mapNotNull { (game, text) -> game.takeIf { key.isEmpty() || key in text } }
        val visible = when (category) {
            "INSTALLED" -> matches.filter { it.id in installed }
            "HOT" -> matches.sortedByDescending { it.hotScore }
            "NEW" -> matches.sortedByDescending { it.publishTime }
            else -> matches
        }
        return CatalogResult(visible, installed, matches.count { it.id in installed }, loading && entries.isEmpty())
    }
}
