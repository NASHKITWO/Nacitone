package com.nacitone.desktop

import com.nacitone.innertube.models.SongItem

enum class Repeat { Off, All, One }

/** Antrean putar yang tidak bisa diubah: setiap operasi mengembalikan antrean baru. */
data class PlayQueue(
    val items: List<SongItem> = emptyList(),
    val index: Int = -1,
    val repeat: Repeat = Repeat.Off,
) {
    val current: SongItem? get() = items.getOrNull(index)
    val hasNext: Boolean get() = index in 0 until items.lastIndex
    val hasPrevious: Boolean get() = index > 0

    /** Pindah ke [target]; null bila di luar daftar. */
    fun jump(target: Int): PlayQueue? = if (target in items.indices) copy(index = target) else null

    /** Ada lagu berikutnya, termasuk kembali ke awal bila mode ulang semua. */
    val canAdvance: Boolean get() = current != null && (hasNext || repeat == Repeat.All)

    /** Lagu berikutnya; null bila sudah di akhir (kecuali ulang semua, yang kembali ke lagu pertama). */
    fun next(): PlayQueue? =
        when {
            hasNext -> copy(index = index + 1)
            current != null && repeat == Repeat.All -> copy(index = 0)
            else -> null
        }

    /** Lagu sebelumnya; tetap di lagu pertama bila sudah di awal. */
    fun previous(): PlayQueue = if (hasPrevious) copy(index = index - 1) else this
}

/** Menghitung kegagalan berturut-turut agar lompat otomatis tidak berputar selamanya. */
class ErrorBudget(private val max: Int = 3) {
    private var count = 0

    /** Catat kegagalan; true bila masih boleh melompat ke lagu berikutnya. */
    fun failAndCanSkip(): Boolean = ++count <= max

    fun reset() {
        count = 0
    }
}

/** 0 detik -> "0:00", 65 detik -> "1:05", 3700 detik -> "1:01:40". Nilai negatif dianggap 0. */
fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L)) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
