package org.sjhstudio.diary.core.weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

// 기본 캐시는 요청 주소(뭉갠 좌표)를 디스크에 남김
actual fun weatherHttpClient(): HttpClient = HttpClient(Darwin) {
    expectSuccess = false
    engine { configureSession { setURLCache(null) } }
}
