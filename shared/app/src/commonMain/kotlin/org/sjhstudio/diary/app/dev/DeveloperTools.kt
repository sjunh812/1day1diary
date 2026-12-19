package org.sjhstudio.diary.app.dev

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.dev_ad_free
import org.sjhstudio.diary.app.resources.dev_available
import org.sjhstudio.diary.app.resources.dev_backup
import org.sjhstudio.diary.app.resources.dev_backup_alert
import org.sjhstudio.diary.app.resources.dev_backup_connected
import org.sjhstudio.diary.app.resources.dev_backup_lines
import org.sjhstudio.diary.app.resources.dev_backup_no_space
import org.sjhstudio.diary.app.resources.dev_backup_nudge
import org.sjhstudio.diary.app.resources.dev_backup_options
import org.sjhstudio.diary.app.resources.dev_backup_rollback
import org.sjhstudio.diary.app.resources.dev_crash
import org.sjhstudio.diary.app.resources.dev_fail
import org.sjhstudio.diary.app.resources.dev_free
import org.sjhstudio.diary.app.resources.dev_full_letter
import org.sjhstudio.diary.app.resources.dev_interstitial
import org.sjhstudio.diary.app.resources.dev_intro
import org.sjhstudio.diary.app.resources.dev_intros
import org.sjhstudio.diary.app.resources.dev_letter
import org.sjhstudio.diary.app.resources.dev_lock
import org.sjhstudio.diary.app.resources.dev_lock_forgot
import org.sjhstudio.diary.app.resources.dev_lock_insecure
import org.sjhstudio.diary.app.resources.dev_migration
import org.sjhstudio.diary.app.resources.dev_migration_done
import org.sjhstudio.diary.app.resources.dev_migration_photos
import org.sjhstudio.diary.app.resources.dev_migration_report
import org.sjhstudio.diary.app.resources.dev_note
import org.sjhstudio.diary.app.resources.dev_notification
import org.sjhstudio.diary.app.resources.dev_onboarding
import org.sjhstudio.diary.app.resources.dev_plan
import org.sjhstudio.diary.app.resources.dev_plus
import org.sjhstudio.diary.app.resources.dev_preview
import org.sjhstudio.diary.app.resources.dev_real
import org.sjhstudio.diary.app.resources.dev_reminder
import org.sjhstudio.diary.app.resources.dev_reminder_written
import org.sjhstudio.diary.app.resources.dev_required
import org.sjhstudio.diary.app.resources.dev_reset
import org.sjhstudio.diary.app.resources.dev_restore_check
import org.sjhstudio.diary.app.resources.dev_restore_failed
import org.sjhstudio.diary.app.resources.dev_restore_found
import org.sjhstudio.diary.app.resources.dev_restore_legacy
import org.sjhstudio.diary.app.resources.dev_restore_legacy_result
import org.sjhstudio.diary.app.resources.dev_restore_list
import org.sjhstudio.diary.app.resources.dev_restore_loading
import org.sjhstudio.diary.app.resources.dev_restore_no_space
import org.sjhstudio.diary.app.resources.dev_restore_result
import org.sjhstudio.diary.app.resources.dev_restore_running
import org.sjhstudio.diary.app.resources.dev_reward
import org.sjhstudio.diary.app.resources.dev_seed
import org.sjhstudio.diary.app.resources.dev_state
import org.sjhstudio.diary.app.resources.dev_streak
import org.sjhstudio.diary.app.resources.dev_support_sheet
import org.sjhstudio.diary.app.resources.dev_theme
import org.sjhstudio.diary.app.resources.dev_tools
import org.sjhstudio.diary.app.resources.dev_update
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.feature.welcome.title

enum class DevUpdate { REAL, AVAILABLE, NOTE, REQUIRED, FAIL }

enum class DevTool { REMINDER, REMINDER_WRITTEN, STREAK, BACKUP, INTERSTITIAL, REWARD, INTROS, THEME, SEED, CRASH }

enum class ToolResult { DONE, SENT, DENIED, ALREADY, FAILED }

interface DeveloperTools {
    val plan: StateFlow<Plan>
    val update: StateFlow<DevUpdate>
    val android: Boolean
    fun choosePlan(value: Plan)
    suspend fun chooseUpdate(value: DevUpdate): ToolResult
    suspend fun execute(tool: DevTool, title: String, body: String): ToolResult
}

internal enum class DevGroup(val label: StringResource, val section: StringResource) {
    ONBOARDING(Res.string.dev_onboarding, Res.string.dev_preview),
    INTRO(Res.string.dev_intro, Res.string.dev_preview),
    MIGRATION(Res.string.dev_migration, Res.string.dev_preview),
    BACKUP(Res.string.dev_backup, Res.string.dev_preview),
    LOCK(Res.string.dev_lock, Res.string.dev_preview),
    PLAN(Res.string.dev_plan, Res.string.dev_state),
    UPDATE(Res.string.dev_update, Res.string.dev_state),
    NOTIFICATION(Res.string.dev_notification, Res.string.dev_tools),
    RESET(Res.string.dev_reset, Res.string.dev_tools)
}

internal sealed interface DevChoice {
    data class Example(val screen: String, val intro: FeatureIntro? = null) : DevChoice
    data class Tier(val value: Plan) : DevChoice
    data class Update(val value: DevUpdate) : DevChoice
    data class Tool(val value: DevTool) : DevChoice
}

