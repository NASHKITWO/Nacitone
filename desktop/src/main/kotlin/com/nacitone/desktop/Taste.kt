package com.nacitone.desktop

import com.nacitone.innertube.models.SongItem

/**
 * Mengurutkan ulang kandidat antrean sesuai selera: artis yang sering diputar (riwayat terbaru bobotnya
 * lebih besar) dan artis dari lagu yang disukai naik ke depan, sedangkan lagu yang baru saja diputar turun.
 * Urutan asli dipertahankan untuk skor yang sama.
 */
object Taste {
    private const val RECENT_WINDOW = 30
    private const val RECENT_PENALTY = 3.0
    private const val LIKED_ARTIST_WEIGHT = 2.0
    private const val LIKED_SONG_BONUS = 1.0

    fun artistWeights(history: List<SongItem>, liked: List<SongItem>): Map<String, Double> {
        val w = HashMap<String, Double>()
        // history[0] = terbaru; bobot menurun pelan sesuai urutan
        history.forEachIndexed { i, s ->
            val decay = 1.0 / (1.0 + i / 20.0)
            s.artists.forEach { w.merge(key(it.id, it.name), decay, Double::plus) }
        }
        liked.forEach { s -> s.artists.forEach { w.merge(key(it.id, it.name), LIKED_ARTIST_WEIGHT, Double::plus) } }
        return w
    }

    fun rank(candidates: List<SongItem>, history: List<SongItem>, liked: List<SongItem>): List<SongItem> {
        if (candidates.size < 2) return candidates
        val weights = artistWeights(history, liked)
        val recentIds = history.take(RECENT_WINDOW).mapTo(HashSet()) { it.id }
        val likedIds = liked.mapTo(HashSet()) { it.id }
        fun score(s: SongItem): Double {
            var v = s.artists.sumOf { weights[key(it.id, it.name)] ?: 0.0 }.coerceAtMost(10.0)
            if (s.id in recentIds) v -= RECENT_PENALTY
            if (s.id in likedIds) v += LIKED_SONG_BONUS
            return v
        }
        return candidates.sortedByDescending { score(it) }
    }

    private fun key(id: String?, name: String) = id ?: name.lowercase()
}
