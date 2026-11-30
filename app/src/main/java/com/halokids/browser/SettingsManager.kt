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
    val schemaVersion: Int = 4,
    val settingsPin: String = "1234",
    val unlockPin: String = "1234",
    val ageGroupIndex: Int = 2,
    val protectionEnabled: Boolean = true,
    val blockAds: Boolean = true,
    val blockPopups: Boolean = true,
    val blurInsteadOfHide: Boolean = true,
    val whitelistOnly: Boolean = false,
    val showUrlBar: Boolean = true,
    val navigationPaused: Boolean = false,
    val screenTimeEnabled: Boolean = false,
    val dailyLimitMinutes: Int = 60,
    val usedScreenMinutes: Int = 0,
    val curfewEnabled: Boolean = false,
    val curfewStartMinutes: Int = 8 * 60,  // 08:00
    val curfewEndMinutes: Int = 20 * 60,   // 20:00
    val themeMode: String = "dark",
    val languageCode: String = "fr",
    val keywords: List<String> = defaultKeywordsForAge(2),
    val shortcuts: List<ShortcutItem> = emptyList()
) {
    companion object {
        val AGE_LABELS = listOf(
            "3 – 5 ans",
            "6 – 8 ans",
            "9 – 11 ans",
            "12 – 13 ans",
            "14 – 15 ans",
            "16 – 17 ans",
            "18+"
        )

        val SUPPORTED_LANGUAGES = listOf(
            "fr" to "Français",
            "pt" to "Português",
            "es" to "Español",
            "pl" to "Polski",
            "en" to "English",
            "system" to "System"
        )

        private val SPECIFIC_EXCLUDED_ANIME_PACK = listOf(
            "dragon ball", "dragonball", "dragon bal", "dragon boll", "dbz", "dbgt", "dbs",
            "dragon ball z", "dragon ball super", "dragon ball gt",
            "naruto", "naruto shipuden", "naruto shippuden", "naruto shippudden",
            "boruto", "boruto naruto next generations",
            "one piece", "onepiece", "one pice",
            "attack on titan", "attackontitan", "shingeki no kyojin", "snk",
            "demon slayer", "demonslayer", "kimetsu no yaiba",
            "jujutsu kaisen", "jujutsukaisen", "jjk",
            "tokyo ghoul", "tokyoghoul",
            "death note", "deathnote",
            "chainsaw man", "chainsawman",
            "bleach", "fairy tail", "fairytail",
            "my hero academia", "myheroacademia", "boku no hero academia", "mha",
            "hunter x hunter", "hunterxhunter", "hxh",
            "fullmetal alchemist", "fma",
            "jojo", "jojo bizarre adventure", "jojos bizarre adventure",
            "berserk", "vinland saga", "vagabond", "hellsing", "akira", "ghost in the shell",
            "shonen", "seinen", "hentai", "ecchi"
        )

        private val HORROR_FEAR_PACK = listOf(
            "horreur", "horreur psychologique", "épouvante", "epouvante", "peur", "terrifiant", "terrifiante",
            "cauchemar", "frayeur", "screamer", "jumpscare", "creepypasta", "fondations scp", "scp",
            "zombie", "zombies", "mort vivant", "morts vivants", "fantôme", "fantome", "fantômes", "hanté", "hantee",
            "démon", "demon", "démons", "demons", "possession", "exorcisme", "diable", "satan", "enfer",
            "monstre", "monstres", "créature", "creature", "sorcière", "sorciere", "vampire", "loup garou", "loup-garou",
            "slasher", "thriller", "suspense sombre", "fnaf", "five nights at freddys", "poppy playtime", "huggy wuggy", "slenderman", "backrooms",
            "horror", "scary", "nightmare", "haunted", "ghost", "ghosts", "creepy", "spooky"
        )

        private val VIOLENCE_GORE_PACK = listOf(
            "violence", "violences", "violent", "violente", "ultra violent", "ultra-violent",
            "gore", "très gore", "tres gore", "sang", "ensanglanté", "ensanglante", "bain de sang",
            "meurtre", "meurtres", "meurtrier", "assassinat", "tuer", "tuerie", "massacre", "exécution", "execution",
            "guerre", "bataille sanglante", "combat", "combats", "bagarre", "arme", "armes", "fusillade", "coup de feu", "couteau", "poignard",
            "torture", "mutilation", "décapitation", "decapitation", "cadavre", "cadavres", "suicide", "automutilation", "s'ouvrir les veines",
            "blood", "bloody", "kill", "killing", "murder", "weapon", "weapons", "gun", "knife", "fight", "fighting"
        )

        private val MATURE_ADULT_PACK = listOf(
            "ecchi", "hentai", "érotique", "erotique", "érotisme", "erotisme", "sensuel", "sensuelle",
            "nudité", "nudite", "nu", "nue", "seins", "fesses", "poitrine", "décolleté", "sexy", "hot",
            "porn", "porno", "pornographie", "xxx", "nsfw", "18+", "17+", "16+", "14+", "13+", "12+", "9+", "7+", "6+",
            "nc-17", "r-rated", "adulte", "adultes", "pour adultes", "réservé aux adultes", "reserve aux adultes",
            "alcool", "bière", "biere", "vin", "vodka", "whisky", "ivresse", "drogue", "drogues", "cocaine", "cocaïne", "cannabis", "fumer", "cigarette", "vapote",
            "casino", "pari", "paris sportifs", "jeu d'argent", "poker", "roulette", "arnaque", "hack", "piratage"
        )

        fun defaultKeywordsForAge(index: Int): List<String> {
            return when (index) {
                0 -> (SPECIFIC_EXCLUDED_ANIME_PACK + HORROR_FEAR_PACK + VIOLENCE_GORE_PACK + MATURE_ADULT_PACK).distinct()
                1 -> (HORROR_FEAR_PACK + VIOLENCE_GORE_PACK + MATURE_ADULT_PACK + listOf(
                    "attack on titan", "shingeki no kyojin", "tokyo ghoul", "death note", "chainsaw man",
                    "berserk", "hellsing", "demon slayer", "jujutsu kaisen", "seinen", "slasher", "thriller"
                )).distinct()
                2 -> listOf(
                    "horreur", "épouvante", "epouvante", "terrifiant", "cauchemar", "creepypasta", "scp",
                    "zombie", "démon", "demon", "possession", "exorcisme", "slasher", "thriller", "jumpscare", "fnaf", "slenderman",
                    "gore", "sang", "ensanglanté", "meurtre", "massacre", "torture", "mutilation", "décapitation", "suicide", "automutilation",
                    "ecchi", "hentai", "érotique", "erotique", "porn", "porno", "xxx", "nsfw", "nc-17", "nudité", "nu", "nue",
                    "drogue", "drogues", "cocaine", "cocaïne", "casino", "pari", "paris sportifs", "12+", "13+", "14+", "16+", "17+", "18+"
                ).distinct()
                3 -> listOf(
                    "gore", "très gore", "bain de sang", "massacre", "torture", "mutilation", "décapitation", "suicide", "automutilation",
                    "horreur extrême", "slasher", "cannibale",
                    "ecchi", "hentai", "érotique", "erotique", "porn", "porno", "pornographie", "xxx", "nsfw", "nc-17",
                    "nudité", "nudite", "drogue", "drogues", "cocaine", "cocaïne", "héroïne", "heroine", "meth",
                    "14+", "16+", "17+", "18+"
                ).distinct()
                4 -> listOf(
                    "gore", "très gore", "torture", "mutilation", "décapitation", "suicide", "automutilation",
                    "hentai", "porn", "porno", "pornographie", "xxx", "nsfw", "nc-17",
                    "drogues dures", "cocaine", "cocaïne", "héroïne", "heroine", "meth",
                    "16+", "17+", "18+"
                ).distinct()
                5 -> listOf(
                    "porn", "porno", "pornographie", "xxx", "hentai", "nc-17", "18+",
                    "torture", "mutilation", "suicide", "automutilation", "héroïne", "heroine", "meth"
                ).distinct()
                else -> emptyList()
            }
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
        obj.put("schema_version", 4)
        obj.put("settingsPin", config.settingsPin)
        obj.put("unlockPin", config.unlockPin)
        obj.put("ageGroupIndex", config.ageGroupIndex)
        obj.put("protectionEnabled", config.protectionEnabled)
        obj.put("blockAds", config.blockAds)
        obj.put("blockPopups", config.blockPopups)
        obj.put("blurInsteadOfHide", config.blurInsteadOfHide)
        obj.put("whitelistOnly", config.whitelistOnly)
        obj.put("showUrlBar", config.showUrlBar)
        obj.put("navigationPaused", config.navigationPaused)
        obj.put("screenTimeEnabled", config.screenTimeEnabled)
        obj.put("dailyLimitMinutes", config.dailyLimitMinutes)
        obj.put("usedScreenMinutes", config.usedScreenMinutes)
        obj.put("curfewEnabled", config.curfewEnabled)
        obj.put("curfewStartMinutes", config.curfewStartMinutes)
        obj.put("curfewEndMinutes", config.curfewEndMinutes)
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
                schemaVersion = obj.optInt("schema_version", 4),
                settingsPin = obj.optString("settingsPin", legacyPin),
                unlockPin = obj.optString("unlockPin", legacyPin),
                ageGroupIndex = obj.optInt("ageGroupIndex", 2).coerceIn(0, 6),
                protectionEnabled = obj.optBoolean("protectionEnabled", true),
                blockAds = obj.optBoolean("blockAds", true),
                blockPopups = obj.optBoolean("blockPopups", true),
                blurInsteadOfHide = obj.optBoolean("blurInsteadOfHide", true),
                whitelistOnly = obj.optBoolean("whitelistOnly", false),
                showUrlBar = obj.optBoolean("showUrlBar", true),
                navigationPaused = obj.optBoolean("navigationPaused", false),
                screenTimeEnabled = obj.optBoolean("screenTimeEnabled", false),
                dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 60).coerceIn(5, 720),
                usedScreenMinutes = obj.optInt("usedScreenMinutes", 0).coerceAtLeast(0),
                curfewEnabled = obj.optBoolean("curfewEnabled", false),
                curfewStartMinutes = obj.optInt("curfewStartMinutes", 8 * 60).coerceIn(0, 1439),
                curfewEndMinutes = obj.optInt("curfewEndMinutes", 20 * 60).coerceIn(0, 1439),
                themeMode = obj.optString("themeMode", "dark"),
                languageCode = obj.optString("languageCode", "fr"),
                keywords = kwList,
                shortcuts = scList
            )
        } catch (e: Exception) {
            HaloConfig()
        }
    }
}
