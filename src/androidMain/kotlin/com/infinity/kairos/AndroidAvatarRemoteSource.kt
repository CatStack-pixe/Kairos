package com.infinity.kairos

import com.infinity.kairos.domain.platform.AvatarRemoteAddress
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidAvatarRemoteSource : AvatarRemoteSource {
    override suspend fun fetchQqAvatar(qqNumber: String): ByteArray {
        val url = AvatarRemoteAddress.qqAvatarUrl(qqNumber)
        return fetchImage(url)
    }

    override suspend fun fetchWechatAvatar(avatarUrl: String): ByteArray {
        require(AvatarRemoteAddress.isAllowedWechatAvatarUrl(avatarUrl)) {
            "Unsupported avatar address"
        }
        return fetchImage(avatarUrl.trim())
    }

    private suspend fun fetchImage(address: String): ByteArray = withContext(Dispatchers.IO) {
        var currentUrl = URL(address)
        var redirectCount = 0
        var downloaded: ByteArray? = null
        while (downloaded == null) {
            check(currentUrl.protocol == "https" && isQlogoHost(currentUrl.host)) {
                "Avatar server redirected to an unsupported address"
            }
            val connection = currentUrl.openConnection() as? HttpsURLConnection
                ?: error("Avatar server did not use HTTPS")

            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("Accept", "image/*")
                connection.instanceFollowRedirects = false

                val status = connection.responseCode
                if (status in 300..399) {
                    check(redirectCount < MAX_REDIRECTS) {
                        "Avatar server redirected too many times"
                    }
                    val location = connection.getHeaderField("Location")
                        ?: error("Avatar server returned an invalid redirect")
                    currentUrl = URL(currentUrl, location)
                    redirectCount += 1
                    continue
                }

                check(status in 200..299) { "Avatar server returned HTTP $status" }

                val contentType = connection.contentType.orEmpty()
                check(contentType.startsWith("image/", ignoreCase = true)) {
                    "Avatar server returned a non-image response"
                }

                val contentLength = connection.contentLengthLong
                check(contentLength == -1L || contentLength in 0..MAX_AVATAR_BYTES.toLong()) {
                    "Avatar image exceeds the size limit"
                }

                val bytes = connection.inputStream.use { it.readLimited(MAX_AVATAR_BYTES) }
                check(bytes.isNotEmpty()) {
                    "Avatar image is empty or exceeds the size limit"
                }
                downloaded = bytes
            } finally {
                connection.disconnect()
            }
        }
        checkNotNull(downloaded)
    }

    private fun isQlogoHost(host: String): Boolean {
        val normalized = host.lowercase()
        return normalized == "qlogo.cn" || normalized.endsWith(".qlogo.cn")
    }

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            check(output.size() + count <= limit) { "Avatar image exceeds the size limit" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 10_000
        const val MAX_REDIRECTS = 3
        const val MAX_AVATAR_BYTES = 4 * 1024 * 1024
    }
}
