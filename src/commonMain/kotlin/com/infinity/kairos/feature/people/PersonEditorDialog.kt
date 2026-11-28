package com.infinity.kairos.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.February29Policy
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.newPersonId
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun PersonEditorDialog(
    initialPerson: Person?,
    circles: List<Circle>,
    defaultLunarLeapPolicy: LunarLeapPolicy,
    avatarStorage: AvatarStorage,
    onDismiss: () -> Unit,
    onSave: (Person) -> Unit,
    onDelete: (Person) -> Unit,
) {
    var name by remember(initialPerson) { mutableStateOf(initialPerson?.displayName.orEmpty()) }
    val personId = remember(initialPerson) { initialPerson?.id ?: newPersonId() }
    var avatarPath by remember(initialPerson) { mutableStateOf(initialPerson?.avatarPath) }
    var avatarName by remember(initialPerson) {
        mutableStateOf(initialPerson?.avatarPath?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty())
    }
    var avatarError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val avatarPicker = rememberFilePickerLauncher(type = FileKitType.Image) { file ->
        if (file != null) {
            scope.launch {
                runCatching { avatarStorage.write(personId, file.readBytes()) }
                    .onSuccess {
                        avatarPath = it
                        avatarName = file.name
                        avatarError = ""
                    }
                    .onFailure { avatarError = "头像读取失败，请重试" }
            }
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
        onDismissRequest = onDismiss,
        title = { Text(if (initialPerson == null) "添加生日" else "编辑生日") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("姓名或昵称") },
                    singleLine = true,
                    modifier = numericInput,
                )
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = { avatarPicker.launch() }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null)
                        Text("选择头像", modifier = Modifier.padding(start = 8.dp))
                    }
                    Text(
                        avatarName.ifBlank { "未设置头像" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (avatarError.isNotBlank()) {
                    Text(avatarError, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarKind.entries.forEach { kind ->
                        FilterChip(
                            selected = calendar == kind,
                            onClick = {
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
                        onValueChange = { month = it.filter(Char::isDigit).take(2) },
                        label = { Text("月") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it.filter(Char::isDigit).take(2) },
                        label = { Text("日") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = birthYear,
                        onValueChange = { birthYear = it.filter(Char::isDigit).take(4) },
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
                        Switch(checked = isLeapMonth, onCheckedChange = { isLeapMonth = it })
                    }
                    if (isLeapMonth) {
                        Text("没有对应闰月时")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LunarLeapPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = leapPolicy == policy,
                                    onClick = { leapPolicy = policy },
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
                                onClick = { february29Policy = policy },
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
                TextButton(onClick = { showAdditionalInfo = !showAdditionalInfo }) {
                    Text(if (showAdditionalInfo) "收起额外信息" else "额外信息")
                }
                if (showAdditionalInfo) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("姓名") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("昵称") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("电话") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("邮箱") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = social,
                        onValueChange = { social = it },
                        label = { Text("社交账号") },
                        singleLine = true,
                        modifier = numericInput,
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("备注") },
                        minLines = 3,
                        modifier = numericInput,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val birthday = Birthday(
                        calendar = calendar,
                        month = monthValue!!,
                        day = dayValue!!,
                        isLeapMonth = isLeapMonth,
                        lunarLeapPolicy = leapPolicy,
                        february29Policy = february29Policy,
                    )
                    onSave(
                        Person(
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
                            circleIds = selectedCircleIds,
                        ),
                    )
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row {
                if (initialPerson != null) {
                    TextButton(onClick = { onDelete(initialPerson) }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
