// 文件: NetworkUtils.kt
package com.au.launcher.utils

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object NetworkUtils {
    private const val IP_SERVICE_URL = "https://api.ipify.org?format=text"
    private val client = OkHttpClient.Builder()
        .callTimeout(2, TimeUnit.SECONDS)
        .build()

    /**
     * 判断当前网络环境是否位于中国
     * 1. 获取设备的公网 IP
     * 2. 使用 ip2region 离线库查询 IP 归属地
     * 3. 如果归属地包含 "中国"，则返回 true
     */
    suspend fun isNetworkInChina(context: Context, fallback: Boolean): Boolean = withContext(Dispatchers.IO) {
        // Start both IO operations together on a cold launch.
        val database = async { IpRegionHelper.init(context) }
        val publicIp = getPublicIpAddress()
        if (!database.await() || publicIp == null) return@withContext fallback

        // 2. 使用之前准备好的离线库进行判断
        return@withContext try {
            IpRegionHelper.isChina(publicIp)
        } catch (e: Exception) {
            fallback
        }
    }

    /**
     * 获取设备公网 IP
     */
    private suspend fun getPublicIpAddress(): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(IP_SERVICE_URL).get().build()
        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string()?.trim() else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
