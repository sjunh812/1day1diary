package org.sjhstudio.diary.feature.migration

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.sjhstudio.diary.core.migration.LegacyMigration
import org.sjhstudio.diary.core.migration.SupportBundle
import org.sjhstudio.diary.core.migration.exportDateStamp
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.platform.saveTarget
import org.sjhstudio.diary.core.ui.rememberSystemDialog
import org.sjhstudio.diary.feature.migration.resources.Res
import org.sjhstudio.diary.feature.migration.resources.migration_export_failed
import org.sjhstudio.diary.feature.migration.resources.migration_export_file_name
import org.sjhstudio.diary.feature.migration.resources.migration_mail_body
import org.sjhstudio.diary.feature.migration.resources.migration_mail_missing
import org.sjhstudio.diary.feature.migration.resources.migration_mail_subject
import org.sjhstudio.diary.feature.migration.resources.support_failed
import org.sjhstudio.diary.feature.migration.resources.support_file_name
import org.sjhstudio.diary.feature.migration.resources.support_mail_body
import org.sjhstudio.diary.feature.migration.resources.support_mail_subject

/** 옛 앱 문의처(contracts/migration-flow.md "문의하기") */
private const val SUPPORT_EMAIL = "sjunh812@naver.com"

@Composable
actual fun rememberMigrationActions(onMessage: MigrationMessage): MigrationActions? = rememberActions(onMessage)

@Composable
private fun rememberActions(
    onMessage: MigrationMessage,
    context: Context = LocalContext.current,
    migration: LegacyMigration = koinInject(),
    bundle: SupportBundle = koinInject(),
    export: OriginalExportWriter = koinInject()
): MigrationActions {
    val scope = rememberCoroutineScope()

    // 파일을 읽거나 공유 주소를 만들다 실패하면 [failed]를 알림. 화면 범위에서 예외가 새면 앱이 꺼짐
    fun attempt(failed: suspend () -> String, block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onMessage.show(failed())
            }
        }
    }
    val noMail: suspend () -> String = { getString(Res.string.migration_mail_missing, SUPPORT_EMAIL) }
    val systemDialog = rememberSystemDialog()
    // 저장 창(SAF): 사용자가 고른 곳에만 씀
    val saver =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
            systemDialog.closed()
            if (uri != null) export.write(context.contentResolver.saveTarget(uri))
        }
    return remember(saver) {
        MigrationActions(
            exportOriginal = {
                attempt({
                    systemDialog.closed()
                    getString(Res.string.migration_export_failed)
                }) {
                    val name = getString(Res.string.migration_export_file_name, exportDateStamp(currentDate()))
                    systemDialog.open { saver.launch(name) }
                }
            },
            contact = {
                attempt(noMail) {
                    val summary = migration.supportSummary()
                    val version = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull().orEmpty()
                    val body =
                        getString(
                            Res.string.migration_mail_body,
                            version,
                            "Android ${Build.VERSION.RELEASE}",
                            summary.failure?.step?.id ?: "-",
                            summary.failure?.kind?.name ?: "-",
                            summary.attempt.toString(),
                            summary.entriesBucket,
                            summary.photosBucket,
                            summary.unreadableBucket
                        )
                    val intent =
                        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                            putExtra(Intent.EXTRA_SUBJECT, getString(Res.string.migration_mail_subject))
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        onMessage.show(noMail())
                    }
                }
            },
            contactWithAttachment = {
                attempt({ getString(Res.string.support_failed) }) {
                    val today = currentDate()
                    val fileName = getString(Res.string.support_file_name, exportDateStamp(today))
                    // 사용자가 "첨부해서 문의"를 고를 때만 만듦
                    // 하루가 지나면 이전 후속 작업이 지움
                    val file = withContext(Dispatchers.IO) { runCatching { bundle.create(fileName) }.getOrNull() }
                    if (file == null) {
                        onMessage.show(getString(Res.string.support_failed))
                        return@attempt
                    }
                    val uri = withContext(Dispatchers.IO) {
                        FileProvider.getUriForFile(context, "${context.packageName}.support", file.toFile())
                    }
                    val summary = migration.supportSummary()
                    val version = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull().orEmpty()
                    val body =
                        getString(Res.string.support_mail_body, version, "Android ${Build.VERSION.RELEASE}", summary.unreadableBucket)
                    // 첨부가 있으면 SENDTO 대신 SEND. 메일 앱만 고르게 mailto 선택자 추가(Android 공통 인텐트 문서)
                    val intent =
                        Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                            putExtra(Intent.EXTRA_SUBJECT, getString(Res.string.support_mail_subject))
                            putExtra(Intent.EXTRA_TEXT, body)
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri(null, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            selector = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
                        }
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        onMessage.show(noMail())
                    }
                }
            }
        )
    }
}
