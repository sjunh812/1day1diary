package org.sjhstudio.diary.core.model

/** 앞 [count]자. 끝에 걸린 이모지는 반쪽을 남기지 않고 통째로 뺌 */
fun String.takeWhole(count: Int): String = if (length <= count) this else substring(0, wholeIndex(count))

/** [index]가 이모지 한가운데면 그 이모지 앞 자리 */
fun CharSequence.wholeIndex(index: Int): Int =
    if (index in 1 until length && this[index - 1].isHighSurrogate() && this[index].isLowSurrogate()) index - 1 else index
