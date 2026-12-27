package com.au.launcher

import com.au.launcher.api.GameModel
import com.au.launcher.api.cacheIsFresh
import com.au.launcher.viewmodel.GameCatalog
import com.au.launcher.api.LocalizedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameViewModelTest {

    @Test
    fun testLocalizedStringGet() {
        val ls = LocalizedString(en = "Hello", zh = "你好")
        assertEquals("你好", ls.get("zh"))
        assertEquals("你好", ls.get("zh-CN"))
        assertEquals("Hello", ls.get("en"))
        assertEquals("Hello", ls.get("fr"))
    }

    @Test
    fun testLocalizedStringFallback() {
        val lsOnlyZh = LocalizedString(en = "", zh = "仅中文")
        assertEquals("仅中文", lsOnlyZh.get("en"))

        val lsOnlyEn = LocalizedString(en = "English Only", zh = "")
        assertEquals("English Only", lsOnlyEn.get("zh"))
    }

    private val games = (1..80).map { index ->
        GameModel("game_$index", LocalizedString("Game $index", "雪夜 $index"),
            LocalizedString("Author $index", "作者 $index"), "Godot", index, "1.0",
            index.toString().padStart(2, '0'), packageName = if (index == 2) "special.pkg" else null)
    }

    @Test fun searchMatchesBothLanguagesAuthorsAndEngine() {
        val catalog = GameCatalog(games, emptySet(), false)
        for (query in listOf("雪夜 47", "  game 47  ", "AUTHOR 47", "作者 47")) {
            assertEquals(listOf(games[46]), catalog.filter(query, "ALL").games)
        }
        assertEquals(games, catalog.filter("GODOT", "ALL").games)
    }

    @Test fun installFilterUsesExplicitPackageAndDerivedId() {
        val catalog = GameCatalog(games, setOf("game.1", "special.pkg", "game.80"), false)
        assertEquals(3, catalog.filter("", "ALL").installedCount)
        assertEquals(listOf(games[1]), catalog.filter("2", "INSTALLED").games)
        assertEquals(1, catalog.filter("2", "HOT").installedCount)
        assertEquals(0, GameCatalog(games, setOf("game.2"), false).filter("", "ALL").installedCount)
    }

    @Test fun uninstalledLocalGamesAreHidden() {
        val local = games.first().copy(id = "local_1", packageName = "local.pkg", isLocal = true)
        assertTrue(GameCatalog(listOf(local), emptySet(), false).filter("", "ALL").games.isEmpty())
        val result = GameCatalog(listOf(local), setOf("local.pkg"), true).filter("", "INSTALLED")
        assertEquals(listOf(local), result.games)
        assertFalse(result.loading)
    }

    @Test fun lazyGridReceivesTheWholeSortedCatalog() {
        val catalog = GameCatalog(games, emptySet(), false)
        assertEquals(games, catalog.filter("", "ALL").games)
        assertEquals(games.reversed(), catalog.filter("", "NEW").games)
        assertEquals(games.reversed(), catalog.filter("", "HOT").games)
    }

    @Test fun cacheRequiresSameSourceAndAgeUnderThirtyMinutes() {
        assertTrue(cacheIsFresh(0, true, true))
        assertTrue(cacheIsFresh(1799999, false, false))
        assertFalse(cacheIsFresh(1800000, false, false))
        assertFalse(cacheIsFresh(-1, false, false))
        assertFalse(cacheIsFresh(100, false, true))
        assertFalse(cacheIsFresh(100, null, true))
    }
}
