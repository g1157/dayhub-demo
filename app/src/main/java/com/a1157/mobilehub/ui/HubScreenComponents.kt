package com.a1157.mobilehub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.a1157.mobilehub.core.AppSettings
import com.a1157.mobilehub.core.DAY_BOUNDARY_HOUR
import com.a1157.mobilehub.core.Defaults
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val UiZoneId: ZoneId = ZoneId.of("Asia/Shanghai")

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    accent: List<Color> = listOf(
        MaterialTheme.colorScheme.surface,
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    ),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    ),
                ),
                shape = RoundedCornerShape(28.dp),
            ),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        ),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(accent))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
internal fun CollapsibleGlassCard(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionHeader(eyebrow, title, subtitle)
            }
            Text(
                text = if (expanded) "▲" else "▼",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SectionHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = eyebrow.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun MetricPill(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
internal fun MetricsRow(vararg items: Pair<String, String>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { (label, value) ->
            MetricPill(label = label, value = value)
        }
    }
}

@Composable
internal fun PrimaryAction(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
    ) {
        Text(label)
    }
}

@Composable
internal fun SecondaryAction(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        Text(label)
    }
}

@Composable
internal fun StatusDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun MiniTrendBars(
    values: List<Float>,
    modifier: Modifier = Modifier,
) {
    val safeMax = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEach { value ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((18 + (48 * (value / safeMax))).dp)
                    .background(
                        brush = Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                                MaterialTheme.colorScheme.primary,
                            ),
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ),
            )
        }
    }
}

@Composable
internal fun BulletGroup(
    title: String,
    items: List<String>,
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        items.forEach { item ->
            Text("• $item", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun SettingField(
    label: String,
    value: String,
    example: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null,
    onValueCommitted: (() -> Unit)? = null,
    onValueChange: (String) -> Unit,
) {
    var hadFocus by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (hadFocus && !focusState.isFocused) {
                        onValueCommitted?.invoke()
                    }
                    hadFocus = focusState.isFocused
                },
            label = { Text(label) },
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            isError = error != null,
            supportingText = if (error != null) {
                { Text(error, color = MaterialTheme.colorScheme.error) }
            } else {
                null
            },
        )
        Text(
            text = "示例: $example",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.size(52.dp))
    }
}

