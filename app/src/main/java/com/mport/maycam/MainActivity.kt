package com.mport.maycam

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import com.mport.maycam.camera.CameraController
import com.mport.maycam.gallery.MediaItem
import com.mport.maycam.gallery.MediaRepository
import com.mport.maycam.ui.MaYCaMTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaYCaMTheme { MaYCaMApp() } }
    }
}

@Composable
private fun MaYCaMApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf("camera") }
    var galleryItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var status by remember { mutableStateOf("READY · CAMERA STUDIO") }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> status = if (granted) "CAMERA READY" else "CAMERA PERMISSION REQUIRED" }

    val galleryPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allowed = results.values.any { it }
        if (allowed) {
            galleryItems = runCatching { MediaRepository(context).loadRecent() }.getOrDefault(emptyList())
            screen = "gallery"
        } else {
            status = "GALLERY PERMISSION DENIED"
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (screen == "gallery") {
        GalleryScreen(
            items = galleryItems,
            onBack = { screen = "camera" },
            onRefresh = { galleryItems = runCatching { MediaRepository(context).loadRecent() }.getOrDefault(emptyList()) },
            onOpen = { uri, mime ->
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                }.onFailure { status = "CANNOT OPEN MEDIA" }
            }
        )
    } else {
        CameraScreen(
            status = status,
            onStatus = { status = it },
            onOpenGallery = {
                val permissions = galleryPermissions()
                val missing = permissions.filter {
                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                }
                if (missing.isEmpty()) {
                    galleryItems = runCatching { MediaRepository(context).loadRecent() }.getOrDefault(emptyList())
                    screen = "gallery"
                } else {
                    galleryPermissionLauncher.launch(missing.toTypedArray())
                }
            },
            onRequestCamera = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
        )
    }
}

private fun galleryPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

@Composable
private fun CameraScreen(
    status: String,
    onStatus: (String) -> Unit,
    onOpenGallery: () -> Unit,
    onRequestCamera: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val controller = remember(previewView, lifecycleOwner) {
        CameraController(context, previewView, lifecycleOwner) { onStatus(it) }
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) onStatus("MICROPHONE DENIED · RECORDING WITHOUT AUDIO")
        controller.startRecording()
        recording = true
    }

    DisposableEffect(controller, lensFacing, cameraGranted) {
        if (cameraGranted) controller.bind(lensFacing)
        onDispose { controller.release() }
    }
    LaunchedEffect(status) {
        if (status == "RECORDING VIDEO") recording = true
        if (status == "VIDEO SAVED" || status.startsWith("VIDEO ERROR")) recording = false
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("MaYCaM", color = Color(0xFFF4F7FC), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text("NATIVE CAMERA STUDIO", color = Color(0xFF45D9E8), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Surface(color = Color(0xFF14232C), shape = RoundedCornerShape(50)) {
                Text(if (recording) "● REC" else "● LIVE", color = if (recording) Color(0xFFFF5A68) else Color(0xFF45D9E8), modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black, RoundedCornerShape(22.dp))) {
            if (cameraGranted) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoundControl(
                        icon = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        description = "Toggle flash",
                        active = flashEnabled,
                        onClick = {
                            flashEnabled = !flashEnabled
                            controller.setTorch(flashEnabled)
                        }
                    )
                    RoundControl(
                        icon = Icons.Default.FlipCameraAndroid,
                        description = "Switch camera",
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                            flashEnabled = false
                            zoom = 1f
                        }
                    )
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    color = Color(0x99080B12),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(status, color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color(0xFF45D9E8), modifier = Modifier.size(42.dp))
                    Text("Camera permission is required", color = Color.White)
                    Button(onClick = onRequestCamera) { Text("ALLOW CAMERA") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ZOOM", color = Color(0xFF9AA8C0), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Slider(
                value = zoom,
                onValueChange = { zoom = it; controller.setZoom(it) },
                valueRange = 1f..4f,
                modifier = Modifier.weight(1f),
                enabled = cameraGranted
            )
            Text(String.format(Locale.US, "%.1fx", zoom), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundControl(icon = Icons.Default.Collections, description = "Open gallery", onClick = onOpenGallery, size = 52)
                Text("GALLERY", color = Color(0xFF9AA8C0), style = MaterialTheme.typography.labelSmall)
            }
            Surface(
                modifier = Modifier.size(76.dp).clickable(enabled = cameraGranted && !recording) { controller.takePhoto(flashEnabled) },
                shape = CircleShape,
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(5.dp, Color(0xFF45D9E8))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Take photo", tint = Color(0xFF101722), modifier = Modifier.size(30.dp))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundControl(
                    icon = if (recording) Icons.Default.Stop else Icons.Default.Videocam,
                    description = if (recording) "Stop recording" else "Start recording",
                    active = recording,
                    size = 52,
                    onClick = {
                        if (recording) {
                            controller.stopRecording()
                            recording = false
                        } else if (!controller.isReady()) {
                            onStatus("CAMERA IS NOT READY")
                        } else {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                controller.startRecording()
                                recording = true
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                )
                Text(if (recording) "STOP" else "VIDEO", color = Color(0xFF9AA8C0), style = MaterialTheme.typography.labelSmall)
            }
        }
        Text("PHOTO  ·  VIDEO  ·  MEDIA", color = Color(0xFF596579), modifier = Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RoundControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    size: Int = 44
) {
    Surface(
        modifier = Modifier.size(size.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) Color(0xFF17434B) else Color(0xCC182230)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (active) Color(0xFF45D9E8) else Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun GalleryScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (Uri, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Column(modifier = Modifier.weight(1f)) {
                Text("GALLERY", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("PHOTO & VIDEO", color = Color(0xFF45D9E8), style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onRefresh) { Text("REFRESH", color = Color(0xFF45D9E8)) }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Collections, contentDescription = null, tint = Color(0xFF607086), modifier = Modifier.size(42.dp))
                    Text("No media found", color = Color.White)
                    Text("Captured photos and videos will appear here.", color = Color(0xFF8C98AA), style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.uri.toString() }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(item.uri, item.mimeType) },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF151D29)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                if (item.isVideo) Icons.Default.PlayCircle else Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = Color(0xFF45D9E8),
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (item.isVideo) "VIDEO" else "PHOTO", color = Color(0xFF8C98AA), style = MaterialTheme.typography.labelSmall)
                            }
                            Text(SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(item.dateAdded * 1000)), color = Color(0xFF8C98AA), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
