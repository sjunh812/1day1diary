package org.sjhstudio.diary.core.platform

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager

/**
 * 유심의 나라. 권한이 필요 없고 해외 로밍 중에도 그대로
 * 유심이 없으면 기기 언어의 지역. 앱 언어는 나라가 빠지거나 사는 곳과 달라 보지 않음
 */
class AndroidDeviceRegion(private val context: Context) : DeviceRegion {
    override fun country(): String? = context.getSystemService(TelephonyManager::class.java)?.simCountryIso?.ifBlank { null }
        ?: Resources.getSystem().configuration.locales[0]?.country?.ifBlank { null }
}
