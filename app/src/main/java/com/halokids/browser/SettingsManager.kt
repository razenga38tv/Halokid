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
    val curfewStartMinutes: Int = 8 * 60,
    val curfewEndMinutes: Int = 20 * 60,
    val themeMode: String = "dark",
    val languageCode: String = "system",
    val keywords: List<String> = defaultKeywordsForAge(2),
    val shortcuts: List<ShortcutItem> = DEFAULT_SHORTCUTS
) {
    companion object {
        val DEFAULT_SHORTCUTS = listOf(
            ShortcutItem("Le coin d'apprentissage", "https://lecoinapprentissage.netlify.app/")
        )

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

        // =====================================================================
        //  LISTES DE MOTS-CLES PAR THEME (FR / EN / ES / PT / PL)
        //  - Pas besoin de respecter accents ni majuscules : le filtre les ignore.
        //  - Chaque mot/expression est cherche comme MOT ENTIER dans le texte de la page.
        //  - Les mots identiques dans toutes les langues (porn, xxx, noms de jeux, series...)
        //    ne sont ecrits qu'une fois.
        //  - Pour ajouter un nom (youtubeur, serie, jeu...) : CUSTOM_BLOCKLIST en bas.
        // =====================================================================

        // ---------- TOUTES LES TRANCHES (moins de 18 ans) ----------

        private val ADULT_EXPLICIT = listOf(
            // universel
            "porn", "porno", "pornhub", "xvideos", "xnxx", "xhamster", "youporn", "redtube", "spankbang",
            "onlyfans", "fansly", "chaturbate", "stripchat", "livejasmin", "camgirl", "cam girl", "sexcam",
            "escort", "escort girl", "call girl", "rule34", "rule 34", "xxx", "nsfw", "milf", "bdsm",
            "gangbang", "threesome", "blowjob", "handjob", "cumshot", "creampie", "anal", "sextape",
            "sex tape", "sexshop", "sex shop", "fifty shades", "365 days", "365 dni",
            // francais
            "pornographie", "pornographique", "webcam sexy", "erotique", "erotisme", "nudite", "strip tease",
            "striptease", "fetichisme", "orgie", "echangisme", "libertin", "plan cul", "prostitution",
            "prostituee", "proxenete", "viol", "violer", "agression sexuelle", "pedophile", "pedophilie",
            "pedopornographie", "inceste", "bestialite", "zoophilie", "masturbation", "orgasme",
            "ejaculation", "fellation", "sodomie", "cinquante nuances", "50 nuances",
            // anglais
            "erotic", "nude", "nudes", "naked", "topless", "sexual assault", "pedophile", "incest",
            "bestiality", "masturbate", "oral sex", "anal sex",
            // espagnol
            "pornografia", "desnudo", "desnuda", "desnudos", "erotismo", "prostitucion", "prostituta",
            "proxeneta", "violacion", "violar", "abuso sexual", "agresion sexual", "pedofilo", "pedofilia",
            "incesto", "zoofilia", "masturbacion", "eyaculacion", "sexo explicito", "sexo oral", "sexo anal",
            "cincuenta sombras de grey",
            // portugais
            "nudez", "nu integral", "prostituicao", "violacao", "pedofilo", "masturbacao", "ejaculacao",
            "cinquenta sombras de grey",
            // polonais
            "pornografia", "nagie", "nagość", "erotyczny", "erotyczna", "erotyka", "prostytucja",
            "prostytutka", "gwałt", "gwałcić", "molestowanie seksualne", "pedofil", "kazirodztwo",
            "zoofilia", "masturbacja", "orgazm", "wytrysk", "seks oralny", "seks analny", "striptiz",
            "kamerki erotyczne", "pięćdziesiąt twarzy greya"
        )

        private val RATINGS_U18 = listOf(
            // universel
            "nc 17", "r rated", "tv ma", "pegi 18", "unrated", "m 18",
            // francais
            "moins de 18 ans", "interdit aux mineurs", "18 ans et plus", "adult only", "adults only",
            "contenu adulte", "contenu explicite", "reserve aux adultes", "pour adultes", "public averti",
            // anglais
            "adult content", "explicit content", "mature content", "age restricted", "over 18",
            "18 and over", "under 18", "parental advisory", "viewer discretion advised", "mature audiences",
            // espagnol
            "menores de 18", "mayores de 18", "para adultos", "solo adultos", "contenido adulto",
            "contenido explicito", "no apto para menores", "contenido para adultos",
            // portugais
            "maiores de 18", "menores de 18 anos", "conteudo adulto", "conteudo explicito",
            "so para adultos", "apenas para adultos",
            // polonais
            "od 18 lat", "poniżej 18 lat", "tylko dla dorosłych", "dla dorosłych", "treści dla dorosłych",
            "materiały dla dorosłych", "zakaz dla osób poniżej 18 lat", "kategoria wiekowa 18"
        )

        private val GAMBLING = listOf(
            // universel
            "casino", "poker", "blackjack", "bet365", "betclic", "winamax", "unibet", "pmu", "parions sport",
            "1xbet", "betano", "betway", "bwin", "solverde", "pokerstars", "codere", "sportium", "superbet",
            "sts bet", "fortuna bet",
            // francais
            "casino en ligne", "paris sportifs", "pari sportif", "paris en ligne", "pari en ligne",
            "roulette", "machine a sous", "machines a sous", "jeu d argent", "jeux d argent", "jeux de hasard",
            // anglais
            "online casino", "gambling", "sports betting", "betting", "slot machine", "slots", "bookmaker",
            // espagnol
            "casino online", "apuestas deportivas", "apuestas online", "apuestas", "juegos de azar",
            "tragaperras", "ruleta",
            // portugais
            "apostas desportivas", "apostas online", "apostas", "jogos de azar", "roleta",
            // polonais
            "kasyno", "zakłady sportowe", "zakłady bukmacherskie", "bukmacher", "ruletka",
            "automaty do gry", "hazard", "gry hazardowe", "totalizator"
        )

        private val DRUGS = listOf(
            // universel
            "lsd", "mdma", "ecstasy", "meth", "weed", "cannabis", "marijuana", "crack", "poppers", "fentanyl",
            "ketamine", "opium",
            // francais
            "drogue", "drogues", "stupefiants", "cocaine", "heroine", "amphetamine", "methamphetamine",
            "haschich", "champignons hallucinogenes", "trafic de drogue", "dealer", "overdose",
            "protoxyde d azote", "se droguer",
            // anglais
            "drugs", "drug dealer", "illegal drugs", "narcotics", "heroin", "hashish", "getting high",
            // espagnol
            "droga", "hachis", "extasis", "anfetaminas", "metanfetamina", "fentanilo", "narcotrafico",
            "narcotraficante", "traficante de drogas", "sobredosis", "ketamina", "hongos alucinogenos",
            "marihuana", "porros",
            // portugais
            "haxixe", "canabis", "extase", "anfetamina", "fentanil", "trafico de droga", "traficante",
            "cogumelos alucinogenos", "estupefacientes", "cocaina", "heroina",
            // polonais
            "narkotyki", "narkotyk", "kokaina", "heroina", "marihuana", "amfetamina", "metamfetamina",
            "dopalacze", "handel narkotykami", "diler", "przedawkowanie", "grzyby halucynogenne",
            "kanabis", "haszysz"
        )

        // Expressions precises (et non "suicide" seul) pour ne pas bloquer les pages d'aide
        private val SELF_HARM_PRECISE = listOf(
            // universel
            "pro ana", "proana", "pro mia", "promia", "thinspo", "thinspiration", "bonespo", "selfharm",
            "self harm", "blue whale challenge", "momo challenge", "choking challenge", "blackout challenge",
            "skull breaker challenge", "tide pod challenge", "benadryl challenge", "fire challenge",
            "salt and ice challenge", "scarification",
            // francais
            "comment se suicider", "methodes de suicide", "methode de suicide", "se suicider", "se scarifier",
            "s'ouvrir les veines", "jeu de la baleine bleue", "jeu du foulard", "defi du foulard",
            "defi du blackout", "jeu de l evanouissement", "defi dangereux", "challenge dangereux",
            // anglais
            "how to kill yourself", "suicide methods", "cutting yourself", "self injury", "choking game",
            "pass out challenge", "dangerous challenge", "blue whale game",
            // espagnol
            "como suicidarse", "metodos de suicidio", "suicidarse", "autolesionarse", "cortarse las venas",
            "reto de la ballena azul", "juego de la ballena azul", "reto del apagon", "juego de la asfixia",
            "reto peligroso",
            // portugais
            "como se matar", "metodos de suicidio", "suicidar se", "cortar os pulsos", "desafio da baleia azul",
            "desafio do apagao", "jogo do desmaio", "jogo da asfixia", "desafio perigoso",
            // polonais
            "jak się zabić", "metody samobójstwa", "jak popełnić samobójstwo", "samookaleczanie się",
            "wyzwanie niebieski wieloryb", "niebieski wieloryb", "wyzwanie duszenia", "gra w duszenie",
            "niebezpieczne wyzwanie"
        )

        private val STRANGER_CHAT_DATING = listOf(
            // universel
            "omegle", "ome tv", "ometv", "chatroulette", "chatrandom", "tinder", "grindr", "bumble", "badoo",
            "meetic", "happn", "okcupid", "plenty of fish",
            // francais
            "chat avec des inconnus", "chat aleatoire", "site de rencontre", "sites de rencontres",
            "application de rencontre", "speed dating", "rencontres adultes",
            // anglais
            "chat with strangers", "random chat", "dating site", "dating app", "online dating",
            // espagnol
            "chat con extranos", "chat con desconocidos", "chat aleatorio", "citas online",
            "aplicacion de citas", "sitio de citas", "sitios de citas",
            // portugais
            "chat com estranhos", "aplicacao de encontros", "site de encontros", "encontros online",
            // polonais
            "czat z nieznajomymi", "czat losowy", "portal randkowy", "aplikacja randkowa", "randki online",
            "randki", "sympatia"
        )

        private val SHOCK_SITES = listOf(
            "4chan", "8chan", "8kun", "liveleak", "bestgore", "best gore", "kaotic", "ogrish", "shock site",
            "dark web", "darknet", "deep web", "tor browser", "silk road", "snuff", "snuff film", "kiwifarms",
            "web oscura", "internet profunda", "ciemna strona internetu"
        )

        private val VIOLENCE_EXTREME = listOf(
            // universel
            "gore", "snuff",
            // francais
            "tres gore", "extreme gore", "ultra violent", "ultra-violent", "ultra violence", "ultra violente",
            "bain de sang", "torture", "mutilation", "mutilations", "decapitation", "demembrement",
            "cannibalisme", "cannibale", "necrophilie", "egorgement", "egorger", "pendaison", "lynchage",
            "massacre a la tronconneuse",
            // anglais
            "extreme violence", "bloodbath", "dismemberment", "cannibalism", "cannibal", "necrophilia",
            "beheading", "lynching", "texas chainsaw massacre",
            // espagnol
            "muy gore", "extremadamente violento", "bano de sangre", "tortura", "mutilacion", "decapitacion",
            "desmembramiento", "canibalismo", "canibal", "necrofilia", "degollar", "degollamiento",
            "ahorcamiento", "linchamiento", "la matanza de texas",
            // portugais
            "muito gore", "extremamente violento", "banho de sangue", "mutilacao", "decapitacao",
            "desmembramento", "degolar", "enforcamento", "linchamento", "massacre da serra eletrica",
            // polonais
            "ekstremalna przemoc", "krwawa łaźnia", "tortury", "okaleczenie", "okaleczenia", "dekapitacja",
            "rozczłonkowanie", "kanibalizm", "kanibal", "nekrofilia", "lincz", "teksańska masakra"
        )

        // Classification PEGI 18 (approximative) : jeux et licences reserves aux adultes
        private val GAMES_PEGI18 = listOf(
            "grand theft auto", "gta", "gta 5", "gta v", "gta 6", "gta online", "red dead redemption",
            "mortal kombat", "manhunt", "postal", "hitman", "cyberpunk 2077", "the witcher", "witcher 3",
            "god of war", "the last of us", "last of us", "dying light", "far cry", "left 4 dead",
            "doom eternal", "doom 2016", "doomguy", "fallout", "bioshock", "state of decay", "days gone",
            "dead island", "saints row", "devil may cry", "call of duty", "warzone", "modern warfare",
            "black ops", "battlefield", "counter strike", "counter-strike", "csgo", "cs go", "cs2",
            "rainbow six", "the callisto protocol", "dayz", "escape from tarkov", "sniper elite",
            "metro exodus", "eroge", "visual novel adulte"
        )

        private val ANIME_ADULT_HARD = listOf(
            "hentai", "nhentai", "hentaihaven", "hentai haven", "lolicon", "shotacon", "doujin", "doujinshi",
            "futanari", "oppai", "ahegao", "tentacle hentai", "manga hentai", "anime hentai", "uncensored anime"
        )

        // Ajoute ici les noms de youtubeurs, chaines, series, jeux... a bloquer pour TOUTES les tranches
        private val CUSTOM_BLOCKLIST = emptyList<String>()

        // ---------- 14-15 ans et en dessous ----------

        private val RATINGS_U16 = listOf(
            // universel
            "pegi 16", "m 16",
            // francais
            "moins de 16 ans", "16 ans et plus",
            // anglais
            "under 16", "16 and over", "rated 16",
            // espagnol
            "menores de 16", "mayores de 16", "no recomendada para menores de 16",
            // portugais
            "maiores de 16", "menores de 16 anos",
            // polonais
            "od 16 lat", "poniżej 16 lat"
        )

        private val ALCOHOL_TOBACCO = listOf(
            // universel
            "vodka", "whisky", "whiskey", "tequila", "shisha", "vape", "nicotine",
            // francais
            "alcool", "alcoolisme", "alcoolique", "rhum", "absinthe", "biere", "bieres", "ivre", "ivresse",
            "beuverie", "cigarette", "cigarettes", "cigare", "vapote", "vapoteuse", "puff bar", "puffbar",
            "chicha", "narguile", "snus", "tabagisme",
            // anglais
            "alcohol", "alcoholism", "alcoholic", "rum", "absinthe", "beer", "drunk", "drunken", "cigar",
            "vaping", "e cigarette", "hookah",
            // espagnol
            "alcoholismo", "alcoholico", "absenta", "cerveza", "cervezas", "borracho", "borrachera",
            "cigarrillo", "cigarrillos", "vapeo", "vapear", "cigarrillo electronico", "cachimba",
            "nicotina", "tabaquismo", "alcohol",
            // portugais
            "alcoolismo", "alcoolico", "absinto", "cerveja", "cervejas", "bebado", "bebedeira", "embriaguez",
            "cigarro", "cigarros", "cigarro eletronico", "vaper", "tabagismo", "bebida alcoolica",
            // polonais
            "alkohol", "alkoholizm", "alkoholik", "wódka", "absynt", "piwo", "pijany", "pijaństwo",
            "papierosy", "papieros", "e papieros", "wapowanie", "fajka wodna", "nikotyna",
            "palenie papierosów"
        )

        private val SELF_HARM_BARE = listOf(
            "suicide", "suicider", "automutilation", "mutilation volontaire",
            "suicidio", "automutilacao", "autolesion",
            "samobójstwo", "samobójca", "samookaleczenie", "samookaleczanie"
        )

        private val EXTREMISM = listOf(
            // universel
            "neonazi", "neo nazi", "white power", "ku klux klan", "mein kampf", "heil hitler", "sieg heil",
            "incel", "incels", "redpill", "red pill", "blackpill", "black pill", "isis", "daech", "daesh",
            // francais
            "suprematiste blanc", "supremacisme blanc", "apologie du terrorisme", "propagande djihadiste",
            "propagande terroriste", "etat islamique",
            // anglais
            "white supremacy", "white supremacist", "terrorist propaganda", "islamic state",
            // espagnol
            "supremacia blanca", "supremacista blanco", "apologia del terrorismo", "propaganda yihadista",
            "estado islamico",
            // portugais
            "supremacia branca", "apologia do terrorismo", "propaganda jihadista",
            // polonais
            "neonazizm", "neonazista", "biała supremacja", "propaganda terrorystyczna", "państwo islamskie"
        )

        private val VIOLENCE_STRONG = listOf(
            // francais
            "meurtre", "meurtres", "meurtrier", "meurtriere", "massacre", "massacres", "tuerie", "fusillade",
            "poignard", "poignarde", "assassinat", "assassin", "serial killer", "tueur en serie",
            "tueurs en serie", "tueur fou", "prise d otage", "kidnapping", "sequestration", "attentat",
            "terrorisme", "bombe artisanale", "fabriquer une bombe", "fabriquer une arme", "arme a feu",
            "armes a feu", "tireur fou", "school shooting", "cadavre", "cadavres",
            // anglais
            "murder", "murders", "murderer", "shooting spree", "stabbing", "hostage", "terrorism",
            "terrorist attack", "homemade bomb", "how to make a bomb", "firearms", "corpse", "corpses",
            "dead body", "homicide", "mass shooting",
            // espagnol
            "asesinato", "asesino", "asesino en serie", "asesinos en serie", "masacre", "masacres",
            "tiroteo", "punal", "apunalar", "secuestro", "toma de rehenes", "atentado", "terrorismo",
            "bomba casera", "fabricar una bomba", "arma de fuego", "armas de fuego", "cadaver", "cadaveres",
            "homicidio", "matanza",
            // portugais
            "assassinato", "assassino", "assassino em serie", "assassinos em serie", "tiroteio", "punhal",
            "esfaquear", "sequestro", "refens", "bomba caseira", "fabricar uma bomba", "arma de fogo",
            "armas de fogo", "atirador", "chacina",
            // polonais
            "morderstwo", "morderca", "seryjny morderca", "masakra", "strzelanina", "sztylet", "porwanie",
            "zakładnik", "zamach", "terroryzm", "bomba domowej roboty", "broń palna", "zwłoki", "trup",
            "zabójstwo", "zabójca"
        )

        private val GAMES_PEGI16 = listOf(
            "apex legends", "pubg", "dark souls", "elden ring", "sekiro", "bloodborne",
            "assassin's creed", "ghost of tsushima", "borderlands", "payday", "garry's mod", "gmod"
        )

        private val SERIES_MATURE = listOf(
            // universel
            "squid game", "alice in borderland", "all of us are dead", "game of thrones",
            "house of the dragon", "breaking bad", "better call saul", "peaky blinders", "narcos",
            "money heist", "la casa de papel", "the walking dead", "fear the walking dead",
            "american horror story", "euphoria", "13 reasons why", "dexter", "the boys", "vikings",
            "vikings valhalla", "hannibal", "true detective", "mindhunter", "ozark", "sons of anarchy",
            "penny dreadful", "spartacus", "outlander", "sex education", "sex and the city", "skins",
            "gossip girl", "elite", "black mirror", "john wick", "deadpool", "kill bill", "pulp fiction",
            "scarface",
            // francais
            "le jeu du calmar",
            // espagnol
            "el juego del calamar", "juego de tronos", "la casa del dragon",
            // portugais
            "round 6", "guerra dos tronos", "a casa do dragao", "a casa de papel",
            // polonais
            "gra o tron", "ród smoka", "dom smoka", "dom z papieru"
        )

        private val ANIME_MATURE = listOf(
            // universel
            "death note", "tokyo ghoul", "berserk", "chainsaw man", "attack on titan", "shingeki no kyojin",
            "hellsing", "hellsing ultimate", "elfen lied", "gantz", "parasyte", "kiseiju", "higurashi",
            "when they cry", "umineko", "akame ga kill", "devilman crybaby", "devilman", "claymore",
            "psycho pass", "black lagoon", "vinland saga", "made in abyss", "promised neverland",
            "mirai nikki", "future diary", "corpse party", "zom 100", "jigokuraku", "hell's paradise",
            "kakegurui", "goblin slayer", "redo of healer", "hokuto no ken", "fist of the north star",
            "ghost in the shell", "paranoia agent", "serial experiments lain", "perfect blue", "ergo proxy",
            "uzumaki", "junji ito", "jojo's bizarre adventure", "jojo bizarre adventure", "seinen",
            // francais
            "l attaque des titans", "ken le survivant",
            // espagnol
            "ataque a los titanes", "ataque de los titanes", "cuaderno de la muerte", "ken el guerrero",
            "el puno de la estrella del norte",
            // portugais
            "ataque dos titas", "caderno da morte", "punho da estrela do norte",
            // polonais
            "atak tytanów", "zeszyt śmierci"
        )

        private val ANIME_ECCHI = listOf(
            "ecchi", "high school dxd", "highschool dxd", "food wars", "shokugeki no soma", "to love ru",
            "prison school", "kiss x sis", "monster musume", "interspecies reviewers", "school days",
            "rosario vampire", "queen's blade", "highschool of the dead", "high school of the dead",
            "kanokon", "shimoneta", "harem anime", "anime harem"
        )

        private val CARTOONS_ADULT = listOf(
            // universel
            "south park", "family guy", "american dad", "rick and morty", "bojack horseman", "big mouth",
            "archer", "harley quinn", "invincible", "castlevania", "love death and robots",
            "love death robots", "hazbin hotel", "helluva boss", "smiling friends", "solar opposites",
            "final space", "beavis and butt head", "happy tree friends", "drawn together", "paradise pd",
            "the boondocks", "adult swim", "sausage party",
            // francais
            "les griffin", "rick et morty",
            // espagnol
            "padre de familia", "rick y morty",
            // portugais
            "uma familia da pesada",
            // polonais
            "głowa rodziny", "rick i morty"
        )

        // ---------- 12-13 ans et en dessous ----------

        private val RATINGS_U13 = listOf(
            // universel
            "pg 13", "tv 14", "m 14",
            // francais
            "moins de 13 ans", "moins de 14 ans",
            // anglais
            "under 13", "13 and over",
            // espagnol
            "menores de 13", "menores de 14", "mayores de 13", "mayores de 14",
            // portugais
            "maiores de 14", "maiores de 13",
            // polonais
            "od 13 lat", "od 14 lat", "poniżej 13 lat"
        )

        private val HORROR_CORE = listOf(
            // universel
            "horror", "screamer", "jumpscare", "jump scare", "jump scares", "creepypasta", "creepypastas",
            "creepy pasta", "scp", "poltergeist", "ouija", "zombie", "zombies", "slasher", "backrooms",
            "skinwalker", "analog horror", "mandela catalogue", "local 58", "jeff the killer",
            "siren head", "sirenhead", "trevor henderson", "herobrine", "paranormal",
            // francais
            "horreur", "epouvante", "terrifiant", "terrifiante", "terrifiants", "cauchemar", "cauchemars",
            "frayeur", "fondation scp", "fondations scp", "scp foundation", "morts vivants", "mort vivant",
            "demon", "demons", "exorcisme", "exorciste", "diable", "satan", "satanique", "satanisme",
            "occultisme", "possede", "possedee", "possession diabolique", "legende urbaine",
            "legendes urbaines", "horreur analogique", "tueur masque", "film d'horreur", "films d'horreur",
            "jeu d'horreur", "jeux d'horreur", "histoire d'horreur", "histoires d'horreur",
            "histoire qui fait peur", "histoires qui font peur",
            // anglais
            "scary", "creepy", "spooky", "haunted", "haunted house", "nightmare", "nightmares", "living dead",
            "exorcism", "devil", "satanic", "occult", "possessed", "demonic possession", "urban legend",
            "masked killer", "horror movie", "horror movies", "horror game", "horror games",
            "horror story", "horror stories", "scary story", "scary stories", "scary movie", "terrifying",
            // espagnol
            "terror", "pelicula de terror", "peliculas de terror", "juego de terror", "juegos de terror",
            "historia de terror", "historias de terror", "historias que dan miedo", "aterrador", "aterradora",
            "pesadilla", "pesadillas", "susto", "zombi", "zombis", "muertos vivientes", "muerto viviente",
            "demonio", "demonios", "exorcismo", "diablo", "satanas", "satanismo", "ocultismo", "poseido",
            "poseida", "leyenda urbana", "leyendas urbanas", "fundacion scp", "asesino enmascarado",
            "casa embrujada",
            // portugais
            "filme de terror", "filmes de terror", "jogo de terror", "jogos de terror", "historia de terror",
            "historias de arrepiar", "aterrorizante", "assustador", "assustadora", "pesadelo", "pesadelos",
            "mortos vivos", "morto vivo", "diabo", "satanico", "possuido", "possuida", "lenda urbana",
            "lendas urbanas", "fundacao scp", "assassino mascarado", "casa assombrada",
            // polonais
            "film grozy", "filmy grozy", "gra grozy", "gry grozy", "historia grozy", "straszne historie",
            "przerażający", "przerażająca", "koszmar", "koszmary", "żywe trupy", "demony", "egzorcyzm",
            "egzorcysta", "diabeł", "szatan", "satanizm", "okultyzm", "opętany", "opętana",
            "paranormalny", "miejska legenda", "legendy miejskie", "fundacja scp", "nawiedzony dom",
            "zabójca w masce"
        )

        private val HORROR_FRANCHISES = listOf(
            // universel
            "fnaf", "five nights at freddys", "five nights at freddy's", "five nights at candys",
            "poppy playtime", "huggy wuggy", "kissy missy", "mommy long legs", "garten of banban", "banban",
            "bendy and the ink machine", "baldi", "baldi's basics", "the mimic", "ao oni",
            "doki doki literature club", "dead by daylight", "outlast", "amnesia the dark descent",
            "resident evil", "silent hill", "evil dead", "dead space", "the evil within", "alien isolation",
            "phasmophobia", "lethal company", "iron lung", "sons of the forest", "chucky", "annabelle",
            "ghostface", "jigsaw killer", "freddy krueger", "jason voorhees", "michael myers",
            "halloween kills", "conjuring", "insidious", "pennywise", "the nun", "texas chainsaw massacre",
            "american psycho", "sadako", "the ring", "jeepers creepers", "the purge", "midsommar",
            "terrifier", "art the clown", "paranormal activity", "blair witch", "the exorcist", "candyman",
            // francais
            "vendredi 13", "la nonne", "american nightmare", "l exorciste", "la malediction",
            // anglais
            "friday the 13th",
            // espagnol
            "viernes 13", "el exorcista", "la monja", "el conjuro", "la purga",
            // portugais
            "sexta feira 13", "o exorcista", "a freira", "a evocacao", "o chamado", "a purga",
            // polonais
            "piątek trzynastego", "egzorcysta", "zakonnica", "obecność", "noc oczyszczenia"
        )

        private val SERIES_TEEN = listOf(
            "stranger things", "teen wolf", "vampire diaries", "the originals", "riverdale", "outer banks",
            "pretty little liars", "supernatural", "lucifer", "umbrella academy", "arcane", "shadowhunters",
            "the society", "locke and key", "never have i ever", "on my block", "grand army",
            "chilling adventures of sabrina"
        )

        private val REALITY_TV = listOf(
            // universel
            "love island", "temptation island", "jersey shore", "geordie shore", "big brother",
            "too hot to handle", "ex on the beach", "bad girls club", "real housewives", "warsaw shore",
            "gandia shore", "hotel paradise",
            // francais
            "les marseillais", "les anges de la telerealite", "secret story", "l ile de la tentation",
            "the bachelor", "le bachelor", "la villa des coeurs brises", "la bataille des couples",
            "les vacances des anges", "les princes de l amour", "telerealite",
            // anglais
            "the bachelorette",
            // espagnol
            "gran hermano", "la isla de las tentaciones", "mujeres hombres y viceversa",
            // portugais
            "casa dos segredos", "a ilha das tentacoes",
            // polonais
            "ex na plaży"
        )

        private val PROFANITY = listOf(
            // francais
            "putain", "pute", "putes", "merde", "connard", "connasse", "salope", "salopes", "salaud",
            "enculer", "encule", "enculee", "nique", "niquer", "nique ta mere", "ntm", "fdp", "fils de pute",
            "va te faire foutre", "ferme ta gueule", "ta gueule",
            // anglais
            "fuck", "fucking", "fucker", "motherfucker", "mother fucker", "shit", "shitty", "bullshit",
            "bitch", "bitches", "asshole", "cunt", "pussy", "whore", "slut", "son of a bitch", "stfu",
            "nigger", "nigga", "faggot",
            // espagnol
            "puta", "puto", "putas", "mierda", "cabron", "cabrona", "joder", "gilipollas", "hijo de puta",
            "hijueputa", "pendejo", "pendeja", "chinga tu madre", "vete a la mierda", "maricon", "follar",
            // portugais
            "porra", "caralho", "merda", "foda", "foder", "filho da puta", "vai te foder", "foda se",
            "cabrao", "paneleiro", "viado",
            // polonais
            "kurwa", "kurwy", "pierdolić", "pierdol", "chuj", "chuja", "jebać", "jebany", "cipa", "dupek",
            "skurwysyn", "pizda", "spierdalaj", "gówno"
        )

        private val TRUE_CRIME = listOf(
            // universel
            "true crime", "jeffrey dahmer", "dahmer", "ted bundy", "charles manson", "cold case",
            // francais
            "jack l eventreur", "faits divers", "affaire criminelle", "affaires criminelles",
            "enquete criminelle", "documentaire criminel", "scene de crime",
            // anglais
            "jack the ripper", "zodiac killer", "crime scene", "unsolved murder",
            // espagnol
            "crimen real", "casos criminales", "caso criminal", "escena del crimen", "caso sin resolver",
            "jack el destripador", "asesino del zodiaco",
            // portugais
            "crime real", "casos criminais", "cena do crime", "caso nao resolvido", "jack o estripador",
            "assassino do zodiaco",
            // polonais
            "sprawy kryminalne", "sprawa kryminalna", "miejsce zbrodni", "nierozwiązana sprawa",
            "kuba rozpruwacz", "zabójca zodiaku", "dokument kryminalny"
        )

        // ---------- 9-11 ans et en dessous ----------

        private val RATINGS_U12 = listOf(
            // universel
            "pegi 12", "m 12",
            // francais
            "moins de 12 ans", "12 ans et plus",
            // anglais
            "under 12", "12 and over",
            // espagnol
            "menores de 12", "mayores de 12",
            // portugais
            "maiores de 12", "menores de 12 anos",
            // polonais
            "od 12 lat", "poniżej 12 lat"
        )

        private val HORROR_MILD = listOf(
            // universel
            "thriller", "thrillers",
            // francais
            "fantome", "fantomes", "hante", "hantee", "maison hantee", "loup garou", "loups garous",
            "malediction", "poupee maudite", "poupee possedee", "psychopathe", "psychopathes", "tueur",
            "tueurs", "roblox horror",
            // anglais
            "ghost story", "ghost stories", "werewolf", "curse", "cursed doll", "possessed doll",
            "psychopath", "psychopaths",
            // espagnol
            "fantasma", "fantasmas", "embrujado", "embrujada", "hombre lobo", "hombres lobo", "maldicion",
            "muneca maldita", "muneca poseida", "psicopata", "psicopatas",
            // portugais
            "assombrado", "assombrada", "lobisomem", "maldicao", "boneca amaldicoada", "boneca possuida",
            // polonais
            "widmo", "upiór", "wilkołak", "klątwa", "przeklęta lalka", "opętana lalka", "psychopata",
            "psychopaci"
        )

        private val GAMES_PEGI12 = listOf(
            "fortnite", "free fire", "valorant", "league of legends", "overwatch", "genshin impact"
        )

        private val SUGGESTIVE = listOf(
            // universel
            "sexy", "twerk", "twerking", "pole dance", "lap dance", "lingerie",
            // francais
            "tenue sexy", "hot girl", "hot girls", "sexy girl", "sexy dance", "danse sexy", "clip sexy",
            "clip erotique", "sex appeal",
            // espagnol
            "ropa interior", "baile sexy", "baile erotico", "chica sexy", "chicas sexy", "video sexy",
            // portugais
            "danca sensual", "danca erotica", "rapariga sexy",
            // polonais
            "seksowna", "seksowny", "seksowne", "bielizna erotyczna", "taniec erotyczny", "taniec na rurze"
        )

        private val SEX_BIO = listOf(
            // francais
            "sex", "sexe", "sexuel", "sexuelle", "sexualite", "rapport sexuel", "rapports sexuels",
            "relation sexuelle", "relations sexuelles", "penis", "vagin", "vulve", "seins", "fesses",
            "testicules", "erection",
            // anglais
            "sexual", "sexuality", "sexual intercourse", "vagina", "vulva", "breasts", "boobs", "buttocks",
            "testicles",
            // espagnol
            "sexo", "sexualidad", "relacion sexual", "relaciones sexuales", "pene", "vagina", "pechos",
            "senos", "nalgas", "testiculos", "ereccion",
            // portugais
            "sexual", "sexualidade", "relacao sexual", "relacoes sexuais", "seios", "nadegas", "erecao",
            // polonais
            "seks", "seksualny", "seksualna", "seksualność", "stosunek płciowy", "stosunki seksualne",
            "pochwa", "srom", "piersi", "pośladki", "jądra", "erekcja"
        )

        private val VIOLENCE_MILD = listOf(
            // universel
            "kalashnikov", "revolver",
            // francais
            "sang", "sanglant", "sanglante", "ensanglante", "ensanglantee", "bataille sanglante",
            "mort violente", "mort atroce", "kalachnikov", "mitraillette", "fusil d assaut",
            // anglais
            "bloody", "bloodshed", "covered in blood", "blood splatter", "violent death", "machine gun",
            "assault rifle", "battle royale",
            // espagnol
            "sangre", "sangriento", "sangrienta", "ensangrentado", "batalla sangrienta", "muerte violenta",
            "muerte atroz", "ametralladora", "fusil de asalto",
            // portugais
            "sangue", "sangrento", "sangrenta", "ensanguentado", "batalha sangrenta", "morte violenta",
            "morte atroz", "metralhadora", "arma de assalto",
            // polonais
            "krew", "krwawy", "krwawa", "zakrwawiony", "krwawa bitwa", "brutalna śmierć", "rewolwer",
            "kałasznikow", "karabin maszynowy", "karabin szturmowy"
        )

        // ---------- 6-8 ans et en dessous ----------

        private val RATINGS_U10 = listOf(
            "moins de 10 ans", "under 10", "menores de 10", "menores de 10 anos", "od 10 lat"
        )

        private val HORROR_KIDS = listOf(
            // francais
            "effrayant", "effrayante", "effrayants", "fait peur", "font peur", "qui fait peur",
            "monstre effrayant", "monstres effrayants", "clown tueur", "clown malefique", "clown effrayant",
            "poupee diabolique", "vampire", "vampires", "squelette", "squelettes", "araignee geante",
            "bataille royale",
            // anglais
            "creepy clown", "killer clown", "evil clown", "scary monster", "scary monsters", "evil doll",
            "skeleton", "skeletons", "giant spider",
            // espagnol
            "da miedo", "dan miedo", "que da miedo", "monstruo aterrador", "monstruos aterradores",
            "payaso asesino", "payaso malefico", "payaso siniestro", "muneca diabolica", "vampiro",
            "vampiros", "esqueleto", "esqueletos", "arana gigante", "batalla real",
            // portugais
            "mete medo", "metem medo", "que mete medo", "monstro assustador", "monstros assustadores",
            "palhaco assassino", "palhaco malefico", "palhaco assustador", "boneca diabolica",
            "aranha gigante",
            // polonais
            "straszny", "straszna", "straszne", "straszny potwór", "straszne potwory", "klaun zabójca",
            "straszny klaun", "wampir", "wampiry", "szkielet", "szkielety", "gigantyczny pająk"
        )

        private val ANIME_ACTION = listOf(
            // universel
            "dragon ball", "dragonball", "dragon ball z", "dragon ball super", "dragon ball gt",
            "dragon ball daima", "dragon ball kai", "naruto", "naruto shippuden", "boruto", "one piece",
            "onepiece", "demon slayer", "kimetsu no yaiba", "jujutsu kaisen", "jujutsukaisen",
            "my hero academia", "boku no hero academia", "hunter x hunter", "fairy tail", "black clover",
            "fire force", "soul eater", "seven deadly sins", "nanatsu no taizai", "one punch man",
            "mob psycho 100", "yu yu hakusho", "saint seiya", "bleach anime", "bleach manga",
            "sword art online", "blue exorcist", "d gray man", "fullmetal alchemist", "tokyo revengers",
            "shonen",
            // francais
            "les chevaliers du zodiaque",
            // espagnol
            "los caballeros del zodiaco", "caballeros del zodiaco", "bola de dragon", "guardianes de la noche",
            // portugais
            "cavaleiros do zodiaco",
            // polonais
            "rycerze zodiaku"
        )

        // ---------- 3-5 ans uniquement (tres strict) ----------

        private val TODDLER_EXTRA = listOf(
            // francais
            "pistolet", "fusil", "revolver", "cimetiere", "cercueil", "mourir", "tuer", "assassiner",
            "guerre", "bagarre",
            // anglais
            "gun", "guns", "rifle", "cemetery", "coffin", "kill", "war",
            // espagnol
            "pistola", "ataud", "morir", "matar", "asesinar", "guerra", "cementerio",
            // portugais
            "espingarda", "cemiterio", "caixao", "morrer", "assassinar", "briga",
            // polonais
            "pistolet", "karabin", "rewolwer", "cmentarz", "trumna", "umrzeć", "zabić", "zabijać",
            "wojna", "bójka"
        )

        fun defaultKeywordsForAge(index: Int): List<String> {
            if (index !in 0..5) return emptyList()

            // 16-17 ans : le socle (contenus adultes, drogues, jeux d'argent, gore extreme...)
            val base = ADULT_EXPLICIT + RATINGS_U18 + GAMBLING + DRUGS + SELF_HARM_PRECISE +
                STRANGER_CHAT_DATING + SHOCK_SITES + VIOLENCE_EXTREME + GAMES_PEGI18 +
                ANIME_ADULT_HARD + CUSTOM_BLOCKLIST

            // 14-15 ans
            val teen = base + RATINGS_U16 + ALCOHOL_TOBACCO + SELF_HARM_BARE + EXTREMISM +
                VIOLENCE_STRONG + GAMES_PEGI16 + SERIES_MATURE + ANIME_MATURE + ANIME_ECCHI +
                CARTOONS_ADULT

            // 12-13 ans
            val preTeen = teen + RATINGS_U13 + HORROR_CORE + HORROR_FRANCHISES + SERIES_TEEN +
                REALITY_TV + PROFANITY + TRUE_CRIME

            // 9-11 ans
            val kid = preTeen + RATINGS_U12 + HORROR_MILD + GAMES_PEGI12 + SUGGESTIVE +
                SEX_BIO + VIOLENCE_MILD

            // 6-8 ans
            val small = kid + RATINGS_U10 + HORROR_KIDS + ANIME_ACTION

            return when (index) {
                5 -> base
                4 -> teen
                3 -> preTeen
                2 -> kid
                1 -> small
                else -> small + TODDLER_EXTRA
            }.distinct()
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
                languageCode = obj.optString("languageCode", "system"),
                keywords = kwList,
                shortcuts = scList
            )
        } catch (e: Exception) {
            HaloConfig()
        }
    }
}
