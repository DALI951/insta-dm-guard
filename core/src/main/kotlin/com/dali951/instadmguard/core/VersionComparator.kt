package com.dali951.instadmguard.core

object VersionComparator {

    fun isRemoteVersionNewer(installedVersion: String, remoteTag: String): Boolean {
        val localParts = parseNumericSegments(installedVersion)
        val remoteParts = parseNumericSegments(remoteTag)
        if (remoteParts.isEmpty()) return false
        if (localParts.isEmpty()) return true

        val maxLen = maxOf(localParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val localVal = localParts.getOrElse(i) { 0 }
            val remoteVal = remoteParts.getOrElse(i) { 0 }
            if (remoteVal != localVal) {
                return remoteVal > localVal
            }
        }
        return false
    }

    private fun parseNumericSegments(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split('.')
            .mapNotNull { part ->
                val digits = part.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
    }
}
