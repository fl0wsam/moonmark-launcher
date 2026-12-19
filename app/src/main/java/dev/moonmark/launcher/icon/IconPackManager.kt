package dev.moonmark.launcher.icon

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.InstalledIconPack
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.ConcurrentHashMap

/**
 * Discovers installed third-party Android Icon Packs (Play Store / ADW / Nova / Apex / Go)
 * and resolves per-component drawables from their appfilter.xml mapping.
 */
class IconPackManager(private val appContext: Context) {

    private val mappingCache = ConcurrentHashMap<String, Map<String, String>>()
    private val resourcesCache = ConcurrentHashMap<String, Resources>()

    fun queryInstalledIconPacks(): List<InstalledIconPack> {
        val pm = appContext.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME"
        )
        val found = LinkedHashMap<String, InstalledIconPack>()
        for (action in actions) {
            val intent = Intent(action)
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
            }.getOrNull().orEmpty()

            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == appContext.packageName || pkg in found) continue
                val label = runCatching { ri.loadLabel(pm)?.toString()?.trim() }.getOrNull()
                    .takeUnless { it.isNullOrEmpty() } ?: pkg
                found[pkg] = InstalledIconPack(packageName = pkg, label = label)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun loadIconForApp(packPackage: String, app: AppEntry): Drawable? {
        if (packPackage.isBlank()) return null
        val res = getPackResources(packPackage) ?: return null
        val map = getMapping(packPackage, res)
        if (map.isEmpty()) return null

        val exactKey = "${app.packageName}/${app.activityName}"
        val drawableName = map[exactKey] ?: map[app.packageName] ?: return null
        val resId = res.getIdentifier(drawableName, "drawable", packPackage)
        if (resId == 0) return null
        return runCatching { ResourcesCompat.getDrawable(res, resId, null) }.getOrNull()
    }

    fun clearCache() {
        mappingCache.clear()
        resourcesCache.clear()
    }

    private fun getPackResources(packPackage: String): Resources? {
        resourcesCache[packPackage]?.let { return it }
        val res = runCatching {
            appContext.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return null
        resourcesCache[packPackage] = res
        return res
    }

    private fun getMapping(packPackage: String, res: Resources): Map<String, String> {
        mappingCache[packPackage]?.let { return it }

        // 1. Try res/xml/appfilter.xml (most modern icon packs)
        val xmlResId = res.getIdentifier("appfilter", "xml", packPackage)
        val fromXmlRes = if (xmlResId != 0) parseXmlResource(res, xmlResId) else emptyMap()
        if (fromXmlRes.isNotEmpty()) {
            mappingCache[packPackage] = fromXmlRes
            return fromXmlRes
        }

        // 2. Fallback: assets/appfilter.xml
        val fromAssets = runCatching {
            res.assets.open("appfilter.xml").bufferedReader(Charsets.UTF_8).use {
                AppFilterXmlParser.parse(it.readText())
            }
        }.getOrDefault(emptyMap())

        mappingCache[packPackage] = fromAssets
        return fromAssets
    }

    private fun parseXmlResource(res: Resources, xmlResId: Int): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val parser = runCatching { res.getXml(xmlResId) }.getOrNull() ?: return result
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        val cleaned = comp
                            .removePrefix("ComponentInfo{")
                            .removeSuffix("}")
                            .trim()
                        if (cleaned.isNotEmpty()) {
                            result.putIfAbsent(cleaned, drawable.trim())
                            val pkgOnly = cleaned.substringBefore('/')
                            if (pkgOnly.isNotEmpty()) {
                                result.putIfAbsent(pkgOnly, drawable.trim())
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Return partially parsed mappings gracefully
        } finally {
            runCatching { parser.close() }
        }
        return result
    }
}
