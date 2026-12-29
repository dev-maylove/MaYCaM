package com.mport.maycam.camera

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executor

class CameraController(
    private val context: Context,
    private val previewView: PreviewView,
    private val lifecycleOwner: LifecycleOwner,
    private val onMessage: (String) -> Unit
) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)

    fun bind(lensFacing: Int) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val video = VideoCapture.withOutput(recorder)
                // CameraSelector.Builder.setLensFacing() is not part of the
                // CameraX API. Use the built-in selectors for each lens direction.
                val selector = when (lensFacing) {
                    CameraSelector.LENS_FACING_FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    capture,
                    video
                )
                imageCapture = capture
                videoCapture = video
                onMessage("CAMERA READY")
            } catch (error: Exception) {
                Log.e("MaYCaM", "Camera binding failed", error)
                onMessage("CAMERA UNAVAILABLE: ${error.localizedMessage ?: "unknown error"}")
            }
        }, mainExecutor)
    }

    fun isReady(): Boolean = imageCapture != null && videoCapture != null

    fun setTorch(enabled: Boolean) {
        val activeCamera = camera ?: return
        if (activeCamera.cameraInfo.hasFlashUnit()) {
            activeCamera.cameraControl.enableTorch(enabled)
        } else {
            onMessage("FLASH NOT AVAILABLE")
        }
    }

    fun setZoom(ratio: Float) {
        val activeCamera = camera ?: return
        val zoomState = activeCamera.cameraInfo.zoomState.value ?: return
        activeCamera.cameraControl.setZoomRatio(ratio.coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio))
    }

    fun takePhoto(flashEnabled: Boolean) {
        val capture = imageCapture ?: run {
            onMessage("CAMERA IS NOT READY")
            return
        }
        capture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "MAYCAM_$stamp")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/MaYCaM")
        }
        val output = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ).build()
        onMessage("CAPTURING PHOTO…")
        capture.takePicture(output, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                onMessage("PHOTO SAVED")
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e("MaYCaM", "Photo capture failed", exception)
                onMessage("PHOTO ERROR: ${exception.localizedMessage ?: "capture failed"}")
            }
        })
    }

    fun startRecording() {
        if (recording != null) return
        val video = videoCapture ?: run {
            onMessage("CAMERA IS NOT READY")
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "MAYCAM_$stamp")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/MaYCaM")
        }
        val output = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        var pending = video.output.prepareRecording(context, output)
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) pending = pending.withAudioEnabled()

        recording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onMessage("RECORDING VIDEO")
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    if (event.hasError()) {
                        Log.e("MaYCaM", "Video finalize error: ${event.error}")
                        onMessage("VIDEO ERROR: ${event.error}")
                    } else {
                        onMessage("VIDEO SAVED")
                    }
                }
            }
        }
    }

    fun stopRecording() {
        recording?.stop()
        onMessage("SAVING VIDEO…")
    }

    fun release() {
        recording?.stop()
        recording = null
        cameraProvider?.unbindAll()
        camera = null
    }
}
