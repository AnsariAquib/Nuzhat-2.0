package com.Nuzhat.assistant.action

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Resolves a spoken app name to an installed launchable app. Cached process-wide.
 */
object InstalledAppLabelCache {
    private val mutex = Mutex()
    @Volatile private var cache: Map<String, String>? = null // lowercased label -> package
    @Volatile private var builtAt: Long = 0L
    private const val TTL_MS = 15 * 60 * 1000L

    suspend fun get(context: Context): Map<String, String> = mutex.withLock {
        val now = System.currentTimeMillis()
        val existing = cache
        if (existing != null && now - builtAt < TTL_MS) return existing
        val built = build(context)
        cache = built
        builtAt = now
        built
    }

    fun prewarm(context: Context) {
        // best-effort; caller is already on IO
        try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(intent, 0)
            val map = mutableMapOf<String, String>()
            for (ri in apps) {
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty()
                val pkg = ri.activityInfo?.packageName ?: continue
                if (label.isNotEmpty()) map[label.lowercase()] = pkg
            }
            cache = map
            builtAt = System.currentTimeMillis()
        } catch (_: Exception) { }
    }

    private suspend fun build(context: Context): Map<String, String> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val map = mutableMapOf<String, String>()
        for (ri in apps) {
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty()
            val pkg = ri.activityInfo?.packageName ?: continue
            if (label.isNotEmpty()) map[label.lowercase()] = pkg
        }
        map
    }

    /** Resolve a spoken name to a package. Exact first, then a conservative fuzzy match. */
    fun resolve(queryRaw: String, cache: Map<String, String>): String? {
        val q = queryRaw.trim().lowercase()
        if (q.isEmpty()) return null
        cache[q]?.let { return it }
        // candidates: key startsWith query OR query startsWith key OR every query word prefix-matches some key word
        val qWords = q.split(Regex("\\s+")).filter { it.length >= 2 }
        var best: Pair<String, String>? = null // label->pkg
        for ((label, pkg) in cache) {
            val key = label
            val keyWords = key.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val matches = key.startsWith(q) || q.startsWith(key) ||
                (qWords.isNotEmpty() && qWords.all { qw -> keyWords.any { it.startsWith(qw) } })
            if (!matches) continue
            // never loose substring match except the startsWith cases above; require key length >= 3
            if (key.length < 3) continue
            if (best == null || kotlin.math.abs(key.length - q.length) < kotlin.math.abs(best!!.first.length - q.length)) {
                best = label to pkg
            }
        }
        return best?.second
    }
}

object AppLauncher {
    suspend fun launch(context: Context, appName: String): Result<String> {
        val cache = InstalledAppLabelCache.get(context)
        val pkg = InstalledAppLabelCache.resolve(appName, cache)
            ?: return Result.failure(IllegalArgumentException("I couldn't find an app named \"$appName\"."))
        return launchPackage(context, pkg, appName)
    }

    fun launchPackage(context: Context, pkg: String, label: String = pkg): Result<String> {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(pkg)
            ?: return Result.failure(IllegalArgumentException("No launchable activity for $label."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            Result.success("Opened $label.")
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
