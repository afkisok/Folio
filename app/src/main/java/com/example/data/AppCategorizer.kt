package com.example.data

import android.content.pm.ApplicationInfo
import android.os.Build

data class AppIntentHints(
    val socialPackages: Set<String> = emptySet(),
    val mediaPackages: Set<String> = emptySet(),
    val productivityPackages: Set<String> = emptySet(),
    val travelPackages: Set<String> = emptySet(),
    val utilityPackages: Set<String> = emptySet(),
    val readingPackages: Set<String> = emptySet(),
)

object AppCategorizer {

    /**
     * Automatically assigns an accurate editorial [AppCategory] using:
     * 1. Known package ID / prefix catalog for flagship Android & OEM apps
     * 2. Native Android [ApplicationInfo.category] metadata (API 26+ / 31+)
     * 3. Resolved launcher/system intent capabilities (dialer, SMS, browser, maps, camera, email, files)
     * 4. Token-boundary keyword matching across camelCase, label words, and reverse-DNS package segments
     *    (avoiding substring false positives such as "line" -> "airline", "tax" -> "taxi", "chat" -> "chatgpt").
     */
    fun classify(
        packageName: String,
        label: String,
        isSystemApp: Boolean,
        androidCategory: Int,
        intentHints: AppIntentHints = AppIntentHints(),
    ): AppCategory {
        val pkgLower = packageName.lowercase().trim()

        // 1. Curated exact package matches (disambiguates AI assistants, reading, banking, utilities, system tools)
        EXACT_PACKAGE_CATEGORIES[pkgLower]?.let { return it }
        PREFIX_PACKAGE_CATEGORIES.firstOrNull { (prefix, _) -> pkgLower.startsWith(prefix) }
            ?.let { return it.second }

        // 2. Native OS category metadata (Play Store / manifest declared)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (androidCategory) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE,
                -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.READING
                ApplicationInfo.CATEGORY_MAPS -> return AppCategory.TRAVEL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        return AppCategory.UTILITIES
                    }
                }
            }
        }

        // 3. Intent capability resolution (handles OEM & third-party dialers, SMS, browsers, cameras, mail, etc.)
        when (pkgLower) {
            in intentHints.socialPackages -> return AppCategory.SOCIAL
            in intentHints.mediaPackages -> return AppCategory.MEDIA
            in intentHints.productivityPackages -> return AppCategory.PRODUCTIVITY
            in intentHints.travelPackages -> return AppCategory.TRAVEL
            in intentHints.readingPackages -> return AppCategory.READING
            in intentHints.utilityPackages -> return AppCategory.UTILITIES
        }

        // 4. Token-boundary heuristic across package segments and label words
        val normalizedLabel = label.lowercase().trim()
        val tokens = tokenize(packageName = pkgLower, label = label)

        return when {
            matchesSignals(normalizedLabel, tokens, GAME_PHRASES, GAME_TOKENS) -> AppCategory.GAMES
            matchesSignals(normalizedLabel, tokens, SYSTEM_PHRASES, SYSTEM_TOKENS) && isSystemApp -> AppCategory.SYSTEM
            matchesSignals(normalizedLabel, tokens, AI_PRODUCTIVITY_PHRASES, AI_PRODUCTIVITY_TOKENS) -> AppCategory.PRODUCTIVITY
            matchesSignals(normalizedLabel, tokens, TRAVEL_PHRASES, TRAVEL_TOKENS) -> AppCategory.TRAVEL
            matchesSignals(normalizedLabel, tokens, FINANCE_PHRASES, FINANCE_TOKENS) -> AppCategory.FINANCE
            matchesSignals(normalizedLabel, tokens, READING_PHRASES, READING_TOKENS) -> AppCategory.READING
            matchesSignals(normalizedLabel, tokens, SOCIAL_PHRASES, SOCIAL_TOKENS) -> AppCategory.SOCIAL
            matchesSignals(normalizedLabel, tokens, MEDIA_PHRASES, MEDIA_TOKENS) -> AppCategory.MEDIA
            matchesSignals(normalizedLabel, tokens, UTILITY_PHRASES, UTILITY_TOKENS) -> AppCategory.UTILITIES
            matchesSignals(normalizedLabel, tokens, PRODUCTIVITY_PHRASES, PRODUCTIVITY_TOKENS) -> AppCategory.PRODUCTIVITY
            matchesSignals(normalizedLabel, tokens, SYSTEM_PHRASES, SYSTEM_TOKENS) -> AppCategory.SYSTEM
            isSystemApp -> AppCategory.SYSTEM
            else -> AppCategory.UTILITIES
        }
    }

    internal fun tokenize(packageName: String, label: String): Set<String> {
        val result = HashSet<String>(16)
        // Split package segments on separators, ignoring common vendor boilerplate
        val rawPkgParts = packageName.lowercase().split('.', '_', '-', '$')
        for (segment in rawPkgParts) {
            if (segment.isBlank() || segment in IGNORED_PKG_SEGMENTS) continue
            splitCamelCaseInto(segment, result)
            result.add(segment)
        }
        // Split label on non-alphanumeric chars and camelCase boundaries
        val word = StringBuilder()
        for (ch in label) {
            if (ch.isLetterOrDigit()) {
                word.append(ch)
            } else if (word.isNotEmpty()) {
                splitCamelCaseInto(word.toString(), result)
                word.clear()
            }
        }
        if (word.isNotEmpty()) {
            splitCamelCaseInto(word.toString(), result)
        }
        return result
    }

    private fun splitCamelCaseInto(token: String, out: MutableSet<String>) {
        val full = token.lowercase()
        if (full.length >= 2) out.add(full)
        val current = StringBuilder()
        for (i in token.indices) {
            val c = token[i]
            val prevIsLower = i > 0 && token[i - 1].isLowerCase()
            val nextIsLower = i + 1 < token.length && token[i + 1].isLowerCase()
            val isBoundary = (c.isUpperCase() && (prevIsLower || nextIsLower)) && current.isNotEmpty()
            if (isBoundary) {
                val part = current.toString().lowercase()
                if (part.length >= 2) out.add(part)
                current.clear()
            }
            current.append(c)
        }
        if (current.isNotEmpty()) {
            val part = current.toString().lowercase()
            if (part.length >= 2) out.add(part)
        }
    }

    private fun matchesSignals(
        normalizedLabel: String,
        tokens: Set<String>,
        phrases: List<String>,
        keywordTokens: Set<String>,
    ): Boolean {
        if (phrases.any { normalizedLabel.contains(it) }) return true
        return keywordTokens.any { it in tokens }
    }

    private val IGNORED_PKG_SEGMENTS = setOf(
        "com", "org", "net", "io", "app", "apps", "android", "mobile", "client",
        "release", "free", "pro", "lite", "global", "google", "sec", "samsung",
        "miui", "oneplus", "oppo", "coloros", "oplus", "motorola", "htc", "asus",
        "vivo", "realme", "sony", "lge", "huawei",
    )

    private val EXACT_PACKAGE_CATEGORIES: Map<String, AppCategory> = mapOf(
        // System
        "com.android.settings" to AppCategory.SYSTEM,
        "com.samsung.android.settings" to AppCategory.SYSTEM,
        "com.android.stk" to AppCategory.SYSTEM,
        "com.google.android.apps.wellbeing" to AppCategory.SYSTEM,
        "com.samsung.android.app.routines" to AppCategory.SYSTEM,
        "com.google.android.settings.intelligence" to AppCategory.SYSTEM,

        // Utilities & Browsers & Clocks & Files
        "com.android.vending" to AppCategory.UTILITIES,
        "com.android.chrome" to AppCategory.UTILITIES,
        "com.chrome.beta" to AppCategory.UTILITIES,
        "com.chrome.dev" to AppCategory.UTILITIES,
        "org.mozilla.firefox" to AppCategory.UTILITIES,
        "org.mozilla.focus" to AppCategory.UTILITIES,
        "com.brave.browser" to AppCategory.UTILITIES,
        "com.microsoft.emmx" to AppCategory.UTILITIES,
        "com.duckduckgo.mobile.android" to AppCategory.UTILITIES,
        "com.opera.browser" to AppCategory.UTILITIES,
        "com.vivaldi.browser" to AppCategory.UTILITIES,
        "com.google.android.apps.nbu.files" to AppCategory.UTILITIES,
        "com.google.android.documentsui" to AppCategory.UTILITIES,
        "com.android.documentsui" to AppCategory.UTILITIES,
        "com.sec.android.app.myfiles" to AppCategory.UTILITIES,
        "com.google.android.deskclock" to AppCategory.UTILITIES,
        "com.android.deskclock" to AppCategory.UTILITIES,
        "com.sec.android.app.clockpackage" to AppCategory.UTILITIES,
        "com.agilebits.onepassword" to AppCategory.UTILITIES,
        "com.onepassword.android" to AppCategory.UTILITIES,
        "com.x8bit.bitwarden" to AppCategory.UTILITIES,
        "com.lastpass.lpandroid" to AppCategory.UTILITIES,
        "com.google.android.apps.authenticator2" to AppCategory.UTILITIES,
        "com.authy.authy" to AppCategory.UTILITIES,
        "org.zwanoo.android.speedtest" to AppCategory.UTILITIES,
        "com.github.android" to AppCategory.UTILITIES,
        "com.termux" to AppCategory.UTILITIES,
        "com.google.android.apps.chromecast.app" to AppCategory.UTILITIES,
        "com.google.android.apps.fitness" to AppCategory.UTILITIES,
        "com.strava" to AppCategory.UTILITIES,

        // Social & Communication
        "com.google.android.dialer" to AppCategory.SOCIAL,
        "com.android.dialer" to AppCategory.SOCIAL,
        "com.samsung.android.dialer" to AppCategory.SOCIAL,
        "com.google.android.contacts" to AppCategory.SOCIAL,
        "com.android.contacts" to AppCategory.SOCIAL,
        "com.samsung.android.app.contacts" to AppCategory.SOCIAL,
        "com.google.android.apps.messaging" to AppCategory.SOCIAL,
        "com.samsung.android.messaging" to AppCategory.SOCIAL,
        "com.android.mms" to AppCategory.SOCIAL,
        "com.whatsapp" to AppCategory.SOCIAL,
        "com.whatsapp.w4b" to AppCategory.SOCIAL,
        "org.telegram.messenger" to AppCategory.SOCIAL,
        "org.thoughtcrime.securesms" to AppCategory.SOCIAL,
        "com.discord" to AppCategory.SOCIAL,
        "com.slack" to AppCategory.SOCIAL,
        "com.facebook.orca" to AppCategory.SOCIAL,
        "com.facebook.katana" to AppCategory.SOCIAL,
        "com.instagram.android" to AppCategory.SOCIAL,
        "com.instagram.barcelona" to AppCategory.SOCIAL,
        "com.twitter.android" to AppCategory.SOCIAL,
        "com.reddit.frontpage" to AppCategory.SOCIAL,
        "com.snapchat.android" to AppCategory.SOCIAL,
        "com.linkedin.android" to AppCategory.SOCIAL,
        "jp.naver.line.android" to AppCategory.SOCIAL,
        "com.tencent.mm" to AppCategory.SOCIAL,
        "com.viber.voip" to AppCategory.SOCIAL,
        "us.zoom.videomeetings" to AppCategory.SOCIAL,
        "com.microsoft.teams" to AppCategory.SOCIAL,
        "com.google.android.apps.tachyon" to AppCategory.SOCIAL,
        "com.google.android.apps.meetings" to AppCategory.SOCIAL,
        "xyz.blueskyweb.app" to AppCategory.SOCIAL,
        "org.joinmastodon.android" to AppCategory.SOCIAL,

        // Media
        "com.spotify.music" to AppCategory.MEDIA,
        "com.google.android.youtube" to AppCategory.MEDIA,
        "com.google.android.apps.youtube.music" to AppCategory.MEDIA,
        "com.netflix.mediaclient" to AppCategory.MEDIA,
        "com.amazon.avod.thirdpartyclient" to AppCategory.MEDIA,
        "com.disney.disneyplus" to AppCategory.MEDIA,
        "com.wbd.stream" to AppCategory.MEDIA,
        "org.videolan.vlc" to AppCategory.MEDIA,
        "tv.twitch.android.app" to AppCategory.MEDIA,
        "com.zhiliaoapp.musically" to AppCategory.MEDIA,
        "com.ss.android.ugc.trill" to AppCategory.MEDIA,
        "com.soundcloud.android" to AppCategory.MEDIA,
        "com.shazam.android" to AppCategory.MEDIA,
        "com.bambuna.podcastaddict" to AppCategory.MEDIA,
        "com.google.android.apps.podcasts" to AppCategory.MEDIA,
        "com.plexapp.android" to AppCategory.MEDIA,
        "com.google.android.googlecamera" to AppCategory.MEDIA,
        "com.android.camera2" to AppCategory.MEDIA,
        "com.android.camera" to AppCategory.MEDIA,
        "com.sec.android.app.camera" to AppCategory.MEDIA,
        "com.google.android.apps.photos" to AppCategory.MEDIA,
        "com.sec.android.gallery3d" to AppCategory.MEDIA,
        "com.google.android.apps.recorder" to AppCategory.MEDIA,
        "com.adobe.lrmobile" to AppCategory.MEDIA,
        "com.niksoftware.snapseed" to AppCategory.MEDIA,

        // Productivity & AI
        "com.google.android.gm" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.outlook" to AppCategory.PRODUCTIVITY,
        "ch.protonmail.android" to AppCategory.PRODUCTIVITY,
        "com.readdle.spark" to AppCategory.PRODUCTIVITY,
        "com.google.android.calendar" to AppCategory.PRODUCTIVITY,
        "com.samsung.android.calendar" to AppCategory.PRODUCTIVITY,
        "com.android.calendar" to AppCategory.PRODUCTIVITY,
        "com.google.android.keep" to AppCategory.PRODUCTIVITY,
        "notion.id" to AppCategory.PRODUCTIVITY,
        "md.obsidian" to AppCategory.PRODUCTIVITY,
        "com.evernote" to AppCategory.PRODUCTIVITY,
        "com.todoist" to AppCategory.PRODUCTIVITY,
        "com.ticktick.task" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.tasks" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.docs" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.sheets" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.slides" to AppCategory.PRODUCTIVITY,
        "com.dropbox.android" to AppCategory.PRODUCTIVITY,
        "com.microsoft.skydrive" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.officehubrow" to AppCategory.PRODUCTIVITY,
        "com.openai.chatgpt" to AppCategory.PRODUCTIVITY,
        "com.anthropic.claude" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.bard" to AppCategory.PRODUCTIVITY,
        "ai.perplexity.app.android" to AppCategory.PRODUCTIVITY,
        "com.microsoft.copilot" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.translate" to AppCategory.PRODUCTIVITY,
        "com.google.android.calculator" to AppCategory.PRODUCTIVITY,
        "com.android.calculator2" to AppCategory.PRODUCTIVITY,
        "com.sec.android.app.popupcalculator" to AppCategory.PRODUCTIVITY,
        "com.figma.mirror" to AppCategory.PRODUCTIVITY,
        "com.trello" to AppCategory.PRODUCTIVITY,
        "com.asana.app" to AppCategory.PRODUCTIVITY,
        "com.ichi2.anki" to AppCategory.PRODUCTIVITY,

        // Reading & News
        "com.amazon.kindle" to AppCategory.READING,
        "com.audible.application" to AppCategory.READING,
        "com.overdrive.mobile.android.libby" to AppCategory.READING,
        "com.goodreads" to AppCategory.READING,
        "com.medium.reader" to AppCategory.READING,
        "com.substack.app" to AppCategory.READING,
        "com.ideashower.readitlater.pro" to AppCategory.READING,
        "com.instapaper.android" to AppCategory.READING,
        "com.devhd.feedly" to AppCategory.READING,
        "com.nytimes.android" to AppCategory.READING,
        "com.guardian" to AppCategory.READING,
        "com.washingtonpost.rainbow" to AppCategory.READING,
        "org.wikipedia" to AppCategory.READING,
        "com.google.android.apps.magazines" to AppCategory.READING,
        "com.google.android.apps.books" to AppCategory.READING,

        // Finance
        "com.google.android.apps.walletnfcrel" to AppCategory.FINANCE,
        "com.google.android.apps.nbu.paisa.user" to AppCategory.FINANCE,
        "com.paypal.android.p2pmobile" to AppCategory.FINANCE,
        "com.venmo" to AppCategory.FINANCE,
        "com.squareup.cash" to AppCategory.FINANCE,
        "com.transferwise.android" to AppCategory.FINANCE,
        "com.revolut.revolut" to AppCategory.FINANCE,
        "com.chase.sig.android" to AppCategory.FINANCE,
        "com.infonow.bofa" to AppCategory.FINANCE,
        "com.wf.wellsfargomobile" to AppCategory.FINANCE,
        "com.konylabs.capitalone" to AppCategory.FINANCE,
        "com.robinhood.android" to AppCategory.FINANCE,
        "com.coinbase.android" to AppCategory.FINANCE,
        "com.youneedabudget.evergreen.app" to AppCategory.FINANCE,

        // Travel & Weather
        "com.google.android.apps.maps" to AppCategory.TRAVEL,
        "com.waze" to AppCategory.TRAVEL,
        "com.ubercab" to AppCategory.TRAVEL,
        "me.lyft.android" to AppCategory.TRAVEL,
        "com.grabtaxi.passenger" to AppCategory.TRAVEL,
        "ee.mtakso.client" to AppCategory.TRAVEL,
        "com.airbnb.android" to AppCategory.TRAVEL,
        "com.booking" to AppCategory.TRAVEL,
        "com.expedia.bookings" to AppCategory.TRAVEL,
        "com.tripadvisor.tripadvisor" to AppCategory.TRAVEL,
        "com.citymapper.app.release" to AppCategory.TRAVEL,
        "com.tranzmate" to AppCategory.TRAVEL,
        "com.google.earth" to AppCategory.TRAVEL,
        "com.google.android.apps.weather" to AppCategory.TRAVEL,
        "com.accuweather.android" to AppCategory.TRAVEL,
        "com.weather.weather" to AppCategory.TRAVEL,
    )

    private val PREFIX_PACKAGE_CATEGORIES: List<Pair<String, AppCategory>> = listOf(
        "com.google.android.apps.docs.editors" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office" to AppCategory.PRODUCTIVITY,
        "com.adobe.scan" to AppCategory.PRODUCTIVITY,
        "com.adobe.reader" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.youtube" to AppCategory.MEDIA,
        "com.sec.android.app.clock" to AppCategory.UTILITIES,
        "com.sec.android.app.camera" to AppCategory.MEDIA,
        "com.sec.android.app.sbrowser" to AppCategory.UTILITIES,
        "org.mozilla." to AppCategory.UTILITIES,
    )

    private val AI_PRODUCTIVITY_PHRASES = listOf("chat gpt")
    private val AI_PRODUCTIVITY_TOKENS = setOf("chatgpt", "claude", "gemini", "copilot", "perplexity")

    private val SYSTEM_PHRASES = listOf("sim toolkit", "digital wellbeing", "device care", "software update")
    private val SYSTEM_TOKENS = setOf("settings", "systemui", "stk", "wellbeing", "updater", "provisioning", "troubleshooter")

    private val GAME_PHRASES = listOf("candy crush", "play games")
    private val GAME_TOKENS = setOf(
        "game", "games", "chess", "sudoku", "minecraft", "roblox", "pokemon",
        "clash", "pubg", "genshin", "fortnite", "steam", "wordle", "crossword",
        "puzzle", "arcade", "playgames", "solitaire", "tetris", "brawl",
    )

    private val SOCIAL_PHRASES = listOf("google meet", "dating app")
    private val SOCIAL_TOKENS = setOf(
        "whatsapp", "telegram", "signal", "discord", "slack", "messenger",
        "messages", "messaging", "mms", "sms", "dialer", "phone", "telecom",
        "contacts", "instagram", "facebook", "twitter", "threads",
        "snapchat", "linkedin", "reddit", "mastodon", "bluesky", "wechat",
        "viber", "zoom", "teams", "skype", "facetime", "tinder", "bumble",
        "hinge", "social", "chat", "talk", "meet", "forum",
    )

    private val MEDIA_PHRASES = listOf("prime video", "yt music", "apple music", "voice recorder")
    private val MEDIA_TOKENS = setOf(
        "spotify", "youtube", "ytmusic", "music", "audio", "podcast", "podcasts",
        "pocketcasts", "overcast", "soundcloud", "tidal", "deezer", "pandora",
        "netflix", "hulu", "disney", "disneyplus", "primevideo", "plex",
        "vlc", "twitch", "tiktok", "vimeo", "camera", "gallery", "photos",
        "lightroom", "snapseed", "vsco", "capcut", "recorder", "radio",
        "media", "player", "video", "cinema", "movie", "movies", "shazam", "sonos",
    )

    private val READING_PHRASES = listOf("apple books", "google news", "new york times", "washington post")
    private val READING_TOKENS = setOf(
        "kindle", "books", "book", "ebook", "audible", "audiobooks", "libby",
        "goodreads", "medium", "substack", "pocket", "instapaper", "readwise",
        "feedly", "news", "nytimes", "guardian", "washingtonpost", "economist",
        "bbc", "wikipedia", "reader", "comic", "comics", "manga", "webtoon", "press",
        "magazine", "magazines", "journalism",
    )

    private val FINANCE_PHRASES = listOf("google pay", "google wallet", "cash app", "apple card", "capital one", "wells fargo")
    private val FINANCE_TOKENS = setOf(
        "bank", "banking", "chase", "citi", "citibank", "wellsfargo", "amex",
        "capitalone", "paypal", "venmo", "cashapp", "zelle", "wise", "revolut",
        "monzo", "stripe", "robinhood", "coinbase", "schwab", "fidelity", "vanguard",
        "mint", "ynab", "wallet", "pay", "gpay", "finance", "financial", "credit",
        "crypto", "money", "budget", "expense", "expenses", "invest", "investing",
        "stock", "stocks", "trading", "ledger",
    )

    private val TRAVEL_PHRASES = listOf("air lines", "rental car", "google earth")
    private val TRAVEL_TOKENS = setOf(
        "maps", "map", "waze", "uber", "lyft", "grab", "bolt", "transit",
        "citymapper", "moovit", "airbnb", "booking", "expedia", "tripadvisor",
        "kayak", "skyscanner", "airline", "airlines", "flight", "flights",
        "delta", "united", "southwest", "marriott", "hilton", "hyatt", "hotel",
        "hotels", "compass", "gps", "navigation", "navigate", "parking", "weather",
        "earth", "travel", "trip", "trips", "taxi", "train", "rail", "metro", "bus",
    )

    private val PRODUCTIVITY_PHRASES = listOf("google docs", "google sheets", "google slides", "google drive", "to do")
    private val PRODUCTIVITY_TOKENS = setOf(
        "gmail", "mail", "email", "outlook", "protonmail", "spark", "calendar",
        "docs", "sheets", "slides", "drive", "dropbox", "onedrive", "nextcloud",
        "notion", "obsidian", "evernote", "keep", "notes", "note", "todo", "todoist",
        "ticktick", "tasks", "task", "trello", "asana", "linear", "jira", "figma",
        "miro", "word", "excel", "powerpoint", "office", "pdf", "acrobat",
        "translate", "classroom", "canvas", "anki", "workspace", "writer",
        "calculator", "pomodoro", "planner", "focus", "spreadsheet", "presentation",
    )

    private val UTILITY_PHRASES = listOf("file manager", "my files", "qr scanner", "smart home")
    private val UTILITY_TOKENS = setOf(
        "files", "filemanager", "fileexplorer", "documents", "browser", "chrome",
        "firefox", "brave", "edge", "opera", "duckduckgo", "safari", "vivaldi",
        "clock", "alarm", "deskclock", "timer", "stopwatch", "flashlight", "torch",
        "vpn", "wireguard", "authenticator", "1password", "bitwarden", "lastpass",
        "dashlane", "keepass", "qr", "barcode", "scanner", "remote", "assistant",
        "smartthings", "homeassistant", "speedtest", "terminal", "ssh", "termux",
        "github", "gitlab", "store", "vending", "fdroid", "aurora", "download",
        "downloads", "backup", "security", "cleaner", "widget", "widgets",
        "launcher", "theme", "themes", "keyboard", "gboard", "swiftkey",
        "health", "fitness", "strava", "garmin", "oura", "toolbox", "tools",
    )
}
