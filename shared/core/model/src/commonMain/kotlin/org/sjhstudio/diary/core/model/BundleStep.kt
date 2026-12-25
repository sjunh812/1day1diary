package org.sjhstudio.diary.core.model

/** 파일로 백업하기가 어디까지 왔는지. 만드는 동안 적어 두어, 앱이 꺼진 뒤에도 남아 있으면 끝나지 못한 것 */
enum class BundleStep {
    /** 담을 것을 모으거나 앱 안에 먼저 만듦. 고른 자리에는 아직 쓰지 않음 */
    PREPARING,

    /** 고른 자리에 쓰는 중. 이때 앱이 꺼지면 쓰다 만 파일이 남음 */
    WRITING,

    /** 앱 안에 다 만들고 저장 창을 띄움. 이때 앱이 꺼지면 저장했는지 알 수 없음 */
    PLACING;

    companion object {
        fun fromName(name: String?): BundleStep? = entries.firstOrNull { it.name == name }
    }
}
