package org.sjhstudio.diary.core.data

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okio.Source
import okio.use
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.model.PhotoProgress
import org.sjhstudio.diary.core.model.PhotoRun
import org.sjhstudio.diary.core.model.RESTORE_FROM_FILE
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.core.model.RollbackRun
import org.sjhstudio.diary.core.model.WaitingPhotos
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.platform.SaveTarget

/** 묶음 파일 만들기 */
interface BundleFiles {
    /** 파일로 만들면 담길 수와 어림 크기 */
    suspend fun bundleEstimate(): BundleEstimate

    /** 앱 안에 [name]으로 먼저 만들 자리. 다 만들었으면 [stagedPlaced]나 [dropStaged]로 끝냄 */
    fun stagedTarget(name: String): SaveTarget

    /**
     * 앱 안에 다 만든 파일을 사용자가 저장 창([pick])에서 고른 곳에 둠. [pick]이 돌려준 이름을 그대로 돌려주고, 두지 않았으면 null
     * 도중에 앱이 꺼지면 어디서 멈췄는지 다음에 [takeStoppedBundle]이 알림
     */
    suspend fun placeStaged(pick: suspend () -> String?): String?

    /** 사용자가 고른 곳에 둔 뒤 부름. 내보냈다고 적고 앱 안의 파일을 지움 */
    suspend fun stagedPlaced()

    /** 앱 안에 다 만든 파일을 두지 않고 지움 */
    suspend fun dropStaged()

    /** 일기와 사진을 zip 하나로 [target]에 스트리밍으로 씀 */
    suspend fun writeBundle(target: SaveTarget, onProgress: (done: Int, total: Int) -> Unit)

    /**
     * 앱이 꺼져 끝나지 못한 묶음 파일 만들기가 있으면 멈춘 곳을 한 번 돌려줌
     * 없거나 지금 만드는 중이면 null. 앱 안에 남은 파일은 멈춘 곳이 없어도 지움
     */
    suspend fun takeStoppedBundle(): BundleStep?

    /**
     * 사용자가 고른 자리에 묶음 파일을 만듦. 결과는 [target]에 남음
     * 쓰다 만 파일이 완성본 이름으로 남으면 나중에 그 파일로 복원을 시도하게 되므로 지움
     * 다 쓴 뒤의 곁일(합치기 기준값, 임시 폴더)이 실패하거나 그사이 멈추라고 해도 저장한 것
     */
    suspend fun saveBundle(target: SaveTarget, onProgress: (done: Int, total: Int) -> Unit) {
        try {
            withContext(Dispatchers.IO) { writeBundle(target, onProgress) }
        } catch (error: CancellationException) {
            if (!target.saved) throw error
        } catch (_: Exception) {
            // 저장했는지는 [target]이 앎
        } finally {
            // 시작도 못 하고 멈추면 저장 창이 만든 빈 파일이 남음
            target.discard()
        }
    }
}

/**
 * 화면이 쓰는 복원하기 입구
 * 일기 내용은 여기를 지나지 않고 숫자만 지나감
 */
