package com.example.timeline

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val timeMs: Long,
    val category: String
)

enum class TimeInterval {
    DAY, WEEK, MONTH
}

object AppUsageHelper {

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun requestUsageStatsPermission(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(intent)
    }

    fun updateAppCategory(context: Context, packageName: String, category: String) {
        val prefs = context.getSharedPreferences("AppCategories", Context.MODE_PRIVATE)
        prefs.edit().putString(packageName, category).apply()
    }

    fun getAppUsageStats(context: Context, interval: TimeInterval): List<AppUsageInfo> {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        
        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis
        
        when (interval) {
            TimeInterval.DAY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimeInterval.WEEK -> {
                calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
            }
            TimeInterval.MONTH -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
            }
        }
        val startTime = calendar.timeInMillis

        val intervalType = when (interval) {
            TimeInterval.DAY -> UsageStatsManager.INTERVAL_DAILY
            TimeInterval.WEEK -> UsageStatsManager.INTERVAL_WEEKLY
            TimeInterval.MONTH -> UsageStatsManager.INTERVAL_MONTHLY
        }

        val stats = usageStatsManager.queryUsageStats(intervalType, startTime, endTime)
        val usageMap = mutableMapOf<String, Long>()
        
        if (stats != null) {
            for (usageStats in stats) {
                val timeInForeground = usageStats.totalTimeInForeground
                if (timeInForeground > 0) {
                    usageMap[usageStats.packageName] = (usageMap[usageStats.packageName] ?: 0L) + timeInForeground
                }
            }
        }

        val pm = context.packageManager
        val prefs = context.getSharedPreferences("AppCategories", Context.MODE_PRIVATE)

        val resultList = mutableListOf<AppUsageInfo>()
        for ((pkgName, time) in usageMap) {
            var appName = pkgName
            try {
                val appInfo = pm.getApplicationInfo(pkgName, PackageManager.GET_META_DATA)
                appName = pm.getApplicationLabel(appInfo).toString()
            } catch (e: PackageManager.NameNotFoundException) {
                // Ignore
            }

            var category = prefs.getString(pkgName, null)
            if (category == null) {
                category = guessCategory(pkgName, appName)
                prefs.edit().putString(pkgName, category).apply()
            }

            resultList.add(AppUsageInfo(pkgName, appName, time, category))
        }

        return resultList.sortedByDescending { it.timeMs }
    }

    fun getHistoricalAppUsage(context: Context, packageName: String?, category: String?, interval: TimeInterval): List<Pair<String, Long>> {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis
        
        when (interval) {
            TimeInterval.DAY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimeInterval.WEEK -> {
                calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimeInterval.MONTH -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
        }
        val startTime = calendar.timeInMillis
        
        // Tính số ngày
        val diffMs = endTime - startTime
        val days = (diffMs / (1000 * 60 * 60 * 24)).toInt() + 1

        val stats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
        
        val dailyUsage = LinkedHashMap<String, Long>()
        val dateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())

        val tempCal = Calendar.getInstance()
        tempCal.timeInMillis = startTime
        for (i in 0 until days) {
            dailyUsage[dateFormat.format(tempCal.time)] = 0L
            tempCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val prefs = context.getSharedPreferences("AppCategories", Context.MODE_PRIVATE)
        val pm = context.packageManager
        
        // Caching categories
        val pkgCategoryCache = mutableMapOf<String, String>()

        if (stats != null) {
            for (usage in stats) {
                if (usage.totalTimeInForeground > 0) {
                    val pkg = usage.packageName
                    var match = false
                    
                    if (packageName == null && category == null) {
                        match = true
                    } else if (packageName != null) {
                        match = (pkg == packageName)
                    } else if (category != null) {
                        var cat = pkgCategoryCache[pkg]
                        if (cat == null) {
                            cat = prefs.getString(pkg, null)
                            if (cat == null) {
                                var appName = pkg
                                try {
                                    val appInfo = pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                                    appName = pm.getApplicationLabel(appInfo).toString()
                                } catch (e: Exception) {}
                                cat = guessCategory(pkg, appName)
                            }
                            pkgCategoryCache[pkg] = cat
                        }
                        match = (cat == category)
                    }

                    if (match) {
                        val dateStr = dateFormat.format(usage.firstTimeStamp)
                        if (dailyUsage.containsKey(dateStr)) {
                            dailyUsage[dateStr] = (dailyUsage[dateStr] ?: 0L) + usage.totalTimeInForeground
                        }
                    }
                }
            }
        }
        return dailyUsage.toList()
    }

    private fun guessCategory(pkgName: String, appName: String): String {
        val lowerPkg = pkgName.lowercase()
        val lowerName = appName.lowercase()
        return when {
            lowerPkg.contains("facebook") || lowerPkg.contains("instagram") || lowerPkg.contains("tiktok") || lowerPkg.contains("twitter") -> "MXH"
            lowerPkg.contains("zalo") || lowerPkg.contains("messenger") || lowerPkg.contains("whatsapp") || lowerPkg.contains("telegram") || lowerName.contains("chat") -> "Chat"
            lowerPkg.contains("youtube") || lowerPkg.contains("netflix") || lowerPkg.contains("spotify") || lowerPkg.contains("music") || lowerPkg.contains("video") -> "Nghe Nhìn"
            lowerPkg.contains("game") || lowerName.contains("game") || lowerPkg.contains("mihoyo") || lowerPkg.contains("vng") -> "Game"
            else -> "Khác"
        }
    }
}
