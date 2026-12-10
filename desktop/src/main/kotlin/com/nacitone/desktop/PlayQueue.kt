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

    /** Sisipkan [song] tepat setelah lagu yang sedang diputar. */
    fun insertNext(song: SongItem): PlayQueue {
        if (items.isEmpty()) return copy(items = listOf(song), index = 0)
        val at = (index + 1).coerceIn(0, items.size)
        return copy(items = items.toMutableList().apply { add(at, song) })
    }

    /** Taruh [song] di akhir antrean. */
    fun append(song: SongItem): PlayQueue =
        if (items.isEmpty()) copy(items = listOf(song), index = 0) else copy(items = items + song)

    /** Buang lagu di [at]; lagu yang sedang diputar tidak bisa dibuang. */
    fun removeAt(at: Int): PlayQueue {
        if (at !in items.indices || at == index) return this
        return copy(items = items.filterIndexed { i, _ -> i != at }, index = if (at < index) index - 1 else index)
    }

    /** Pindahkan lagu dari [from] ke [to]; penunjuk lagu yang diputar ikut bergeser. */
    fun move(from: Int, to: Int): PlayQueue {
        if (from !in items.indices || to !in items.indices || from == to) return this
        val list = items.toMutableList()
        list.add(to, list.removeAt(from))
        val newIndex =
            when {
                from == index -> to
                from < index && to >= index -> index - 1
                from > index && to <= index -> index + 1
                else -> index
            }
        return copy(items = list, index = newIndex)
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