interface RestoreRepository :
    BundleFiles,
    SavedBackups,
    PreparedBackups {
    val state: StateFlow<RestoreState>

    /** 드라이브의 백업 목록. 읽지 못하면 까닭과 함께 실패 */
    suspend fun backups(): BackupList

    /**
     * 화면에 보인 백업([shown])을 합치고 사진을 받음
     * 지금 기기의 일기는 지우지 않음
     */
    fun merge(shown: RestorePreparation.Ready)

    /**
     * 지금 일기를 화면에 보인 백업([shown])으로 바꿈
     * 사본을 만들어 7일 동안 되돌릴 수 있음
     */
    fun replace(shown: RestorePreparation.Ready)

    /** 실패한 복원을 같은 방식으로 다시 시도 */
    fun retry()

    /** 되돌릴 수 있는 동안만 값이 있음 */
    val rollback: Flow<RollbackInfo?>

    /**
     * 바꾸기 전으로 돌아감
     * 복원이나 백업이 돌고 있으면 끝날 때까지 기다림
     * 되돌리지 못하면 false
     */
    suspend fun rollBack(): Boolean

    /** 되돌리기 진행. 화면을 떠났다 돌아와도 결과가 보임 */
    val rollbackRun: StateFlow<RollbackRun>

    /**
     * 드라이브에서 지워진 백업 폴더를 새로 만듦
     * 알림을 끈 사람도 볼 수 있게 화면에서도 알림
     */
    val folderRecreated: Flow<Boolean>

    fun dismissFolderRecreated()

    /** 결과 화면을 닫을 때 호출 */
    fun dismiss()

    /**
     * 앱을 열 때와 네트워크가 돌아올 때 호출
     * 전에 다 못 받은 사진을 이어 받음
     * 지금은 받을 수 없어 나중에 다시 불러야 하면 true
     */
    suspend fun resumePhotos(): Boolean

    /** 사용자가 누른 지금 받기. 모바일 데이터여도 이번만 받음 */
    fun fetchPhotosNow()

    /**
     * 받다가 멈췄거나 받는 중인 사진
     * 받을 수 있는 사진이 없으면 null
     * 백업에 없어 받을 수 없는 사진은 세지 않음
     */
    val waitingPhotos: Flow<WaitingPhotos?>

    /**
     * 사진을 받는 동안의 진행
     * 받고 있지 않으면 null
     */
    val photoProgress: StateFlow<PhotoProgress?>

    /**
     * 마지막으로 끝난 사진 받기의 결과
     * 흐름은 빠른 값을 건너뛰므로 끝 값은 여기서 읽음
     */
    val lastPhotoRun: PhotoRun?
}

/**
 * 복원하기 전에 백업을 받아 확인
 * 한 번에 하나만 쥐어, 다른 백업을 준비하면 앞의 것은 지워짐
 */
interface PreparedBackups {
    /** 지금 쥔 백업. 화면에 보인 것과 다르면 그 화면은 다시 받아야 함 */
    val prepared: RestorePreparation.Ready?

    /** 스냅샷을 받아 확인하고 쓰기 없이 결과 숫자를 냄 */
    suspend fun prepare(snapshotName: String): RestorePreparation

    /**
     * 사용자가 고른 파일을 앱 안으로 옮겨 확인
     * 미리보기는 [RESTORE_FROM_FILE]로 다시 읽음
     * [byteSize]를 알면 옮기기 전에 공간이 되는지 먼저 봄
     */
    suspend fun prepareFile(source: Source, byteSize: Long? = null): RestorePreparation

    /**
     * 백업을 권할지 정하려고 받아서 세어 봄
     * [prepared]는 바꾸지 않고, 받은 사본은 [prepare]가 다시 받지 않고 씀
     * 복원 중에는 [RestoreFailure.BUSY]
     */
    suspend fun look(snapshotName: String): RestorePreparation

    /** 복원하지 않고 화면을 닫을 때 호출. 그 화면에 보인 백업만 지움 */
    fun discard(shown: RestorePreparation.Ready)
}

/** 지난번에 읽어 둔 백업 목록. 드라이브에 묻기 전에 먼저 보여 줌 */
interface SavedBackups {
    /** 없거나 다른 계정의 것이면 빈 목록 */
    suspend fun savedBackups(): List<BackupEntry> = emptyList()
}

/**
 * 고른 파일을 [open]으로 열어 [prepareFile]에 넘기고 닫음
 * 크기를 묻고 여는 일은 입출력 스레드에서 함
 * 열지 못한 것도 끝까지 읽지 못한 것과 같음. 파일이 깨졌다고 하지 않음
 */
suspend fun RestoreRepository.prepareFile(open: () -> Source, byteSize: () -> Long?): RestorePreparation = withContext(Dispatchers.IO) {
    val source =
        try {
            open()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return@withContext RestorePreparation.Failed(RestoreFailure.UNREADABLE)
        }
    try {
        source.use { prepareFile(it, orElseOnFailure(null) { byteSize() }) }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        RestorePreparation.Failed(RestoreFailure.MISMATCH)
    }
}

/** 드라이브 백업 목록을 읽은 결과 */
sealed interface BackupList {
    data class Loaded(val entries: List<BackupEntry>) : BackupList

    /** 화면이 까닭에 맞는 할 일을 말하게 실패 종류를 함께 둠 */
    data class Failed(val kind: BackupFailure) : BackupList

    val entriesOrNull: List<BackupEntry>? get() = (this as? Loaded)?.entries
}
