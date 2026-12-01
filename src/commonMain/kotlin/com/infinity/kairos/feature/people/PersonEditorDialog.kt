package com.infinity.kairos.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.February29Policy
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarRemoteAddress
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.logging.KairosLogger
import com.infinity.kairos.newPersonId
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.time.Clock

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun PersonEditorDialog(
    initialPerson: Person?,
    circles: List<Circle>,
    defaultLunarLeapPolicy: LunarLeapPolicy,
    avatarStorage: AvatarStorage,
    avatarRemoteSource: AvatarRemoteSource,
    onDismiss: () -> Unit,
    onSave: suspend (Person) -> Unit,
    onDelete: suspend (Person) -> Unit,
) {
    var name by remember(initialPerson) { mutableStateOf(initialPerson?.displayName.orEmpty()) }
    val personId = remember(initialPerson) { initialPerson?.id ?: newPersonId() }
    var isSaving by remember(initialPerson) { mutableStateOf(false) }
    var saveError by remember(initialPerson) { mutableStateOf("") }
    LaunchedEffect(initialPerson?.id) {
        KairosLogger.trace(
            "PersonEditor",
            "form opened; mode=${if (initialPerson == null) "add" else "edit"}",
        )
    }
    var avatarPath by remember(initialPerson) { mutableStateOf(initialPerson?.avatarPath) }
    var qqNumber by remember(initialPerson) {
        mutableStateOf(initialPerson?.qqAvatarNumber.orEmpty())
    }
    var avatarLastFetchedAtEpochMillis by remember(initialPerson) {
        mutableStateOf(initialPerson?.avatarLastFetchedAtEpochMillis)
    }
    var wechatAvatarUrl by remember(initialPerson) { mutableStateOf("") }
    var avatarName by remember(initialPerson) {
        mutableStateOf(initialPerson?.avatarPath?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty())
    }
    var avatarError by remember { mutableStateOf("") }
    var isAvatarFetching by remember(initialPerson) { mutableStateOf(false) }
    var isAvatarImporting by remember(initialPerson) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun fetchAvatar(
        source: String,
        fetch: suspend () -> ByteArray,
        onStored: () -> Unit = {},
    ) {
        if (isSaving || isAvatarFetching || isAvatarImporting) return
        isAvatarFetching = true
        avatarError = ""
        KairosLogger.trace("PersonEditor", "remote avatar fetch started; source=$source")
        scope.launch {
            try {
                val bytes = fetch()
                val storedPath = avatarStorage.write(personId, bytes)
                avatarPath = storedPath
                onStored()
                avatarName = if (source == "QQ") "QQ 头像" else "微信头像"
                KairosLogger.info("PersonEditor", "remote avatar fetched and stored; source=$source")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                avatarError = "获取头像失败，请检查账号或网络后重试"
                KairosLogger.error("PersonEditor", "remote avatar fetch failed; source=$source", error)
            } finally {
                isAvatarFetching = false
            }
        }
    }

    val avatarPicker = rememberFilePickerLauncher(type = FileKitType.Image) { file ->
        if (file != null) {
            KairosLogger.trace("PersonEditor", "avatar selection returned a file")
            scope.launch {
                try {
                    val storedPath = avatarStorage.write(personId, file.readBytes())
                    avatarPath = storedPath
                    avatarName = file.name
                    qqNumber = ""
                    avatarLastFetchedAtEpochMillis = null
                    avatarError = ""
                    KairosLogger.info("PersonEditor", "avatar stored")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    avatarError = "头像读取失败，请重试"
                    KairosLogger.error("PersonEditor", "avatar selection failed", error)
                } finally {
                    isAvatarImporting = false
                }
            }
        } else {
            isAvatarImporting = false
            KairosLogger.trace("PersonEditor", "avatar selection cancelled")
        }
    }
    var fullName by remember(initialPerson) { mutableStateOf(initialPerson?.fullName.orEmpty()) }
    var nickname by remember(initialPerson) { mutableStateOf(initialPerson?.nickname.orEmpty()) }
    var month by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthday?.month?.toString().orEmpty())
    }
    var day by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthday?.day?.toString().orEmpty())
    }
    var birthYear by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthYear?.toString().orEmpty())
    }
    var phone by remember(initialPerson) { mutableStateOf(initialPerson?.phone.orEmpty()) }
    var email by remember(initialPerson) { mutableStateOf(initialPerson?.email.orEmpty()) }
    var social by remember(initialPerson) {
        mutableStateOf(initialPerson?.socialHandle.orEmpty())
    }
    var notes by remember(initialPerson) { mutableStateOf(initialPerson?.notes.orEmpty()) }
    var calendar by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthday?.calendar ?: CalendarKind.GREGORIAN)
    }
    var isLeapMonth by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthday?.isLeapMonth ?: false)
    }
    var leapPolicy by remember(initialPerson) {
        mutableStateOf(initialPerson?.birthday?.lunarLeapPolicy ?: defaultLunarLeapPolicy)
    }
    var february29Policy by remember(initialPerson) {
        mutableStateOf(
            initialPerson?.birthday?.february29Policy ?: February29Policy.FEBRUARY_28,
        )
    }
    var selectedCircleIds by remember(initialPerson) {
        mutableStateOf(initialPerson?.circleIds.orEmpty())
    }
    var showAdditionalInfo by remember { mutableStateOf(initialPerson != null) }
    val numericInput = Modifier.fillMaxWidth()
    val monthValue = month.toIntOrNull()
    val dayValue = day.toIntOrNull()
    val maxBirthdayDay = when {
        calendar == CalendarKind.LUNAR -> 30
        monthValue == 2 -> 29
        monthValue == 4 || monthValue == 6 || monthValue == 9 || monthValue == 11 -> 30
        else -> 31
    }
    val valid = name.isNotBlank() &&
        monthValue != null && monthValue in 1..12 &&
        dayValue != null && dayValue in 1..maxBirthdayDay &&
        (birthYear.isBlank() || birthYear.toIntOrNull()?.let { it in 1..9999 } == true)

    AlertDialog(
        onDismissRequest = {
            if (!isSaving) {
                KairosLogger.trace("PersonEditor", "editor dismissed by system gesture")
                onDismiss()
            }
        },
        title = { Text(if (initialPerson == null) "添加生日" else "编辑生日") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (saveError.isNotBlank()) {
                    Text(saveError, color = MaterialTheme.colorScheme.error)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        saveError = ""
                        KairosLogger.trace("PersonEditor", "field changed: displayName")
                    },
                    label = { Text("姓名或昵称") },
                    singleLine = true,
                    modifier = numericInput,
                )
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        enabled = !isSaving && !isAvatarFetching && !isAvatarImporting,
                        onClick = {
                            KairosLogger.trace("PersonEditor", "avatar picker launched")
                            isAvatarImporting = true
                            avatarPicker.launch()
                        },
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null)
                        Text("选择头像", modifier = Modifier.padding(start = 8.dp))
                    }
                    Text(
                        avatarName.ifBlank { "未设置头像" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = qqNumber,
                        onValueChange = {
                            val updatedNumber = it.filter { char -> char in '0'..'9' }.take(12)
                            if (updatedNumber != qqNumber) {
                                avatarLastFetchedAtEpochMillis = null
                            }
                            qqNumber = updatedNumber
                            avatarError = ""
                        },
                        label = { Text("QQ 号") },
                        enabled = !isAvatarFetching && !isAvatarImporting,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = AvatarRemoteAddress.isValidQqNumber(qqNumber) &&
                            !isSaving && !isAvatarFetching && !isAvatarImporting,
                        onClick = {
                            val requestedQqNumber = qqNumber
                            fetchAvatar(
                                source = "QQ",
                                fetch = { avatarRemoteSource.fetchQqAvatar(requestedQqNumber) },
                                onStored = {
                                    qqNumber = requestedQqNumber
                                    avatarLastFetchedAtEpochMillis =
                                        Clock.System.now().toEpochMilliseconds()
                                },
                            )
                        },
                    ) {
                        if (isAvatarFetching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                        }
                        Text("绑定")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = wechatAvatarUrl,
                        onValueChange = {
                            wechatAvatarUrl = it.trim()
                            avatarError = ""
                        },
                        label = { Text("微信头像 HTTPS 链接") },
                        enabled = !isAvatarFetching && !isAvatarImporting,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = AvatarRemoteAddress.isAllowedWechatAvatarUrl(wechatAvatarUrl) &&
                            !isSaving && !isAvatarFetching && !isAvatarImporting,
                        onClick = {
                            val requestedUrl = wechatAvatarUrl
                            fetchAvatar(
                                source = "WeChat",
                                fetch = { avatarRemoteSource.fetchWechatAvatar(requestedUrl) },
                                onStored = {
                                    qqNumber = ""
                                    avatarLastFetchedAtEpochMillis = null
                                },
                            )
                        },
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = "获取微信头像")
                    }
                }
                if (avatarError.isNotBlank()) {
                    Text(avatarError, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarKind.entries.forEach { kind ->
                        FilterChip(
                            selected = calendar == kind,
                            onClick = {
                                KairosLogger.trace("PersonEditor", "calendar changed: ${kind.name}")
                                calendar = kind
                                if (kind == CalendarKind.GREGORIAN) isLeapMonth = false
                            },
                            label = { Text(if (kind == CalendarKind.GREGORIAN) "公历" else "农历") },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = month,
                        onValueChange = {
                            month = it.filter(Char::isDigit).take(2)
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: birthdayMonth")
                        },
                        label = { Text("月") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = day,
                        onValueChange = {
                            day = it.filter(Char::isDigit).take(2)
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: birthdayDay")
                        },
                        label = { Text("日") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = birthYear,
                        onValueChange = {
                            birthYear = it.filter(Char::isDigit).take(4)
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: birthYear")
                        },
                        label = { Text("出生年") },
                        placeholder = { Text("选填") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f),
                    )
                }
                if (calendar == CalendarKind.LUNAR) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("闰月生日")
                        Switch(
                            checked = isLeapMonth,
                            onCheckedChange = {
                                KairosLogger.trace("PersonEditor", "lunar leap-month changed: $it")
                                isLeapMonth = it
                            },
                        )
                    }
                    if (isLeapMonth) {
                        Text("没有对应闰月时")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LunarLeapPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = leapPolicy == policy,
                                    onClick = {
                                        KairosLogger.trace("PersonEditor", "lunar leap policy changed")
                                        leapPolicy = policy
                                    },
                                    label = {
                                        Text(
                                            if (policy == LunarLeapPolicy.SKIP) "当年跳过"
                                            else "按普通月",
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                if (calendar == CalendarKind.GREGORIAN && month == "2" && day == "29") {
                    Text("平年处理方式")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        February29Policy.entries.forEach { policy ->
                            FilterChip(
                                selected = february29Policy == policy,
                                    onClick = {
                                        KairosLogger.trace("PersonEditor", "February 29 policy changed")
                                        february29Policy = policy
                                    },
                                label = {
                                    Text(if (policy == February29Policy.FEBRUARY_28) "2 月 28 日" else "3 月 1 日")
                                },
                            )
                        }
                    }
                }
                if (circles.isNotEmpty()) {
                    Text("圈子")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        circles.forEach { circle ->
                            FilterChip(
                                selected = circle.id in selectedCircleIds,
                                onClick = {
                                    KairosLogger.trace("PersonEditor", "circle membership toggled")
                                    selectedCircleIds = if (circle.id in selectedCircleIds) {
                                        selectedCircleIds - circle.id
                                    } else {
                                        selectedCircleIds + circle.id
                                    }
                                },
                                label = { Text(circle.name) },
                            )
                        }
                    }
                }
                TextButton(
                    onClick = {
                        showAdditionalInfo = !showAdditionalInfo
                        KairosLogger.trace(
                            "PersonEditor",
                            "additional fields ${if (showAdditionalInfo) "expanded" else "collapsed"}",
                        )
                    },
                ) {
                    Text(if (showAdditionalInfo) "收起额外信息" else "额外信息")
                }
                if (showAdditionalInfo) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: fullName")
                        },
                        label = { Text("姓名") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = {
                            nickname = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: nickname")
                        },
                        label = { Text("昵称") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: phone")
                        },
                        label = { Text("电话") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: email")
                        },
                        label = { Text("邮箱") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = social,
                        onValueChange = {
                            social = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: socialHandle")
                        },
                        label = { Text("社交账号") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            notes = it
                            saveError = ""
                            KairosLogger.trace("PersonEditor", "field changed: notes")
                        },
                        label = { Text("备注") },
                        minLines = 3,
                        modifier = numericInput,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !isSaving && !isAvatarFetching && !isAvatarImporting,
                onClick = {
                    if (!isSaving && !isAvatarFetching && !isAvatarImporting) {
                        KairosLogger.trace("PersonEditor", "save button clicked; form valid=$valid")
                        val birthday = Birthday(
                            calendar = calendar,
                            month = monthValue!!,
                            day = dayValue!!,
                            isLeapMonth = isLeapMonth,
                            lunarLeapPolicy = leapPolicy,
                            february29Policy = february29Policy,
                        )
                        val person = Person(
                            id = personId,
                            displayName = name.trim(),
                            birthday = birthday,
                            birthYear = birthYear.toIntOrNull(),
                            fullName = fullName.trim().ifBlank { null },
                            nickname = nickname.trim().ifBlank { null },
                            phone = phone.trim().ifBlank { null },
                            email = email.trim().ifBlank { null },
                            socialHandle = social.trim().ifBlank { null },
                            notes = notes.trim().ifBlank { null },
                            extraFields = initialPerson?.extraFields.orEmpty(),
                            avatarPath = avatarPath,
                            qqAvatarNumber = qqNumber.takeIf(
                                AvatarRemoteAddress::isValidQqNumber,
                            ),
                            avatarLastFetchedAtEpochMillis =
                                avatarLastFetchedAtEpochMillis.takeIf {
                                    AvatarRemoteAddress.isValidQqNumber(qqNumber)
                                },
                            circleIds = selectedCircleIds,
                        )
                        isSaving = true
                        saveError = ""
                        scope.launch {
                            try {
                                onSave(person)
                                KairosLogger.info("PersonEditor", "save flow finished; closing editor")
                                onDismiss()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Throwable) {
                                KairosLogger.error("PersonEditor", "save flow failed", error)
                                saveError = "保存失败，请查看运行日志后重试"
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                },
            ) {
                Text(if (isSaving) "保存中…" else "保存")
            }
        },
        dismissButton = {
            Row {
                if (initialPerson != null) {
                    TextButton(
                        enabled = !isSaving,
                        onClick = {
                            if (!isSaving) {
                                KairosLogger.trace("PersonEditor", "delete button clicked")
                                isSaving = true
                                saveError = ""
                                scope.launch {
                                    try {
                                        onDelete(initialPerson)
                                        KairosLogger.info("PersonEditor", "delete flow finished; closing editor")
                                        onDismiss()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (error: Throwable) {
                                        KairosLogger.error("PersonEditor", "delete flow failed", error)
                                        saveError = "删除失败，请查看运行日志后重试"
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        },
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        KairosLogger.trace("PersonEditor", "cancel button clicked")
                        onDismiss()
                    },
                ) {
                    Text("取消")
                }
            }
        },
    )
}
