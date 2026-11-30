package com.infinity.kairos

import com.infinity.kairos.domain.platform.AvatarRemoteAddress
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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

    private suspend fun fetchImage(address: String): ByteArray =
        suspendCancellableCoroutine { continuation ->
            val activeConnection = AtomicReference<HttpsURLConnection?>()
            val timeoutTask = DOWNLOAD_TIMEOUT_EXECUTOR.schedule(
                {
                    continuation.cancel(CancellationException("Avatar download timed out"))
                },
                DOWNLOAD_TIMEOUT_MS,
                TimeUnit.MILLISECONDS,
            )
            continuation.invokeOnCancellation {
                timeoutTask.cancel(false)
                activeConnection.getAndSet(null)?.disconnect()
            }
            Dispatchers.IO.dispatch(continuation.context) {
                try {
                    if (continuation.isActive) {
                        continuation.resume(
                            fetchImageBlocking(address, activeConnection, continuation),
                        )
                    }
                } catch (error: Throwable) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } finally {
                    timeoutTask.cancel(false)
                }
            }
        }

    private fun fetchImageBlocking(
        address: String,
        activeConnection: AtomicReference<HttpsURLConnection?>,
        continuation: CancellableContinuation<ByteArray>,
    ): ByteArray {
        val deadlineNanos = System.nanoTime() + DOWNLOAD_TIMEOUT_NANOS
        var currentUrl = URL(address)
        var redirectCount = 0
        var downloaded: ByteArray? = null
        while (downloaded == null) {
            checkDownloadActive(continuation, deadlineNanos)
            check(currentUrl.protocol == "https" && isQlogoHost(currentUrl.host)) {
                "Avatar server redirected to an unsupported address"
            }
            val connection = currentUrl.openConnection() as? HttpsURLConnection
                ?: error("Avatar server did not use HTTPS")
            activeConnection.set(connection)

            try {
                checkDownloadActive(continuation, deadlineNanos)
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("Accept", "image/*")
                connection.instanceFollowRedirects = false

                val status = connection.responseCode
                checkDownloadActive(continuation, deadlineNanos)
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

                val bytes = connection.inputStream.use {
                    it.readLimited(MAX_AVATAR_BYTES, continuation, deadlineNanos)
                }
                check(bytes.isNotEmpty()) {
                    "Avatar image is empty or exceeds the size limit"
                }
                downloaded = bytes
            } finally {
                connection.disconnect()
                activeConnection.compareAndSet(connection, null)
            }
        }
        return checkNotNull(downloaded)
    }

    private fun isQlogoHost(host: String): Boolean {
        val normalized = host.lowercase()
        return normalized == "qlogo.cn" || normalized.endsWith(".qlogo.cn")
    }

    private fun InputStream.readLimited(
        limit: Int,
        continuation: CancellableContinuation<ByteArray>,
        deadlineNanos: Long,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            checkDownloadActive(continuation, deadlineNanos)
            val count = read(buffer)
            checkDownloadActive(continuation, deadlineNanos)
            if (count < 0) break
            check(output.size() + count <= limit) { "Avatar image exceeds the size limit" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun checkDownloadActive(
        continuation: CancellableContinuation<ByteArray>,
        deadlineNanos: Long,
    ) {
        if (!continuation.isActive) throw CancellationException("Avatar download cancelled")
        check(System.nanoTime() < deadlineNanos) { "Avatar download timed out" }
    }

    private companion object {
        val DOWNLOAD_TIMEOUT_EXECUTOR = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "KairosAvatarDeadline").apply { isDaemon = true }
        }
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 10_000
        const val DOWNLOAD_TIMEOUT_MS = 30_000L
        const val DOWNLOAD_TIMEOUT_NANOS = DOWNLOAD_TIMEOUT_MS * 1_000_000L
        const val MAX_REDIRECTS = 3
        const val MAX_AVATAR_BYTES = 4 * 1024 * 1024
    }
}
