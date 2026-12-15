package org.sjhstudio.diary.core.ui.badge

/**
 * 배지 그림이 쓰이는 크기
 * 작은 그림은 88dp까지(모음·카드·토스트), 큰 그림은 184dp까지(상세·받는 카드·공유). 모두 4배 화면 기준
 */
enum class BadgeFace(internal val suffix: String) {
    SMALL(""),
    LARGE("_large"),
    BACK("_back")
}
