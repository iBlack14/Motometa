package com.example.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsGoal
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomePhotoPlaceholder
import java.io.File

val GoalThumbWidth: Dp = 104.dp
val GoalThumbHeight: Dp = 68.dp
val GoalThumbShape = RoundedCornerShape(14.dp)

/** Bumped whenever a goal or moto photo changes, so every place showing it reloads. */
object GoalPhotoRevision {
    var value by mutableIntStateOf(0)
        private set

    fun bump() {
        value++
    }
}

/** The goal that represents the user's motorcycle (its fixed id, or the same name) reuses the moto's photo. */
fun isMotoGoal(goal: SavingsGoal, moto: Motorcycle?): Boolean {
    if (goal.id == MotoMetaRepository.PRIMARY_MOTO_GOAL_ID) return true
    return moto != null &&
        moto.name.isNotBlank() &&
        goal.title.trim().equals(moto.name.trim(), ignoreCase = true)
}

/** A photo that is either a file on the device or an in-memory bitmap (the moto's synced thumbnail). */
sealed interface GoalPhotoModel {
    data class Local(val file: File, val version: Long) : GoalPhotoModel
    data class Memory(val bitmap: ImageBitmap) : GoalPhotoModel
}

@Composable
fun rememberMotoPhoto(userId: String, moto: Motorcycle?): GoalPhotoModel? {
    val context = LocalContext.current
    val revision = GoalPhotoRevision.value
    val localFile = remember(userId, revision) { PhotoStorage.getLocalPhotoFile(context, userId) }
    val thumb = remember(moto?.photoThumbnailBase64) {
        moto?.photoThumbnailBase64?.takeIf { it.isNotBlank() }
            ?.let { PhotoStorage.decodeBase64ToBitmap(it) }
            ?.asImageBitmap()
    }
    return remember(localFile, revision, thumb) {
        when {
            localFile.exists() && localFile.length() > 0 -> GoalPhotoModel.Local(localFile, localFile.lastModified())
            thumb != null -> GoalPhotoModel.Memory(thumb)
            else -> null
        }
    }
}

@Composable
fun rememberGoalPhoto(goal: SavingsGoal, moto: Motorcycle?, userId: String): GoalPhotoModel? {
    val motoPhoto = rememberMotoPhoto(userId, moto)
    if (isMotoGoal(goal, moto)) return motoPhoto
    val context = LocalContext.current
    val revision = GoalPhotoRevision.value
    return remember(goal.id, revision) {
        val file = PhotoStorage.getGoalPhotoFile(context, goal.id)
        if (file.exists() && file.length() > 0) GoalPhotoModel.Local(file, file.lastModified()) else null
    }
}

/**
 * Shows the whole photo (ContentScale.Fit, never cropped or stretched) over [fill],
 * so horizontal, vertical and square pictures all keep their proportions.
 */
@Composable
fun GoalPhotoImage(
    model: GoalPhotoModel,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = GoalThumbShape,
    fill: Color = Color.Black
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill),
        contentAlignment = Alignment.Center
    ) {
        when (model) {
            is GoalPhotoModel.Local -> AsyncImage(
                model = remember(model) {
                    ImageRequest.Builder(context)
                        .data(model.file)
                        .memoryCacheKey("${model.file.absolutePath}_${model.version}")
                        .diskCacheKey("${model.file.absolutePath}_${model.version}")
                        .crossfade(true)
                        .build()
                },
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
            is GoalPhotoModel.Memory -> Image(
                bitmap = model.bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Light-blue box with "Agregar foto" used when a goal has no photo. */
@Composable
fun AddPhotoPlaceholder(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = GoalThumbShape,
    label: String = "Agregar foto"
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(HomePhotoPlaceholder)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AddAPhoto,
                contentDescription = null,
                tint = HomeActionBlue,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = HomeActionBlue,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** 104 × 68 dp goal thumbnail: the user's photo, or the "Agregar foto" box. */
@Composable
fun GoalPhotoThumb(
    goal: SavingsGoal,
    moto: Motorcycle?,
    userId: String,
    onAddPhoto: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val photo = rememberGoalPhoto(goal, moto, userId)
    val sized = modifier.size(GoalThumbWidth, GoalThumbHeight)
    if (photo != null) {
        GoalPhotoImage(model = photo, contentDescription = "Foto de ${goal.title}", modifier = sized)
    } else {
        AddPhotoPlaceholder(onClick = onAddPhoto, modifier = sized)
    }
}