internal data class SettingsForm(
    val readwiseToken: String,
    val readwiseWindowDays: String,
    val maimemoToken: String,
    val maimemoWindowDays: String,
    val maimemoRecordLimit: String,
    val maimemoFocusLimit: String,
    val maimemoEnrichLimit: String,
    val openAiBaseUrl: String,
    val openAiApiKey: String,
    val openAiModel: String,
    val openAiTimeoutSeconds: String,
    val openAiPromptTemplate: String,
    val openAiPreferStream: Boolean,
    val githubToken: String,
    val githubOwner: String,
    val githubRepo: String,
    val githubBranch: String,
    val githubBasePathTemplate: String,
    val githubCommitMessageTemplate: String,
    val telegramBotToken: String,
    val telegramChatId: String,
    val cliproxyBaseUrl: String,
    val cliproxyManagementKey: String,
    val cliproxyHealthPath: String,
    val cliproxyAuthFilesPath: String,
    val shortTermGoal: String,
    val midTermGoal: String,
    val longTermGoal: String,
    val insightBlockOrder: List<String>,
    val hiddenInsightBlocks: List<String>,
    val semesterStartDate: String,
    val syncIntervalHours: String,
    val periodicSyncEnabled: Boolean,
    val retentionDays: String,
    val readwisePageSize: String,
    val maimemoTodayLimit: String,
    val usageStatsTopPackages: String,
    val sleepTimelineStartHour: String,
    val webdavEnabled: Boolean,
    val webdavBaseUrl: String,
    val webdavUsername: String,
    val webdavPassword: String,
    val webdavBasePath: String,
    val webdavAutoBackupEnabled: Boolean,
    val webdavBackupImages: Boolean,
    val webdavBackupRetentionCount: String,
    val bilibiliSessdata: String,
) {
    fun toSettings(): AppSettings {
        return AppSettings(
            readwiseToken = readwiseToken.trim(),
            readwiseWindowDays = readwiseWindowDays.toIntOrNull() ?: Defaults.ReadwiseWindowDays,
            maimemoToken = maimemoToken.trim(),
            maimemoWindowDays = maimemoWindowDays.toIntOrNull() ?: Defaults.MaimemoWindowDays,
            maimemoRecordLimit = maimemoRecordLimit.toIntOrNull() ?: Defaults.MaimemoRecordLimit,
            maimemoFocusLimit = maimemoFocusLimit.toIntOrNull() ?: Defaults.MaimemoFocusLimit,
            maimemoEnrichLimit = maimemoEnrichLimit.toIntOrNull() ?: Defaults.MaimemoEnrichLimit,
            openAiBaseUrl = openAiBaseUrl.trim(),
            openAiApiKey = openAiApiKey.trim(),
            openAiModel = openAiModel.trim(),
            openAiTimeoutSeconds = openAiTimeoutSeconds.toIntOrNull() ?: Defaults.OpenAiTimeoutSeconds,
            openAiPromptTemplate = openAiPromptTemplate,
            openAiPreferStream = openAiPreferStream,
            githubToken = githubToken.trim(),
            githubOwner = githubOwner.trim(),
            githubRepo = githubRepo.trim(),
            githubBranch = githubBranch.trim(),
            githubBasePathTemplate = githubBasePathTemplate.trim(),
            githubCommitMessageTemplate = githubCommitMessageTemplate.trim(),
            telegramBotToken = telegramBotToken.trim(),
            telegramChatId = telegramChatId.trim(),
            cliproxyBaseUrl = cliproxyBaseUrl.trim(),
            cliproxyManagementKey = cliproxyManagementKey.trim(),
            cliproxyHealthPath = cliproxyHealthPath.trim(),
            cliproxyAuthFilesPath = cliproxyAuthFilesPath.trim(),
            shortTermGoal = shortTermGoal.trim(),
            midTermGoal = midTermGoal.trim(),
            longTermGoal = longTermGoal.trim(),
            insightBlockOrder = insightBlockOrder,
            hiddenInsightBlocks = hiddenInsightBlocks,
            semesterStartDate = semesterStartDate.trim(),
            syncIntervalHours = syncIntervalHours.toIntOrNull() ?: 6,
            periodicSyncEnabled = periodicSyncEnabled,
            retentionDays = retentionDays.toIntOrNull() ?: 3,
            readwisePageSize = readwisePageSize.toIntOrNull() ?: 20,
            maimemoTodayLimit = maimemoTodayLimit.toIntOrNull() ?: 50,
            usageStatsTopPackages = usageStatsTopPackages.toIntOrNull() ?: 8,
            sleepTimelineStartHour = sleepTimelineStartHour.toIntOrNull()
                ?.takeIf { it in 0..23 }
                ?: DAY_BOUNDARY_HOUR,
            webdavEnabled = webdavEnabled,
            webdavBaseUrl = webdavBaseUrl.trim(),
            webdavUsername = webdavUsername.trim(),
            webdavPassword = webdavPassword,
            webdavBasePath = webdavBasePath.trim().ifBlank { Defaults.WebDavBasePath },
            webdavAutoBackupEnabled = webdavAutoBackupEnabled,
            webdavBackupImages = webdavBackupImages,
            webdavBackupRetentionCount = webdavBackupRetentionCount.toIntOrNull()
                ?.coerceIn(1, 90)
                ?: Defaults.WebDavBackupRetentionCount,
            bilibiliSessdata = bilibiliSessdata.trim(),
        )
    }

    companion object {
        fun fromSettings(settings: AppSettings): SettingsForm {
            return SettingsForm(
                readwiseToken = settings.readwiseToken,
                readwiseWindowDays = settings.readwiseWindowDays.toString(),
                maimemoToken = settings.maimemoToken,
                maimemoWindowDays = settings.maimemoWindowDays.toString(),
                maimemoRecordLimit = settings.maimemoRecordLimit.toString(),
                maimemoFocusLimit = settings.maimemoFocusLimit.toString(),
                maimemoEnrichLimit = settings.maimemoEnrichLimit.toString(),
                openAiBaseUrl = settings.openAiBaseUrl,
                openAiApiKey = settings.openAiApiKey,
                openAiModel = settings.openAiModel,
                openAiTimeoutSeconds = settings.openAiTimeoutSeconds.toString(),
                openAiPromptTemplate = settings.openAiPromptTemplate,
                openAiPreferStream = settings.openAiPreferStream,
                githubToken = settings.githubToken,
                githubOwner = settings.githubOwner,
                githubRepo = settings.githubRepo,
                githubBranch = settings.githubBranch,
                githubBasePathTemplate = settings.githubBasePathTemplate,
                githubCommitMessageTemplate = settings.githubCommitMessageTemplate,
                telegramBotToken = settings.telegramBotToken,
                telegramChatId = settings.telegramChatId,
                cliproxyBaseUrl = settings.cliproxyBaseUrl,
                cliproxyManagementKey = settings.cliproxyManagementKey,
                cliproxyHealthPath = settings.cliproxyHealthPath,
                cliproxyAuthFilesPath = settings.cliproxyAuthFilesPath,
                shortTermGoal = settings.shortTermGoal,
                midTermGoal = settings.midTermGoal,
                longTermGoal = settings.longTermGoal,
                insightBlockOrder = settings.insightBlockOrder,
                hiddenInsightBlocks = settings.hiddenInsightBlocks,
                semesterStartDate = settings.semesterStartDate,
                syncIntervalHours = settings.syncIntervalHours.toString(),
                periodicSyncEnabled = settings.periodicSyncEnabled,
                retentionDays = settings.retentionDays.toString(),
                readwisePageSize = settings.readwisePageSize.toString(),
                maimemoTodayLimit = settings.maimemoTodayLimit.toString(),
                usageStatsTopPackages = settings.usageStatsTopPackages.toString(),
                sleepTimelineStartHour = settings.sleepTimelineStartHour.toString(),
                webdavEnabled = settings.webdavEnabled,
                webdavBaseUrl = settings.webdavBaseUrl,
                webdavUsername = settings.webdavUsername,
                webdavPassword = settings.webdavPassword,
                webdavBasePath = settings.webdavBasePath,
                webdavAutoBackupEnabled = settings.webdavAutoBackupEnabled,
                webdavBackupImages = settings.webdavBackupImages,
                webdavBackupRetentionCount = settings.webdavBackupRetentionCount.toString(),
                bilibiliSessdata = settings.bilibiliSessdata,
            )
        }
    }
}

