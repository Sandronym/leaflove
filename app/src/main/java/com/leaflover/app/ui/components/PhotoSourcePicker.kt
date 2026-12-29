package com.leaflover.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.leaflover.app.BuildConfig
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import java.io.File

class PhotoSourceController(
    private val openDialog: () -> Unit,
) {
    fun open() = openDialog()
}

/**
 * Reusable photo source picker offering BOTH Camera (with runtime permission request
 * and FileProvider capture) AND Gallery for every image-insert flow across the app.
 */
@Composable
fun rememberPhotoSourceController(
    title: String = "Foto wählen",
    onPicked: (Uri) -> Unit,
    onNotice: (String) -> Unit = {},
): PhotoSourceController {
    val context = LocalContext.current
    var showChoice by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPicked(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onPicked(uri)
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                file,
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraUri = null
            onNotice("Kamera konnte auf diesem Gerät nicht geöffnet werden.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            onNotice("Kamera-Berechtigung wurde nicht erteilt.")
        }
    }

    if (showChoice) {
        ForestDialog(onDismiss = { showChoice = false }, title = title) {
            Text(
                text = "Möchtest du direkt ein Foto mit der Kamera aufnehmen oder ein Bild aus der Galerie wählen?",
                color = Sage,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(14.dp))
            PillButton(
                text = "Kamera öffnen",
                icon = Icons.Outlined.PhotoCamera,
                onClick = {
                    showChoice = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        launchCamera()
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            PillButton(
                text = "Aus Galerie wählen",
                icon = Icons.Outlined.PhotoLibrary,
                filled = false,
                contentColor = GoldBright,
                borderColor = Gold.copy(alpha = 0.6f),
                onClick = {
                    showChoice = false
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                PillButton(
                    text = "Abbrechen",
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                    onClick = { showChoice = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    return remember { PhotoSourceController { showChoice = true } }
}
