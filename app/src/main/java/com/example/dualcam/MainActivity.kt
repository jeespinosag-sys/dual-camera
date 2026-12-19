package com.example.dualcam

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ConcurrentCamera.SingleCameraConfig
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var previewBack: PreviewView
    private lateinit var previewFront: PreviewView
    private var captureBack: ImageCapture? = null
    private var captureFront: ImageCapture? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCameras() else toast("Se necesita permiso de cámara")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        previewBack = findViewById(R.id.previewBack)
        previewFront = findViewById(R.id.previewFront)
        findViewById<Button>(R.id.btnCapture).setOnClickListener { takeBoth() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) startCameras() else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun startCameras() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            if (provider.availableConcurrentCameraInfos.isEmpty()) {
                toast("Este móvil no permite usar dos cámaras a la vez")
                return@addListener
            }
            provider.unbindAll()

            val pBack = Preview.Builder().build()
                .also { it.setSurfaceProvider(previewBack.surfaceProvider) }
            val pFront = Preview.Builder().build()
                .also { it.setSurfaceProvider(previewFront.surfaceProvider) }
            captureBack = ImageCapture.Builder().build()
            captureFront = ImageCapture.Builder().build()

            val back = SingleCameraConfig(
                CameraSelector.DEFAULT_BACK_CAMERA,
                UseCaseGroup.Builder().addUseCase(pBack).addUseCase(captureBack!!).build(),
                this
            )
            val front = SingleCameraConfig(
                CameraSelector.DEFAULT_FRONT_CAMERA,
                UseCaseGroup.Builder().addUseCase(pFront).addUseCase(captureFront!!).build(),
                this
            )
            try {
                provider.bindToLifecycle(listOf(back, front))
            } catch (e: Exception) {
                toast("Error al abrir las cámaras: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takeBoth() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        captureBack?.let { save(it, "principal_$stamp") }
        captureFront?.let { save(it, "frontal_$stamp") }
    }

    private fun save(capture: ImageCapture, name: String) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/DualCam")
        }
        val options = ImageCapture.OutputFileOptions.Builder(
            contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()

        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    toast("Guardada: $name")
                }
                override fun onError(e: ImageCaptureException) {
                    toast("Error en $name: ${e.message}")
                }
            }
        )
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
