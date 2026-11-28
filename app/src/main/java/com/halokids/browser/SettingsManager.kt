package com.halokids.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ShortcutItem(
    val name: String,
    val url: String
)

data class HaloConfig(
    val schemaVersion: Int = 1,
    val pin: String = "1234",
    val ageGroupIndex: Int = 2, // 0: 3-5, 1: 6-8, 2: 9-11, 3: 12-13, 4: 14-15, 5: 16-17, 6: 18+
    val protectionEnabled: Boolean = true,
    val blockAds: Boolean = true,
    val blockPopups: Boolean = true,
    val blurInsteadOfHide: Boolean = true,
    val whitelistOnly: Boolean = false,
    val showUrlBar: Boolean = true,
    val keywords: List<String> = defaultKeywordsForAge(2),
    val shortcuts: List<ShortcutItem> = defaultShortcuts()
) {
    companion object {
        val AGE_LABELS = listOf(
            "3 – 5 ans (Tout-petits)",
            "6 – 8 ans (Jeune enfant)",
            "9 – 11 ans (Enfant)",
            "12 – 13 ans (Pré-ado)",
            "14 – 15 ans (Jeune ado)",
            "16 – 17 ans (Grand ado)",
            "18+ / Personnalisé"
        )

        fun defaultKeywordsForAge(index: Int): List<String> {
            return when (index) {
                0 -> listOf("6+", "7+", "9+", "12+", "13+", "16+", "18+", "horreur", "gore", "ecchi", "hentai", "violence", "sang", "meurtre", "thriller", "seinen", "épouvante", "demon", "combat")
                1 -> listOf("9+", "12+", "13+", "16+", "18+", "horreur", "gore", "ecchi", "hentai", "violence", "sang", "meurtre", "thriller", "seinen", "épouvante")
                2 -> listOf("12+", "13+", "16+", "18+", "horreur", "gore", "ecchi", "hentai", "sang", "meurtre", "seinen", "épouvante", "érotique")
                3 -> listOf("16+", "18+", "horreur", "gore", "ecchi", "hentai", "érotique", "épouvante", "porn", "xxx")
                4 -> listOf("16+", "18+", "gore", "hentai", "érotique", "porn", "xxx")
                5 -> listOf("18+", "hentai", "érotique", "porn", "xxx", "nc-17")
                else -> emptyList()
            }
        }

        fun defaultShortcuts(): List<ShortcutItem> {
            return listOf(
                ShortcutItem("DessinAnime", "https://dessinanime.cc/"),
                ShortcutItem("Lumni", "https://www.lumni.fr/"),
                ShortcutItem("FranceTV Kids", "https://www.france.tv/enfants/"),
                ShortcutItem("Vikidia", "https://fr.vikidia.org/")
            )
        }
    }
}

class SettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("halokids_persistent_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): HaloConfig {
        val raw = prefs.getString("config_json", null) ?: return HaloConfig().also { saveConfig(it) }
        return parseJson(raw)
    }

    fun saveConfig(config: HaloConfig) {
        prefs.edit().putString("config_json", toJsonString(config)).apply()
    }

    fun toJsonString(config: HaloConfig): String {
        val obj = JSONObject()
        obj.put("schema_version", 1)
        obj.put("pin", config.pin)
        obj.put("ageGroupIndex", config.ageGroupIndex)
        obj.put("protectionEnabled", config.protectionEnabled)
        obj.put("blockAds", config.blockAds)
        obj.put("blockPopups", config.blockPopups)
        obj.put("blurInsteadOfHide", config.blurInsteadOfHide)
        obj.put("whitelistOnly", config.whitelistOnly)
        obj.put("showUrlBar", config.showUrlBar)

        val kwArr = JSONArray()
        config.keywords.forEach { kwArr.put(it) }
        obj.put("keywords", kwArr)

        val scArr = JSONArray()
        config.shortcuts.forEach { sc ->
            val scObj = JSONObject()
            scObj.put("name", sc.name)
            scObj.put("url", sc.url)
            scArr.put(scObj)
        }
        obj.put("shortcuts", scArr)
        return obj.toString()
    }

    fun parseJson(jsonStr: String): HaloConfig {
        return try {
            val obj = JSONObject(jsonStr)
            val kwList = mutableListOf<String>()
            val kwArr = obj.optJSONArray("keywords")
            if (kwArr != null) {
                for (i in 0 until kwArr.length()) {
                    val item = kwArr.optString(i).trim()
                    if (item.isNotEmpty()) kwList.add(item)
                }
            }

            val scList = mutableListOf<ShortcutItem>()
            val scArr = obj.optJSONArray("shortcuts")
            if (scArr != null) {
                for (i in 0 until scArr.length()) {
                    val item = scArr.optJSONObject(i)
                    if (item != null) {
                        val name = item.optString("name").trim()
                        val url = item.optString("url").trim()
                        if (name.isNotEmpty() && url.isNotEmpty()) {
                            scList.add(ShortcutItem(name, url))
                        }
                    }
                }
            }

            HaloConfig(
                schemaVersion = obj.optInt("schema_version", 1),
                pin = obj.optString("pin", "1234"),
                ageGroupIndex = obj.optInt("ageGroupIndex", 2).coerceIn(0, 6),
                protectionEnabled = obj.optBoolean("protectionEnabled", true),
                blockAds = obj.optBoolean("blockAds", true),
                blockPopups = obj.optBoolean("blockPopups", true),
                blurInsteadOfHide = obj.optBoolean("blurInsteadOfHide", true),
                whitelistOnly = obj.optBoolean("whitelistOnly", false),
                showUrlBar = obj.optBoolean("showUrlBar", true),
                keywords = kwList,
                shortcuts = if (scList.isEmpty()) HaloConfig.defaultShortcuts() else scList
            )
        } catch (e: Exception) {
            HaloConfig()
        }
    }
}
