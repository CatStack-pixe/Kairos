package com.infinity.kairos.feature.people

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.feature.theme.KairosMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

@Composable
fun PersonAvatar(
    person: Person,
    avatarStorage: AvatarStorage,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    key(person.id) {
        val image = produceState<ImageBitmap?>(null, avatarStorage, person.avatarPath) {
            value = person.avatarPath?.let { path ->
                try {
                    withContext(Dispatchers.Default) {
                        avatarStorage.read(path)?.decodeToImageBitmap()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        }.value

        Crossfade(
            targetState = image,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .clearAndSetSemantics { contentDescription = "${person.displayName}的头像" },
            animationSpec = tween(KairosMotion.FAST_MILLIS),
            label = "Person avatar",
        ) { bitmap ->
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        if (size < 24.dp) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        person.displayName.take(1),
                        color = if (size < 24.dp) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        style = if (size < 24.dp) {
                            MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
