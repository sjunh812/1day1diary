package org.sjhstudio.diary.core.platform

import platform.Foundation.NSURLCache

// 2.8.0까지 드라이브 백업과 날씨 요청 주소가 공유 캐시에 남았음
actual fun clearNetworkCache() = NSURLCache.sharedURLCache.removeAllCachedResponses()
