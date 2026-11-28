package com.infinity.kairos.feature.circles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.newPersonId

private val circleColors = listOf(
    0xFFB95F50,
    0xFF52786C,
    0xFF557C99,
    0xFFB17C67,
    0xFF776A8A,
)

@Composable
fun CirclesScreen(
    people: List<Person>,
    circles: List<Circle>,
    selectedCircleId: String?,
    onCircleSelected: (String?) -> Unit,
    onSaveCircle: (Circle) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("圈子", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "新建圈子")
            }
        }
        ListItem(
            modifier = Modifier.clickable { onCircleSelected(null) },
            headlineContent = { Text("全部生日") },
            supportingContent = { Text("${people.size} 人") },
            trailingContent = {
                if (selectedCircleId == null) {
                    Text("已选择", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
        circles.forEach { circle ->
            val count = people.count { circle.id in it.circleIds }
            ListItem(
                modifier = Modifier.clickable {
                    onCircleSelected(if (selectedCircleId == circle.id) null else circle.id)
                },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(circle.colorArgb)),
                    )
                },
                headlineContent = { Text(circle.name) },
                supportingContent = { Text("$count 人") },
                trailingContent = {
                    if (selectedCircleId == circle.id) {
                        Text("已选择", color = MaterialTheme.colorScheme.primary)
                    }
                },
            )
        }
    }
    if (showDialog) {
        CircleEditorDialog(
            onDismiss = { showDialog = false },
            onSave = {
                onSaveCircle(it)
                showDialog = false
            },
        )
    }
}

@Composable
private fun CircleEditorDialog(
    onDismiss: () -> Unit,
    onSave: (Circle) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(circleColors.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建圈子") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("圈子名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    circleColors.forEach { candidate ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(candidate))
                                .clickable { color = candidate },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onSave(Circle(newPersonId(), name.trim(), color)) },
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
