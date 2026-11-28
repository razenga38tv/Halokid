package com.halokids.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ShortcutItem(
    val name: String,
    val url: String,
    val iconType: String = "auto"
)

data class HaloConfig(
    val schemaVersion: Int = 2,
    val settingsPin: String = "1234",
    val unlockPin: String = "1234",
    val ageGroupIndex: Int = 2, // 0: 3-5, 1: 6-8, 2: 9-11, 3: 12-13, 4: 14-15, 5: 16-17, 6: 18+
    val protectionEnabled: Boolean = true,
    val blockAds: Boolean = true,
    val blockPopups: Boolean = true,
    val blurInsteadOfHide: Boolean = true,
    val whitelistOnly: Boolean = false,
    val showUrlBar: Boolean = true,
    val screenTimeEnabled: Boolean = false,
    val dailyLimitMinutes: Int = 60,
    val usedScreenMinutes: Int = 0,
    val themeMode: String = "dark", // "dark", "light", "system"
    val languageCode: String = "fr", // "fr", "pt", "es", "pl", "en", "system"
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

        val SUPPORTED_LANGUAGES = listOf(
            "fr" to "Français",
            "pt" to "Português",
            "es" to "Español",
            "pl" to "Polski",
            "en" to "English",
            "system" to "Système"
        )

        fun defaultKeywordsForAge(index: Int): List<String> {
            val animeVariants = listOf(
                "dragon ball", "dragonball", "dragon bal", "dbz", "dbs",
                "naruto", "naruto shipuden", "naruto shippuden", "boruto",
                "one piece", "onepiece", "attack on titan", "shingeki no kyojin",
                "demon slayer", "kimetsu no yaiba", "jujutsu kaisen", "tokyo ghoul",
                "death note", "chainsaw man", "bleach", "fairy tail", "my hero academia"
            )
            return when (index) {
                0 -> (listOf(
                    "6+", "7+", "9+", "12+", "13+", "16+", "18+",
                    "horreur", "gore", "ecchi", "hentai", "violence", "sang",
                    "meurtre", "thriller", "seinen", "épouvante", "epouvante",
                    "demon", "combat", "scary", "zombie", "monstre"
                ) + animeVariants).distinct()
                1 -> (listOf(
                    "9+", "12+", "13+", "16+", "18+",
                    "horreur", "gore", "ecchi", "hentai", "violence", "sang",
                    "meurtre", "thriller", "seinen", "épouvante", "epouvante",
                    "zombie", "slasher"
                ) + listOf("attack on titan", "tokyo ghoul", "chainsaw man", "death note")).distinct()
                2 -> listOf(
                    "12+", "13+", "16+", "18+", "horreur", "gore", "ecchi",
                    "hentai", "sang", "meurtre", "seinen", "épouvante", "epouvante",
                    "érotique", "erotique", "slasher"
                )
                3 -> listOf(
                    "16+", "18+", "horreur", "gore", "ecchi", "hentai",
                    "érotique", "erotique", "épouvante", "porn", "xxx", "nsfw"
                )
                4 -> listOf("16+", "18+", "gore", "hentai", "érotique", "erotique", "porn", "xxx", "nsfw")
                5 -> listOf("18+", "hentai", "érotique", "erotique", "porn", "xxx", "nc-17", "nsfw")
                else -> emptyList()
            }
        }

        fun defaultShortcuts(): List<ShortcutItem> {
            return listOf(
                ShortcutItem("DessinAnime", "https://dessinanime.cc/", "cartoon"),
                ShortcutItem("Lumni", "https://www.lumni.fr/", "school"),
                ShortcutItem("FranceTV Kids", "https://www.france.tv/enfants/", "cartoon"),
                ShortcutItem("Vikidia", "https://fr.vikidia.org/", "school")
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
        obj.put("schema_version", 2)
        obj.put("settingsPin", config.settingsPin)
        obj.put("unlockPin", config.unlockPin)
        obj.put("ageGroupIndex", config.ageGroupIndex)
        obj.put("protectionEnabled", config.protectionEnabled)
        obj.put("blockAds", config.blockAds)
        obj.put("blockPopups", config.blockPopups)
        obj.put("blurInsteadOfHide", config.blurInsteadOfHide)
        obj.put("whitelistOnly", config.whitelistOnly)
        obj.put("showUrlBar", config.showUrlBar)
        obj.put("screenTimeEnabled", config.screenTimeEnabled)
        obj.put("dailyLimitMinutes", config.dailyLimitMinutes)
        obj.put("usedScreenMinutes", config.usedScreenMinutes)
        obj.put("themeMode", config.themeMode)
        obj.put("languageCode", config.languageCode)

        val kwArr = JSONArray()
        config.keywords.forEach { kwArr.put(it) }
        obj.put("keywords", kwArr)

        val scArr = JSONArray()
        config.shortcuts.forEach { sc ->
            val scObj = JSONObject()
            scObj.put("name", sc.name)
            scObj.put("url", sc.url)
            scObj.put("iconType", sc.iconType)
            scArr.put(scObj)
        }
        obj.put("shortcuts", scArr)
        return obj.toString()
    }

    fun parseJson(jsonStr: String): HaloConfig {
        return try {
            val obj = JSONObject(jsonStr)
            val legacyPin = obj.optString("pin", "1234")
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
                        val iconType = item.optString("iconType", "auto").trim()
                        if (name.isNotEmpty() && url.isNotEmpty()) {
                            scList.add(ShortcutItem(name, url, iconType))
                        }
                    }
                }
            }

            HaloConfig(
                schemaVersion = obj.optInt("schema_version", 2),
                settingsPin = obj.optString("settingsPin", legacyPin),
                unlockPin = obj.optString("unlockPin", legacyPin),
                ageGroupIndex = obj.optInt("ageGroupIndex", 2).coerceIn(0, 6),
                protectionEnabled = obj.optBoolean("protectionEnabled", true),
                blockAds = obj.optBoolean("blockAds", true),
                blockPopups = obj.optBoolean("blockPopups", true),
                blurInsteadOfHide = obj.optBoolean("blurInsteadOfHide", true),
                whitelistOnly = obj.optBoolean("whitelistOnly", false),
                showUrlBar = obj.optBoolean("showUrlBar", true),
                screenTimeEnabled = obj.optBoolean("screenTimeEnabled", false),
                dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 60).coerceIn(5, 720),
                usedScreenMinutes = obj.optInt("usedScreenMinutes", 0).coerceAtLeast(0),
                themeMode = obj.optString("themeMode", "dark"),
                languageCode = obj.optString("languageCode", "fr"),
                keywords = kwList,
                shortcuts = if (scList.isEmpty()) HaloConfig.defaultShortcuts() else scList
            )
        } catch (e: Exception) {
            HaloConfig()
        }
    }
}
