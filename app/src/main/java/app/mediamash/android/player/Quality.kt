package app.mediamash.android.player

/** Mirror webOS `player/quality.ts` — higher is better. */
fun qualityRank(quality: String?): Int {
    if (quality.isNullOrBlank()) return -1
    val s = quality.lowercase().trim()
    when {
        Regex("4k|uhd|ultra").containsMatchIn(s) -> return 2160
        "2160" in s -> return 2160
        Regex("1440|qhd|2k").containsMatchIn(s) -> return 1440
        Regex("1080|fhd|full\\s*hd").containsMatchIn(s) -> return 1080
        "720" in s -> return 720
        Regex("\\bhd\\b").containsMatchIn(s) -> return 720
        "540" in s -> return 540
        Regex("480|sd").containsMatchIn(s) -> return 480
        "360" in s -> return 360
        "240" in s -> return 240
    }
    val match = Regex("(\\d{3,4})\\s*p?\\b").find(s)
    return match?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

fun <T> List<T>.sortedByQuality(qualityOf: (T) -> String?): List<T> =
    sortedByDescending { qualityRank(qualityOf(it)) }
