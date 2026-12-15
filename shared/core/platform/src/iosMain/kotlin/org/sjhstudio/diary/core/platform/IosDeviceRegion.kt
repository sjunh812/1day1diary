package org.sjhstudio.diary.core.platform

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale

/** 설정 > 일반 > 언어 및 지역의 지역 */
class IosDeviceRegion : DeviceRegion {
    override fun country(): String? = NSLocale.currentLocale.countryCode
}
