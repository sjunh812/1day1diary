package org.sjhstudio.diary.core.drive

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

// 기본 캐시는 받은 백업을 디스크에 남길 수 있음
actual fun driveHttpClient(): HttpClient = HttpClient(Darwin) {
    expectSuccess = false
    followRedirects = false
    engine { configureSession { setURLCache(null) } }
}