internal fun SettingsForm.hasValidationErrors(): Boolean {
    return listOf(
        readwisePageSize to (1 to 1000),
        readwiseWindowDays to (1 to 90),
        maimemoTodayLimit to (1 to 500),
        maimemoRecordLimit to (1 to 500),
        maimemoFocusLimit to (1 to 50),
        maimemoEnrichLimit to (1 to 50),
        maimemoWindowDays to (1 to 90),
        openAiTimeoutSeconds to (5 to 600),
        syncIntervalHours to (1 to 48),
        retentionDays to (1 to 30),
        usageStatsTopPackages to (1 to 50),
        sleepTimelineStartHour to (0 to 23),
        webdavBackupRetentionCount to (1 to 90),
    ).any { (value, range) ->
        validateInt(value, range.first, range.second) != null
    } || validateDate(semesterStartDate) != null
}

internal fun formatTimestamp(epochMs: Long): String {
    return Instant.ofEpochMilli(epochMs)
        .atZone(UiZoneId)
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
}

internal fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0m"
    val totalMinutes = durationMs / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

internal fun validateInt(value: String, min: Int, max: Int): String? {
    if (value.isBlank()) return "不能为空"
    val parsed = value.toIntOrNull() ?: return "必须是数字"
    if (parsed < min) return "最小值 $min"
    if (parsed > max) return "最大值 $max"
    return null
}

internal fun validateDate(value: String): String? {
    if (value.isBlank()) return null
    return runCatching { java.time.LocalDate.parse(value) }
        .fold(
            onSuccess = { null },
            onFailure = { "格式应为 YYYY-MM-DD" },
        )
}
