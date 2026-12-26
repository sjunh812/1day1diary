package org.sjhstudio.diary.core.migration

/**
 * 옛 앱 설정 파일(`shared_prefs/pref.xml`, `pref2.xml`)을 XML 글로 직접 읽음
 * `getSharedPreferences`로 열면 나중에 같은 이름으로 쓸 때 원본이 다시 쓰일 수 있어 안 씀
 */
object LegacyPrefs {
    /** 값은 String, Boolean, Int, Long, Float, Set<String> 중 하나 */
    fun parse(xml: String): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        STRING.findAll(xml).forEach { out[unescape(it.groupValues[1])] = unescape(it.groupValues[2]) }
        EMPTY_STRING.findAll(xml).forEach { out[unescape(it.groupValues[1])] = "" }
        SCALAR.findAll(xml).forEach { m ->
            val (type, name, value) = m.destructured
            val parsed: Any? =
                when (type) {
                    "boolean" -> value.toBooleanStrictOrNull()
                    "int" -> value.toIntOrNull()
                    "long" -> value.toLongOrNull()
                    "float" -> value.toFloatOrNull()
                    else -> null
                }
            if (parsed != null) out[unescape(name)] = parsed
        }
        SET.findAll(xml).forEach { m ->
            out[unescape(m.groupValues[1])] = SET_ITEM.findAll(m.groupValues[2]).map { unescape(it.groupValues[1]) }.toSet()
        }
        return out
    }

    /** 도중에 잘린 설정은 잠금 여부를 알 수 없어 복구 절차로 보냄 */
    internal fun lockPreferences(xml: String): Map<String, Any>? = if (complete(xml)) parse(xml) else null

    private fun complete(xml: String): Boolean {
        val map = xml.substringAfter("?>", xml).trim()
        return EMPTY_MAP.matches(map) ||
            (map.startsWith("<map>") && map.endsWith("</map>") && validEntries(map.removePrefix("<map>").removeSuffix("</map>")))
    }

    private fun validEntries(body: String): Boolean {
        var seenLock = false
        var index = 0
        while (index < body.length) {
            if (body[index].isWhitespace()) {
                index++
            } else {
                val entry = ENTRY.matchAt(body, index) ?: break
                val key = unescape(entry.value.substringAfter("name=\"").substringBefore('"'))
                if (key == "use_pw") {
                    if (seenLock || !LOCK_FLAG.matches(entry.value)) return false
                    seenLock = true
                }
                index = entry.range.last + 1
            }
        }
        return index == body.length
    }

    /** 잘린 설정은 비밀번호의 끝을 알 수 없어 사본에 값을 남기지 않음 */
    fun withoutPassword(xml: String): String {
        if (!complete(xml)) return "<map />"
        val clean = PASSWORD_LINE.replace(xml, "")
        return if ("password" in parse(clean)) "<map />" else clean
    }

    private fun unescape(text: String): String = ENTITY.replace(text) { m ->
        when (val name = m.groupValues[1]) {
            "amp" -> "&"

            "lt" -> "<"

            "gt" -> ">"

            "quot" -> "\""

            "apos" -> "'"

            else ->
                when {
                    name.startsWith("#x") -> name.drop(2).toIntOrNull(HEX_RADIX)
                    name.startsWith("#") -> name.drop(1).toIntOrNull()
                    else -> null
                }?.let { code -> if (code <= Char.MAX_VALUE.code) code.toChar().toString() else m.value } ?: m.value
        }
    }

    private const val HEX_RADIX = 16

    // 값 안 줄바꿈까지 넘는 `[\s\S]`. DOT_MATCHES_ALL은 공통 코드에 없음
    private val LOCK_FLAG = Regex("""<boolean\s+name="[^"]*"\s+value="(?:true|false)"\s*/>""")
    private val EMPTY_MAP = Regex("""<map\s*/>""")

    // 옛 SharedPreferences가 쓰는 항목만 허용. 손상된 값이 다음 항목의 닫는 태그와 짝지어지지 않게 함
    private val ENTRY = Regex(
        """<string\s+name="[^"]*"\s*(?:/>|>[^<]*</string>)|""" +
            """<(?:boolean|int|long|float)\s+name="[^"]*"\s+value="[^"]*"\s*/>|""" +
            """<set\s+name="[^"]*"\s*(?:/>|>\s*(?:<string(?:\s*/>|>[^<]*</string>)\s*)*</set>)"""
    )
    private val STRING = Regex("""<string\s+name="([^"]*)"\s*>([\s\S]*?)</string>""")
    private val EMPTY_STRING = Regex("""<string\s+name="([^"]*)"\s*/>""")
    private val SCALAR = Regex("""<(boolean|int|long|float)\s+name="([^"]*)"\s+value="([^"]*)"\s*/>""")
    private val SET = Regex("""<set\s+name="([^"]*)"\s*>([\s\S]*?)</set>""")
    private val SET_ITEM = Regex("""<string>([\s\S]*?)</string>""")
    private val ENTITY = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos);""")

    /**
     * 비밀번호 줄
     * 앞 들여쓰기와 뒤 줄바꿈까지 함께 뺌
     */
    private val PASSWORD_LINE =
        Regex("""[ \t]*<string\s+name="password"\s*(?:/>|>[\s\S]*?</string>)[ \t]*\r?\n?""")
}
