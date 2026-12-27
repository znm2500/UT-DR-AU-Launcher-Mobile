package com.au.launcher.api

import android.content.Context
import com.au.launcher.db.GameDatabase
import com.au.launcher.db.GameEntity
import com.au.launcher.utils.Constants
import com.au.launcher.utils.PackageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal fun cacheIsFresh(ageMs: Long, cachedChina: Boolean?, china: Boolean): Boolean =
    cachedChina == china && ageMs in 0 until 30 * 60 * 1000L

class GameRepository(
    private val context: Context
) {
    private val gson = com.google.gson.Gson()
    private val prefs by lazy { context.getSharedPreferences("game_cache", Context.MODE_PRIVATE) }
    private val gameDao = GameDatabase.getDatabase(context).gameDao()
    private val KEY_TIMESTAMP = "cache_timestamp"

    suspend fun cachedConfig(): ConfigResponse? = withContext(Dispatchers.IO) {
        val json = prefs.getString("cached_config", null) ?: return@withContext null
        runCatching { gson.fromJson(json, ConfigResponse::class.java) }.getOrNull()
    }

    suspend fun refreshConfig(china: Boolean, hasCache: Boolean, force: Boolean): ConfigResponse? =
        withContext(Dispatchers.IO) {
            val age = System.currentTimeMillis() - prefs.getLong(KEY_TIMESTAMP, 0)
            val source = if (prefs.contains("cached_cn")) prefs.getBoolean("cached_cn", false) else null
            if (hasCache && !force && cacheIsFresh(age, source, china)) return@withContext null
            try {
                val result = if (china) fetchConfigViaGitCode() else {
                    RetrofitClient.gameApi.getConfig(Constants.REPO_CONFIG_URL_GLOBAL)
                }
                prefs.edit().putString("cached_config", gson.toJson(result))
                    .putBoolean("cached_cn", china)
                    .putLong(KEY_TIMESTAMP, System.currentTimeMillis()).apply()
                result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("GameRepository", "Cannot refresh game list", e)
                null
            }
        }

    private suspend fun fetchConfigViaGitCode(): ConfigResponse {
        val owner = "znm1145"
        val repo = "AUL-Mobile-Repo"
        val path = "config.json"
        val branch = "data"
        val token = com.au.launcher.BuildConfig.GITCODE_TOKEN

        android.util.Log.d("GameRepository", "Fetching config via GitCode API: $owner/$repo/$path")
        val fileResponse = RetrofitClient.gitCodeApi.getFileV5(owner, repo, path, branch, token.takeIf { it.isNotEmpty() })
        
        val contentStr = fileResponse.content.replace("\n", "")
        val decodedBytes = android.util.Base64.decode(contentStr, android.util.Base64.DEFAULT)
        val jsonString = String(decodedBytes, Charsets.UTF_8)
        
        return gson.fromJson(jsonString, ConfigResponse::class.java)
    }

    val localGames = gameDao.observeLocalGames().map { entities ->
        entities.map { entity ->
            GameModel(
                id = entity.id, name = LocalizedString(entity.name, entity.name),
                author = LocalizedString(entity.author, entity.author), engine = entity.engine,
                hotScore = entity.hotScore, version = "Local", publishTime = "",
                localCoverUri = entity.coverUri, packageName = entity.packageName, isLocal = true
            )
        }
    }

    suspend fun addLocalGame(game: GameEntity) {
        gameDao.insertGame(game)
    }

    suspend fun removeLocalGameById(id: String) {
        gameDao.deleteGameById(id)
    }

    suspend fun incrementHotScore(packageName: String) {
        android.util.Log.d("GameRepository", "incrementHotScore called for $packageName, isChinaRegion: ${Constants.isChinaRegion}")
        if (!Constants.isChinaRegion) return

        try {
            val owner = "znm1145"
            val repo = "AUL-Mobile-Repo"
            val path = "config.json"
            val branch = "data"
            val token = com.au.launcher.BuildConfig.GITCODE_TOKEN

            // 1. Get current file info (V5 returns base64 content and sha)
            val fileResponse = RetrofitClient.gitCodeApi.getFileV5(owner, repo, path, branch, token.takeIf { it.isNotEmpty() })
            
            // 2. Decode content
            val contentStr = fileResponse.content.replace("\n", "")
            val decodedBytes = android.util.Base64.decode(contentStr, android.util.Base64.DEFAULT)
            val jsonString = String(decodedBytes, Charsets.UTF_8)
            val config = gson.fromJson(jsonString, ConfigResponse::class.java)

            // 3. Find game and increment score
            var found = false
            val updatedGames = config.games.map { game ->
                // The trigger provides the system packageName. 
                // We compare it against the game's packageName OR its id (which is often related).
                val gamePackage = game.packageName ?: PackageUtils.getPackageNameFromId(game.id)
                if (gamePackage == packageName || game.id == packageName) {
                    found = true
                    val newScore = game.hotScore + 1
                    android.util.Log.d("GameRepository", "Found game to increment: ${game.id}, old score: ${game.hotScore}, new score: $newScore")
                    game.copy(hotScore = newScore)
                } else {
                    game
                }
            }

            if (!found) {
                android.util.Log.w("GameRepository", "Game not found in config: $packageName")
                return
            }

            // If we found the game but don't have a token, we can't update
            if (token.isEmpty()) {
                android.util.Log.e("GameRepository", "Cannot update hot score: GitCode token is empty")
                return
            }

            val updatedConfig = config.copy(games = updatedGames)
            // Use a plain Gson instance without pretty printing
            val compactGson = com.google.gson.Gson()
            val updatedJson = compactGson.toJson(updatedConfig)
            // Match Rust's formatting: trailing newline
            val contentWithNewline = updatedJson + "\n"
            val encodedContent = android.util.Base64.encodeToString(
                contentWithNewline.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP
            )

            android.util.Log.d("GameRepository", "Updating file with SHA: ${fileResponse.sha}")

            // 4. Update file back to GitCode V5
            val response = RetrofitClient.gitCodeApi.updateFileV5(
                owner,
                repo,
                path,
                token,
                UpdateFileRequestV5(
                    content = encodedContent,
                    message = "chore: bump hot_score for $packageName",
                    sha = fileResponse.sha,
                    branch = branch
                )
            )
            
            if (response.isSuccessful) {
                android.util.Log.d("GameRepository", "Successfully incremented hot score for $packageName")
                // Clear cache timestamp to force next refresh to be from network
                prefs.edit().putLong(KEY_TIMESTAMP, 0L).apply()
            } else {
                val errorBody = response.errorBody()?.string()
                android.util.Log.e("GameRepository", "Failed to update hot score (V5): ${response.code()} $errorBody")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("GameRepository", "Error in incrementHotScore", e)
        }
    }

}
