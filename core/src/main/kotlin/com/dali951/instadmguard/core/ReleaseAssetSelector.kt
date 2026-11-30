package com.dali951.instadmguard.core

data class GithubAssetCandidate(
    val name: String,
    val downloadUrl: String
)

object ReleaseAssetSelector {
    private const val PREFERRED_ASSET_NAME = "InstaDMGuard.apk"

    fun pickApkUrl(assets: List<GithubAssetCandidate>, fallbackUrl: String): String {
        val apkAssets = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        if (apkAssets.isEmpty()) return fallbackUrl

        val exact = apkAssets.firstOrNull { it.name.equals(PREFERRED_ASSET_NAME, ignoreCase = true) }
        return (exact ?: apkAssets.first()).downloadUrl
    }
}
