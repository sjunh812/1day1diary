package org.sjhstudio.diary.core.export

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale

internal actual fun deviceRegion(): String? = NSLocale.currentLocale.countryCode
