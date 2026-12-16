package com.tvhome.launcher

import android.graphics.Color

/**
 * Hand-set colors and one-line descriptions for well-known apps.
 * Apps not listed here get their color worked out from their own logo tile.
 * Matching is by package name first, then by the app's name on the TV.
 */
data class Brand(val tagline: String, val tileBg: Int, val glow: Int)

object Brands {
    private fun c(hex: String): Int = Color.parseColor(hex)

    private val brands: Map<String, Brand> = mapOf(
        "plex" to Brand("Your own movies and shows, plus free live TV.", c("#282A2D"), c("#E5A00D")),
        "youtube" to Brand("Subscriptions, live streams and everything you were just watching.", c("#FFFFFF"), c("#FF0033")),
        "netflix" to Brand("Series, films and the show you are halfway through.", c("#000000"), c("#E50914")),
        "prime video" to Brand("Movies, originals and everything on your watchlist.", c("#0F171E"), c("#1399FF")),
        "disney+" to Brand("Family favorites, big franchises and new releases.", c("#076975"), c("#02D6E8")),
        "hbo max" to Brand("Prestige series, blockbuster films and documentaries.", c("#000000"), c("#4F6984")),
        "hulu" to Brand("Next-day TV, originals and live channels.", c("#040405"), c("#1CE783")),
        "paramount+" to Brand("Shows, movies, sports and news.", c("#0064FF"), c("#0064FF")),
        "peacock" to Brand("Next-day shows, movies and live sports.", c("#000000"), c("#6C5CE7")),
        "pluto tv" to Brand("Free live channels and on-demand movies.", c("#000000"), c("#FFF200")),
        "spotify" to Brand("Music, podcasts and playlists.", c("#191414"), c("#1ED760")),
        "tubi" to Brand("Free movies and shows on demand.", c("#0A0019"), c("#45009D")),
        "twitch" to Brand("Live streams from creators and gamers.", c("#9146FF"), c("#9146FF")),
        "apple tv" to Brand("Apple originals, movies and shows.", c("#000000"), c("#8E8E93")),
        "youtube music" to Brand("Songs, albums, mixes and music videos.", c("#000000"), c("#FF0033")),
        "youtube tv" to Brand("Live TV channels, sports and your DVR.", c("#FFFFFF"), c("#FF0033")),
        "google play store" to Brand("Find and install new apps and games.", c("#FFFFFF"), c("#34A853"))
    )

    // Known Android TV package names (best effort; the name match below covers the rest).
    private val packages: Map<String, String> = mapOf(
        "com.plexapp.android" to "plex",
        "com.google.android.youtube.tv" to "youtube",
        "com.netflix.ninja" to "netflix",
        "com.amazon.amazonvideo.livingroom" to "prime video",
        "com.disney.disneyplus" to "disney+",
        "com.wbd.stream" to "hbo max",
        "com.hbo.hbonow" to "hbo max",
        "com.hulu.livingroomplus" to "hulu",
        "com.cbs.ott" to "paramount+",
        "com.peacocktv.peacockandroid" to "peacock",
        "tv.pluto.android" to "pluto tv",
        "com.spotify.tv.android" to "spotify",
        "com.tubitv" to "tubi",
        "tv.twitch.android.app" to "twitch",
        "tv.twitch.android.viewer" to "twitch",
        "com.apple.atve.androidtv.appletv" to "apple tv",
        "com.google.android.youtube.tvmusic" to "youtube music",
        "com.google.android.youtube.tvunplugged" to "youtube tv",
        "com.android.vending" to "google play store"
    )

    // Other names an app may show on the TV.
    private val aliases: Map<String, String> = mapOf(
        "max" to "hbo max",
        "amazon prime video" to "prime video",
        "peacock tv" to "peacock",
        "play store" to "google play store",
        "apple tv+" to "apple tv"
    )

    private fun key(packageName: String, label: String): String? {
        packages[packageName]?.let { return it }
        val l = label.trim().lowercase()
        if (brands.containsKey(l)) return l
        return aliases[l]
    }

    fun find(packageName: String, label: String): Brand? = key(packageName, label)?.let { brands[it] }

    /** The starter row: Plex first, then the most common apps that are installed. */
    fun defaultRow(apps: List<AppEntry>): MutableList<String> {
        val wanted = listOf("plex", "youtube", "netflix", "prime video", "disney+", "hbo max", "hulu")
        val out = mutableListOf<String>()
        for (w in wanted) {
            if (out.size >= 5) break
            val match = apps.firstOrNull { key(it.packageName, it.label) == w } ?: continue
            out.add(match.packageName)
        }
        return out
    }
}
