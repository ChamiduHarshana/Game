package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.adb.AdbSafetyGuard
import com.example.model.GameItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed class LaunchOutcome {
    data class Launched(val title: String) : LaunchOutcome()
    data class DemoSimulated(val title: String) : LaunchOutcome()
    data class Failed(val title: String) : LaunchOutcome()
}

data class ScannedAppsResult(
    val homeGames: List<GameItem>,
    val allApps: List<GameItem>,
)

/**
 * Lightweight, Play-policy compliant launcher scanner.
 * Uses scoped `<queries>` (ACTION_MAIN + CATEGORY_LAUNCHER) instead of QUERY_ALL_PACKAGES.
 */
class LauncherService(private val context: Context) {

    private val iconCache = mutableMapOf<String, ImageBitmap>()
    private val coverCache = mutableMapOf<String, ImageBitmap>()

    private val seededGames = listOf(
        GameItem("com.dts.freefireth", "Free Fire", "Tactical • BR", R.drawable.img_game_freefire, isSeededDemo = true),
        GameItem("com.mojang.minecraftpe", "Minecraft", "Sandbox • Build", R.drawable.img_game_minecraft, isSeededDemo = true),
        GameItem("com.tgc.sky.android", "Sky: Children of the Light", "Adventure", R.drawable.img_game_sky, isSeededDemo = true),
        GameItem("com.noodlecake.altosodyssey", "Alto's Odyssey", "Zen • Endless", R.drawable.img_game_alto, isSeededDemo = true),
    )

    suspend fun scanApps(
        selectedPackages: Set<String>,
        favoritePackages: Set<String>,
    ): ScannedAppsResult = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(queryIntent, 0)
            }
        }.getOrDefault(emptyList())

        val detected = LinkedHashMap<String, GameItem>()
        for (info in infos) {
            val appInfo = info.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == selfPkg || detected.containsKey(pkg)) continue
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val isAutoGame = isLikelyGame(appInfo, pkg, label)
            val protectedSys = AdbSafetyGuard.isBlockedSystemPackage(pkg, selfPkg)
            detected[pkg] = GameItem(
                packageName = pkg,
                title = label,
                genre = if (isAutoGame) "Installed Game" else "App",
                bannerRes = seededGames.firstOrNull { it.packageName == pkg }?.bannerRes,
                appIcon = loadIcon(pm, pkg, info.loadIcon(pm)),
                isSeededDemo = false,
                isInstalled = true,
                isSelected = selectedPackages.contains(pkg) || isAutoGame,
                isFavorite = favoritePackages.contains(pkg),
                isSystemProtected = protectedSys,
            )
        }

        val homeList = mutableListOf<GameItem>()
        val seen = mutableSetOf<String>()
        for (seed in seededGames) {
            val real = detected[seed.packageName]
            if (selectedPackages.contains(seed.packageName)) {
                homeList += seed.copy(
                    appIcon = real?.appIcon,
                    isInstalled = real != null,
                    isSeededDemo = real == null,
                    isSelected = true,
                    isFavorite = favoritePackages.contains(seed.packageName),
                    isSystemProtected = false,
                )
            }
            seen += seed.packageName
        }
        detected.values.forEach { app ->
            if (app.packageName !in seen && app.isSelected) {
                homeList += app
            }
        }

        val orderedHome = homeList.sortedWith(
            compareByDescending<GameItem> { it.isFavorite }.thenBy { it.title.lowercase() },
        )
        val orderedAll = detected.values.sortedWith(
            compareBy<GameItem> { it.isSystemProtected }
                .thenByDescending { it.isSelected }
                .thenBy { it.title.lowercase() },
        )
        ScannedAppsResult(orderedHome, orderedAll)
    }

    fun launchApp(item: GameItem): LaunchOutcome {
        val intent = context.packageManager.getLaunchIntentForPackage(item.packageName)
        if (intent != null) {
            return runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                LaunchOutcome.Launched(item.title)
            }.getOrElse { LaunchOutcome.Failed(item.title) }
        }
        return if (item.isSeededDemo) LaunchOutcome.DemoSimulated(item.title) else LaunchOutcome.Failed(item.title)
    }

    /**
     * Feature #6 (Launcher-Only Cache Guard):
     * Clears ONLY xCHAMi GameSpace icon cache & internal `cacheDir` temp files.
     * Never touches external storage, game OBB files, or any other app's save data.
     */
    fun trimMemoryCaches(preserveShaderCache: Boolean = true): Float {
        val rt = Runtime.getRuntime()
        val usedBefore = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        iconCache.clear()
        coverCache.clear()
        val diskFreed = runCatching {
            var bytes = 0L
            context.cacheDir?.walkBottomUp()?.forEach { f ->
                if (f != context.cacheDir && f.isFile) {
                    val lower = f.path.lowercase()
                    val isShaderOrArt = lower.contains("shader") ||
                        lower.contains("vulkan") ||
                        lower.contains("gl") ||
                        lower.contains("pipeline") ||
                        lower.contains("code_cache") ||
                        lower.contains("oat")
                    if (preserveShaderCache && isShaderOrArt) return@forEach
                    val len = f.length()
                    if (f.delete()) bytes += len
                }
            }
            bytes
        }.getOrDefault(0L)
        System.gc()
        val usedAfter = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        val heapFreed = (usedBefore - usedAfter).coerceAtLeast(0L)
        return ((heapFreed + diskFreed) / (1024f * 1024f))
    }

    suspend fun saveCustomCoverFromUri(packageName: String, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "covers").apply { mkdirs() }
            val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(dir, "$safeName.jpg")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = 640
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null
            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it != decoded) decoded.recycle() }
            } else decoded
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            scaled.recycle()
            coverCache.remove(dest.absolutePath)
            dest.absolutePath
        }.getOrNull()
    }

    fun loadCoverBitmap(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        coverCache[path]?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.also { coverCache[path] = it }
        }.getOrNull()
    }

    fun removeCustomCover(path: String?) {
        if (path.isNullOrBlank()) return
        coverCache.remove(path)
        runCatching { File(path).delete() }
    }

    fun playSoftClick(view: View?, enabled: Boolean) {
        if (enabled && view != null) view.playSoundEffect(SoundEffectConstants.CLICK)
    }

    private fun isLikelyGame(info: ApplicationInfo, pkg: String, label: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.category == ApplicationInfo.CATEGORY_GAME) return true
        val lower = (pkg + label).lowercase()
        return listOf("game", "minecraft", "freefire", "pubg", "roblox", "genshin", "codm", "unity", "clash", "asphalt").any { lower.contains(it) }
    }

    private fun loadIcon(pm: PackageManager, pkg: String, drawable: Drawable?): ImageBitmap? {
        iconCache[pkg]?.let { return it }
        val d = drawable ?: runCatching { pm.getApplicationIcon(pkg) }.getOrNull() ?: return null
        val bmp = runCatching {
            if (d is BitmapDrawable && d.bitmap != null) Bitmap.createScaledBitmap(d.bitmap, 84, 84, true)
            else Bitmap.createBitmap(84, 84, Bitmap.Config.ARGB_8888).also {
                val c = Canvas(it); d.setBounds(0, 0, c.width, c.height); d.draw(c)
            }
        }.getOrNull() ?: return null
        return bmp.asImageBitmap().also { iconCache[pkg] = it }
    }
}
