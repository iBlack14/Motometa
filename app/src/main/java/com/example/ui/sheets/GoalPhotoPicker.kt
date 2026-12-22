package com.example.ui.sheets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.GoalPhotoChange
import com.example.data.PhotoStorage
import com.example.ui.components.AddPhotoPlaceholder
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.GoalPhotoModel
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextSub
import kotlinx.coroutines.launch
import java.io.File

private val PhotoBoxShape = RoundedCornerShape(20.dp)
private val PhotoBoxHeight = 142.dp

/** Opens the gallery or the camera and turns the picture into a compressed draft file. */
@Stable
class GoalPhotoLauncher internal constructor(
    private val gallery: () -> Unit,
    private val camera: () -> Unit,
    private val processingState: () -> Boolean,
    private val errorState: () -> String?
) {
    val processing: Boolean get() = processingState()
    val error: String? get() = errorState()
    fun openGallery() = gallery()
    fun openCamera() = camera()
}

@Composable
fun rememberGoalPhotoLauncher(onDraft: (File) -> Unit): GoalPhotoLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var processing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    fun process(uri: Uri) {
        processing = true
        error = null
        scope.launch {
            PhotoStorage.createGoalPhotoDraft(context, uri)
                .onSuccess(onDraft)
                .onFailure { error = it.message ?: "No se pudo usar esa foto." }
            processing = false
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) process(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = cameraPath?.let { File(it) }
        if (saved && file != null && file.exists() && file.length() > 0) process(Uri.fromFile(file))
    }

    return remember {
        GoalPhotoLauncher(
            gallery = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            camera = {
                runCatching {
                    val target = PhotoStorage.createCameraTargetFile(context)
                    cameraPath = target.absolutePath
                    cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target))
                }.onFailure { error = "No se encontró una app de cámara." }
            },
            processingState = { processing },
            errorState = { error }
        )
    }
}

/**
 * Photo block of the goal form: light-blue 142 dp box with preview, then Galería / Cámara.
 * With a photo it can be changed (pick again) or removed. The photo is optional.
 */
@Composable
fun GoalPhotoPicker(
    currentPhoto: GoalPhotoModel?,
    change: GoalPhotoChange,
    onChange: (GoalPhotoChange) -> Unit,
    modifier: Modifier = Modifier
) {
    val launcher = rememberGoalPhotoLauncher { draft -> onChange(GoalPhotoChange.Replace(draft)) }
    val shown: GoalPhotoModel? = when (change) {
        is GoalPhotoChange.Replace -> GoalPhotoModel.Local(change.draft, change.draft.lastModified())
        GoalPhotoChange.Remove -> null
        GoalPhotoChange.Keep -> currentPhoto
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            val boxModifier = Modifier.fillMaxWidth().height(PhotoBoxHeight)
            if (shown != null) {
                GoalPhotoImage(
                    model = shown,
                    contentDescription = "Vista previa de la foto de tu meta",
                    shape = PhotoBoxShape,
                    modifier = boxModifier
                )
            } else {
                AddPhotoPlaceholder(
                    onClick = if (launcher.processing) null else launcher::openGallery,
                    shape = PhotoBoxShape,
                    label = "Foto de tu meta",
                    modifier = boxModifier.testTag("goal_photo_box")
                )
            }
            if (launcher.processing) CircularProgressIndicator(color = HomeActionBlue)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SecondaryPhotoButton(
                label = "Galería", icon = Icons.Outlined.Image, enabled = !launcher.processing,
                onClick = launcher::openGallery, modifier = Modifier.weight(1f).testTag("goal_photo_gallery")
            )
            SecondaryPhotoButton(
                label = "Cámara", icon = Icons.Outlined.CameraAlt, enabled = !launcher.processing,
                onClick = launcher::openCamera, modifier = Modifier.weight(1f).testTag("goal_photo_camera")
            )
            if (shown != null) {
                SecondaryPhotoButton(
                    label = "Quitar", icon = Icons.Rounded.DeleteOutline, enabled = !launcher.processing,
                    onClick = { onChange(GoalPhotoChange.Remove) },
                    contentColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f).testTag("goal_photo_remove")
                )
            }
        }
        if (shown != null) {
            Text(
                "Para cambiarla, elige otra en Galería o toma una con Cámara.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSub
            )
        }
        launcher.error?.let { FormError(it) }
    }
}

@Composable
fun SecondaryPhotoButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = SecondaryButtonText
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SecondaryButtonBg,
            contentColor = contentColor,
            disabledContainerColor = SecondaryButtonBg.copy(alpha = 0.6f),
            disabledContentColor = contentColor.copy(alpha = 0.5f)
        ),
        elevation = null,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, softWrap = false)
    }
}
