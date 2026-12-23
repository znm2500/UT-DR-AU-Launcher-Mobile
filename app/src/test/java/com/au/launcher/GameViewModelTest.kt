package com.au.launcher

import com.au.launcher.api.GameModel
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

    @Test
    fun testGameSearchFiltering() {
        val games = listOf(
            GameModel("g1", LocalizedString("Super Mario", "超级马里奥"), LocalizedString("Nintendo", "任天堂"), "Unity", 100, "1.0", "2023-01-01"),
            GameModel("g2", LocalizedString("Zelda", "塞尔达"), LocalizedString("Nintendo", "任天堂"), "Unreal", 200, "1.1", "2023-02-01"),
            GameModel("g3", LocalizedString("Pokemon", "宝可梦"), LocalizedString("GameFreak", "GameFreak"), "Godot", 150, "1.2", "2023-03-01")
        )

        val query = "马里奥"
        val filtered = games.filter { game ->
            game.name.zh.lowercase().contains(query) ||
            game.name.en.lowercase().contains(query) ||
            game.author.zh.lowercase().contains(query) ||
            game.author.en.lowercase().contains(query) ||
            game.engine.lowercase().contains(query)
        }

        assertEquals(1, filtered.size)
        assertEquals("g1", filtered[0].id)
    }

    @Test
    fun testCategoryCounting() {
        val games = listOf(
            GameModel("g1", LocalizedString("G1", "G1"), LocalizedString("A", "A"), "Engine", 100, "1.0", "2023-01-01"),
            GameModel("g2", LocalizedString("G2", "G2"), LocalizedString("A", "A"), "Engine", 200, "1.1", "2023-02-01"),
            GameModel("g3", LocalizedString("G3", "G3"), LocalizedString("B", "B"), "Engine", 150, "1.2", "2023-03-01")
        )

        val installedSet = setOf("g1")
        val categoryCounts = mapOf(
            "ALL" to games.size,
            "INSTALLED" to games.count { it.id in installedSet },
            "HOT" to games.size,
            "NEW" to games.size
        )

        assertEquals(3, categoryCounts["ALL"])
        assertEquals(1, categoryCounts["INSTALLED"])
        assertEquals(3, categoryCounts["HOT"])
        assertEquals(3, categoryCounts["NEW"])
    }

    @Test
    fun testPaginationBatchSize() {
        val pageSize = 30
        val games = (1..50).map { i ->
            GameModel("g_$i", LocalizedString("Game $i", "游戏 $i"), LocalizedString("Author", "作者"), "Engine", 10, "1.0", "2023-01-01")
        }

        val firstBatch = games.take(pageSize)
        assertEquals(30, firstBatch.size)

        val secondBatch = games.drop(firstBatch.size).take(pageSize)
        assertEquals(20, secondBatch.size)
    }
}
