package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import platform.Foundation.NSCachedURLResponse
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.NSURLCache
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLResponse
import platform.posix.usleep

class NetworkCacheIosTest {
    @Test
    fun responses_left_by_earlier_versions_are_removed() {
        val url = NSURL(string = "https://example.com/weather?lat=37.57&lon=126.98")
        val request = NSURLRequest(uRL = url)
        val response = NSURLResponse(uRL = url, MIMEType = "text/plain", expectedContentLength = 0, textEncodingName = null)
        NSURLCache.sharedURLCache.storeCachedResponse(NSCachedURLResponse(response, NSData()), request)
        assertNotNull(NSURLCache.sharedURLCache.cachedResponseForRequest(request))

        clearNetworkCache()

        // 시스템이 뒤에서 지워 끝날 때까지 기다림
        val gone = (1..100).any {
            usleep(20_000u)
            NSURLCache.sharedURLCache.cachedResponseForRequest(request) == null
        }
        assertTrue(gone)
    }
}
