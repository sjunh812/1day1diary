package org.sjhstudio.diary.core.testing

import org.sjhstudio.diary.core.platform.NoTelemetrySink
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.platform.TelemetrySink

/** 시험용 사용 통계. 보내지 않고, 고정 표에 없는 이름은 바로 실패 */
val TestTelemetry = Telemetry(NoTelemetrySink, strict = true)

class RecordingTelemetrySink : TelemetrySink {
    val properties = mutableListOf<Pair<String, String>>()

    override fun setUserProperty(name: String, value: String) {
        properties += name to value
    }

    val events = mutableListOf<Pair<String, Map<String, String>>>()

    override fun log(event: String, params: Map<String, String>) {
        events += event to params
    }

    override fun setCustomKey(key: String, value: String) = Unit
}
