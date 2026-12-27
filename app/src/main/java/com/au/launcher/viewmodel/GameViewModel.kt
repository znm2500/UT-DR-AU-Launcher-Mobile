package com.au.launcher.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.au.launcher.api.ConfigResponse
import com.au.launcher.api.GameModel
import com.au.launcher.api.GameRepository
import com.au.launcher.api.LocalizedString
import com.au.launcher.utils.PackageUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(FlowPreview::class)
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(application)
    private val downloadManager = com.au.launcher.utils.DownloadManager.getInstance(application)
    private val prefs = application.getSharedPreferences("dialog_prefs", Context.MODE_PRIVATE)
    private val region = CompletableDeferred<Boolean>()
    private val refreshLock = Mutex()
    private val remote = MutableStateFlow<ConfigResponse?>(null)
    private val loading = MutableStateFlow(true)
    private val packages = MutableStateFlow<Set<String>?>(null)
    private val _currentCategory = MutableStateFlow("ALL")
    val currentCategory = _currentCategory.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()
    private val catalog = combine(remote, repository.localGames, packages.filterNotNull(), loading) {
        config, local, installed, pending ->
        GameCatalog(local + config?.games.orEmpty(), installed, pending)
    }
    internal val results = combine(
        catalog, searchQuery.debounce { if (it.isBlank()) 0L else 150L }, currentCategory
    ) { games, query, category -> games.filter(query, category) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CatalogResult())

    private val _announcementToShow = MutableStateFlow<LocalizedString?>(null)
    val announcementToShow: StateFlow<LocalizedString?> = _announcementToShow

    private val _updateToShow = MutableStateFlow<ConfigResponse?>(null)
    val updateToShow: StateFlow<ConfigResponse?> = _updateToShow

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val name = intent.data?.schemeSpecificPart ?: return
            val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
            val removed = intent.action == Intent.ACTION_PACKAGE_REMOVED
            if (removed && replacing) return
            viewModelScope.launch {
                packages.filterNotNull().first()
                packages.update { installed -> if (removed) installed.orEmpty() - name else installed.orEmpty() + name }
                if (intent.action != Intent.ACTION_PACKAGE_ADDED) return@launch
                withContext(Dispatchers.IO) { cleanupInstall(context, name) }
                if (!replacing && remote.value?.games?.any { it.launchPackage == name } == true && region.await()) {
                    withContext(Dispatchers.IO) { repository.incrementHotScore(name) }
                    refresh(force = true)
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        androidx.core.content.ContextCompat.registerReceiver(application, receiver, filter,
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        viewModelScope.launch {
            packages.value = withContext(Dispatchers.IO) { PackageUtils.installedPackages(application) }
        }
        viewModelScope.launch {
            remote.value = repository.cachedConfig()
            remote.value?.let(::checkForDialogs)
            refresh(force = false)
            loading.value = false
        }
    }

    fun regionReady(china: Boolean) {
        region.complete(china)
    }

    fun refreshIfStale() {
        if (loading.value || refreshLock.isLocked) return
        viewModelScope.launch { refresh(force = false) }
    }

    private suspend fun refresh(force: Boolean) {
        refreshLock.withLock {
            repository.refreshConfig(region.await(), remote.value != null, force)?.let {
                remote.value = it
                checkForDialogs(it)
            }
        }
    }

    override fun onCleared() {
        getApplication<Application>().unregisterReceiver(receiver)
        super.onCleared()
    }

    private fun cleanupInstall(context: Context, name: String) {
        val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (!settings.getBoolean("delete_after_install", true)) return
        val cleanup = context.getSharedPreferences("install_cleanup", Context.MODE_PRIVATE)
        val path = cleanup.getString(name, null) ?: return
        java.io.File(path).delete()
        cleanup.edit().remove(name).apply()
    }

    private fun isNewerVersion(newVersion: String, currentVersion: String): Boolean {
        return try {
            val newParts = newVersion.split(".").map { it.toInt() }
            val currentParts = currentVersion.split(".").map { it.toInt() }
            val length = maxOf(newParts.size, currentParts.size)
            for (i in 0 until length) {
                val v1 = if (i < newParts.size) newParts[i] else 0
                val v2 = if (i < currentParts.size) currentParts[i] else 0
                if (v1 > v2) return true
                if (v1 < v2) return false
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun checkForDialogs(config: ConfigResponse) {
        val lastAnnEn = prefs.getString("last_ann_en", "")
        val lastAnnZh = prefs.getString("last_ann_zh", "")
        val lastVersion = prefs.getString("last_version", "")
        val currentVersion = com.au.launcher.BuildConfig.VERSION_NAME

        if (config.announcement.en != lastAnnEn || config.announcement.zh != lastAnnZh) {
            _announcementToShow.value = config.announcement
        }

        if (isNewerVersion(config.newestVersion, currentVersion) && config.newestVersion != lastVersion) {
            _updateToShow.value = config
        }
    }

    fun dismissAnnouncement() {
        _announcementToShow.value?.let {
            prefs.edit()
                .putString("last_ann_en", it.en)
                .putString("last_ann_zh", it.zh)
                .apply()
        }
        _announcementToShow.value = null
    }

    fun dismissUpdate() {
        _updateToShow.value?.let {
            prefs.edit()
                .putString("last_version", it.newestVersion)
                .apply()
        }
        _updateToShow.value = null
    }

    fun neverShowUpdateAgain(version: String) {
        prefs.edit()
            .putString("last_version", version)
            .apply()
        _updateToShow.value = null
    }

    fun downloadState(id: String) = downloadManager.observe(id)

    fun handleGameAction(game: GameModel) {
        val id = game.id
        if (game.launchPackage in packages.value.orEmpty()) {
            PackageUtils.launchApp(getApplication(), game.launchPackage)
            return
        }
        if (downloadManager.getDownloadState(id)?.isDownloading == true) {
            downloadManager.pauseDownload(id)
            return
        }
        val settings = getApplication<Application>().getSharedPreferences("settings", Context.MODE_PRIVATE)
        val url = "${com.au.launcher.utils.Constants.DOWNLOAD_URL}v${game.version}/$id.apk"
        if (settings.getBoolean("background_download", true)) {
            startDownloadService(id, url, "$id.apk")
        } else {
            downloadManager.startDownload(id, url, "$id.apk")
        }
    }

    private fun startDownloadService(gameId: String, url: String, fileName: String) {
        val intent = Intent(getApplication(), com.au.launcher.service.DownloadService::class.java).apply {
            action = com.au.launcher.service.DownloadService.ACTION_START_DOWNLOAD
            putExtra(com.au.launcher.service.DownloadService.EXTRA_GAME_ID, gameId)
            putExtra(com.au.launcher.service.DownloadService.EXTRA_URL, url)
            putExtra(com.au.launcher.service.DownloadService.EXTRA_FILE_NAME, fileName)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            getApplication<Application>().startForegroundService(intent)
        } else {
            getApplication<Application>().startService(intent)
        }
    }

    fun setCategory(category: String) {
        _currentCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun removeLocalGame(id: String) {
        viewModelScope.launch {
            repository.removeLocalGameById(id)
        }
    }
}
