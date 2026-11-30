package com.infinity.kairos.domain.platform

object AvatarRemoteAddress {
    fun isValidQqNumber(value: String): Boolean =
        value.length in 5..12 && value.all { it in '0'..'9' }

    fun qqAvatarUrl(qqNumber: String): String {
        require(isValidQqNumber(qqNumber)) { "Invalid QQ number" }
        return "https://q1.qlogo.cn/g?b=qq&nk=$qqNumber&s=640"
    }

    fun isAllowedWechatAvatarUrl(value: String): Boolean {
        val url = value.trim()
        if (!url.startsWith("https://", ignoreCase = true)) return false

        val authority = url.substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        if (authority.isBlank() || '@' in authority || ':' in authority) return false

        val host = authority.lowercase()
        return host == "qlogo.cn" || host.endsWith(".qlogo.cn")
    }
}

interface AvatarRemoteSource {
    suspend fun fetchQqAvatar(qqNumber: String): ByteArray

    suspend fun fetchWechatAvatar(avatarUrl: String): ByteArray
}
