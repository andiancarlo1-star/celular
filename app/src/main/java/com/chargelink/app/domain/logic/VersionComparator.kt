package com.chargelink.app.domain.logic

/**
 * Compara versiones del tipo "1.2.3" (acepta prefijo "v" y sufijos como
 * "-beta" que se ignoran). Lógica pura, sin dependencias de Android.
 */
object VersionComparator {

    /** Devuelve > 0 si [a] es más nueva que [b], < 0 si es más vieja, 0 si son iguales. */
    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        val size = maxOf(pa.size, pb.size)
        for (i in 0 until size) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    private fun parts(version: String): List<Int> = version
        .trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .substringBefore('+')
        .split('.')
        .map { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}