internal data class DevRow(val group: DevGroup, val label: String, val choice: DevChoice)

@Composable
internal fun devRows(android: Boolean): List<DevRow> = buildList {
    add(DevRow(DevGroup.INTRO, stringResource(Res.string.dev_letter), DevChoice.Example(DevSamples.LETTER)))
    add(DevRow(DevGroup.INTRO, stringResource(Res.string.dev_full_letter), DevChoice.Example(DevSamples.FULL_LETTER)))
    FeatureIntro.entries.reversed().forEach { add(DevRow(DevGroup.INTRO, it.title(), DevChoice.Example(DevSamples.FEATURE_INTRO, it))) }
    add(DevRow(DevGroup.MIGRATION, stringResource(Res.string.dev_migration_done), DevChoice.Example(DevSamples.MIGRATION_DONE)))
    add(DevRow(DevGroup.MIGRATION, stringResource(Res.string.dev_migration_photos), DevChoice.Example(DevSamples.MIGRATION_PHOTOS)))
    add(DevRow(DevGroup.MIGRATION, stringResource(Res.string.dev_migration_report), DevChoice.Example(DevSamples.MIGRATION_REPORT)))
    add(DevRow(DevGroup.MIGRATION, stringResource(Res.string.dev_support_sheet), DevChoice.Example(DevSamples.SUPPORT_SHEET)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_connected), DevChoice.Example(DevSamples.BACKUP_CONNECTED)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_no_space), DevChoice.Example(DevSamples.BACKUP_NO_SPACE)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_options), DevChoice.Example(DevSamples.BACKUP_OPTIONS)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_nudge), DevChoice.Example(DevSamples.BACKUP_NUDGE)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_lines), DevChoice.Example(DevSamples.BACKUP_LINES)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_backup_rollback), DevChoice.Example(DevSamples.BACKUP_ROLLBACK)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_found), DevChoice.Example(DevSamples.RESTORE_FOUND)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_loading), DevChoice.Example(DevSamples.RESTORE_LOADING)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_list), DevChoice.Example(DevSamples.RESTORE_LIST)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_check), DevChoice.Example(DevSamples.RESTORE_CHECK)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_no_space), DevChoice.Example(DevSamples.RESTORE_NO_SPACE)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_running), DevChoice.Example(DevSamples.RESTORE_RUNNING)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_result), DevChoice.Example(DevSamples.RESTORE_RESULT)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_failed), DevChoice.Example(DevSamples.RESTORE_FAILED)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_legacy), DevChoice.Example(DevSamples.RESTORE_LEGACY)))
    add(DevRow(DevGroup.BACKUP, stringResource(Res.string.dev_restore_legacy_result), DevChoice.Example(DevSamples.RESTORE_LEGACY_RESULT)))
    add(DevRow(DevGroup.LOCK, stringResource(Res.string.dev_lock_forgot), DevChoice.Example(DevSamples.LOCK_FORGOT)))
    add(DevRow(DevGroup.LOCK, stringResource(Res.string.dev_lock_insecure), DevChoice.Example(DevSamples.LOCK_INSECURE)))
    add(DevRow(DevGroup.PLAN, stringResource(Res.string.dev_free), DevChoice.Tier(Plan.FREE)))
    add(DevRow(DevGroup.PLAN, stringResource(Res.string.dev_ad_free), DevChoice.Tier(Plan.AD_FREE)))
    add(DevRow(DevGroup.PLAN, stringResource(Res.string.dev_plus), DevChoice.Tier(Plan.PLUS)))
    add(DevRow(DevGroup.UPDATE, stringResource(Res.string.dev_real), DevChoice.Update(DevUpdate.REAL)))
    add(DevRow(DevGroup.UPDATE, stringResource(Res.string.dev_available), DevChoice.Update(DevUpdate.AVAILABLE)))
    add(DevRow(DevGroup.UPDATE, stringResource(Res.string.dev_note), DevChoice.Update(DevUpdate.NOTE)))
    add(DevRow(DevGroup.UPDATE, stringResource(Res.string.dev_required), DevChoice.Update(DevUpdate.REQUIRED)))
    if (android) add(DevRow(DevGroup.UPDATE, stringResource(Res.string.dev_fail), DevChoice.Update(DevUpdate.FAIL)))
    add(DevRow(DevGroup.NOTIFICATION, stringResource(Res.string.dev_reminder), DevChoice.Tool(DevTool.REMINDER)))
    add(DevRow(DevGroup.NOTIFICATION, stringResource(Res.string.dev_reminder_written), DevChoice.Tool(DevTool.REMINDER_WRITTEN)))
    add(DevRow(DevGroup.NOTIFICATION, stringResource(Res.string.dev_streak), DevChoice.Tool(DevTool.STREAK)))
    add(DevRow(DevGroup.NOTIFICATION, stringResource(Res.string.dev_backup_alert), DevChoice.Tool(DevTool.BACKUP)))
    add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_interstitial), DevChoice.Tool(DevTool.INTERSTITIAL)))
    add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_reward), DevChoice.Tool(DevTool.REWARD)))
    add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_intros), DevChoice.Tool(DevTool.INTROS)))
    add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_theme), DevChoice.Tool(DevTool.THEME)))
    if (android) add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_seed), DevChoice.Tool(DevTool.SEED)))
    if (android) add(DevRow(DevGroup.RESET, stringResource(Res.string.dev_crash), DevChoice.Tool(DevTool.CRASH)))
}
