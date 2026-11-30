package com.infinity.kairos

import com.infinity.kairos.domain.platform.AvatarRemoteAddress
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDataDelegateProtocol
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionResponseAllow
import platform.Foundation.NSURLSessionResponseCancel
import platform.Foundation.NSURLSessionTask
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosAvatarRemoteSource : AvatarRemoteSource {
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

    @OptIn(ExperimentalForeignApi::class)
    private suspend fun fetchImage(address: String): ByteArray =
        suspendCancellableCoroutine { continuation ->
            val url = NSURL.URLWithString(address)
            if (url == null || !isQlogoHttpsUrl(url)) {
                continuation.resumeWithException(IllegalArgumentException("Invalid avatar address"))
                return@suspendCancellableCoroutine
            }

            val configuration = NSURLSessionConfiguration.ephemeralSessionConfiguration().apply {
                timeoutIntervalForRequest = REQUEST_TIMEOUT_SECONDS
                timeoutIntervalForResource = RESOURCE_TIMEOUT_SECONDS
            }
            val delegate = BoundedAvatarDownloadDelegate(continuation)
            val session = NSURLSession.sessionWithConfiguration(configuration, delegate, null)
            val task = session.dataTaskWithURL(url)
            delegate.attachSession(session)
            continuation.invokeOnCancellation {
                task.cancel()
                session.invalidateAndCancel()
            }
            task.resume()
        }

    @OptIn(ExperimentalForeignApi::class)
    private class BoundedAvatarDownloadDelegate(
        private val continuation: kotlinx.coroutines.CancellableContinuation<ByteArray>,
    ) : NSObject(), NSURLSessionDataDelegateProtocol {
        private val buffer = ByteArray(MAX_AVATAR_BYTES)
        private var bytesRead = 0
        private var session: NSURLSession? = null
        private var failureMessage: String? = null

        fun attachSession(value: NSURLSession) {
            session = value
        }

        override fun URLSession(
            session: NSURLSession,
            dataTask: NSURLSessionDataTask,
            didReceiveResponse: NSURLResponse,
            completionHandler: (platform.Foundation.NSURLSessionResponseDisposition) -> Unit,
        ) {
            val httpResponse = didReceiveResponse as? NSHTTPURLResponse
            when {
                httpResponse == null || httpResponse.statusCode !in 200L..299L -> {
                    failureMessage = "Avatar server returned an unsuccessful response"
                    completionHandler(NSURLSessionResponseCancel)
                }
                !isQlogoHttpsUrl(didReceiveResponse.URL) -> {
                    failureMessage = "Avatar server redirected to an unsupported address"
                    completionHandler(NSURLSessionResponseCancel)
                }
                didReceiveResponse.MIMEType?.startsWith("image/", ignoreCase = true) != true -> {
                    failureMessage = "Avatar server returned a non-image response"
                    completionHandler(NSURLSessionResponseCancel)
                }
                didReceiveResponse.expectedContentLength > MAX_AVATAR_BYTES.toLong() -> {
                    failureMessage = "Avatar image exceeds the size limit"
                    completionHandler(NSURLSessionResponseCancel)
                }
                else -> completionHandler(NSURLSessionResponseAllow)
            }
        }

        override fun URLSession(
            session: NSURLSession,
            dataTask: NSURLSessionDataTask,
            didReceiveData: NSData,
        ) {
            val chunkSize = didReceiveData.length.toInt()
            if (bytesRead + chunkSize > MAX_AVATAR_BYTES) {
                failureMessage = "Avatar image exceeds the size limit"
                dataTask.cancel()
                return
            }
            val chunk = didReceiveData.bytes?.readBytes(chunkSize)
            if (chunk == null) {
                failureMessage = "Avatar data could not be read"
                dataTask.cancel()
                return
            }
            chunk.copyInto(buffer, destinationOffset = bytesRead)
            bytesRead += chunkSize
        }

        override fun URLSession(
            session: NSURLSession,
            task: NSURLSessionTask,
            willPerformHTTPRedirection: NSHTTPURLResponse,
            newRequest: NSURLRequest,
            completionHandler: (NSURLRequest?) -> Unit,
        ) {
            if (isQlogoHttpsUrl(newRequest.URL)) {
                completionHandler(newRequest)
            } else {
                failureMessage = "Avatar server redirected to an unsupported address"
                completionHandler(null)
            }
        }

        override fun URLSession(
            session: NSURLSession,
            task: NSURLSessionTask,
            didCompleteWithError: NSError?,
        ) {
            if (!continuation.isActive) return
            val failure = failureMessage
            when {
                failure != null -> continuation.resumeWithException(IllegalStateException(failure))
                didCompleteWithError != null ->
                    continuation.resumeWithException(IllegalStateException("Avatar download failed"))
                bytesRead == 0 ->
                    continuation.resumeWithException(IllegalStateException("Avatar image is empty"))
                else -> {
                    continuation.resume(buffer.copyOf(bytesRead))
                }
            }
            this.session?.finishTasksAndInvalidate()
        }
    }

    private companion object {
        const val MAX_AVATAR_BYTES = 4 * 1024 * 1024
        const val REQUEST_TIMEOUT_SECONDS = 15.0
        const val RESOURCE_TIMEOUT_SECONDS = 30.0

        fun isQlogoHttpsUrl(url: NSURL?): Boolean {
            if (!url?.scheme.equals("https", ignoreCase = true)) return false
            val host = url?.host?.lowercase() ?: return false
            return host == "qlogo.cn" || host.endsWith(".qlogo.cn")
        }
    }
}
