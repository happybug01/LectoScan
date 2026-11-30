package com.lectoscan.update

object UpdateVersion {

    fun normalize(version: String): List<Int> {
        val clean = version.trim().removePrefix("v").removePrefix("V")
        return clean.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
    }

    fun isNewer(remote: String, current: String): Boolean {
        val r = normalize(remote)
        val c = normalize(current)
        val n = maxOf(r.size, c.size)
        for (i in 0 until n) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }
}
