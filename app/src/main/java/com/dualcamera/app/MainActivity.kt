package com.dualcamera.app

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var backPreview: PreviewView
    private lateinit var frontPreview: PreviewView
    private var dualMode = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCameras()
            } else {
                Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        backPreview = findViewById(R.id.backPreview)
        frontPreview = findViewById(R.id.frontPreview)
        backPreview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        frontPreview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE

        val radius = 20f * resources.displayMetrics.density
        frontPreview.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        frontPreview.clipToOutline = true

        findViewById<View>(R.id.captureButton).setOnClickListener { capture() }

        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startCameras()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCameras() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            provider.unbindAll()
            dualMode = tryBindDual(provider)
            if (!dualMode) {
                bindBackOnly(provider)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun tryBindDual(provider: ProcessCameraProvider): Boolean {
        val supported = provider.availableConcurrentCameraInfos.any { it.size >= 2 }
        if (!supported) return false
        return try {
            val backUseCase = Preview.Builder().build()
            backUseCase.setSurfaceProvider(backPreview.surfaceProvider)
            val frontUseCase = Preview.Builder().build()
            frontUseCase.setSurfaceProvider(frontPreview.surfaceProvider)

            val backGroup = UseCaseGroup.Builder().addUseCase(backUseCase).build()
            val frontGroup = UseCaseGroup.Builder().addUseCase(frontUseCase).build()

            provider.bindToLifecycle(
                listOf(
                    ConcurrentCamera.SingleCameraConfig(
                        CameraSelector.DEFAULT_BACK_CAMERA, backGroup, this
                    ),
                    ConcurrentCamera.SingleCameraConfig(
                        CameraSelector.DEFAULT_FRONT_CAMERA, frontGroup, this
                    )
                )
            )
            frontPreview.visibility = View.VISIBLE
            true
        } catch (e: Exception) {
            provider.unbindAll()
            false
        }
    }

    private fun bindBackOnly(provider: ProcessCameraProvider) {
        try {
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(backPreview.surfaceProvider)
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            frontPreview.visibility = View.GONE
            Toast.makeText(this, R.string.single_camera_only, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.camera_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun capture() {
        val back = backPreview.bitmap
        if (back == null) {
            Toast.makeText(this, R.string.not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        val result = back.copy(Bitmap.Config.ARGB_8888, true)
        val front = if (dualMode) frontPreview.bitmap else null
        if (front != null) {
            val canvas = Canvas(result)
            val width = result.width / 3f
            val height = front.height * width / front.width
            val margin = result.width / 24f
            val rect = RectF(
                result.width - width - margin,
                margin,
                result.width - margin,
                margin + height
            )
            val corner = width / 6f
            val clip = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(
                front, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
        }
        save(result)
    }

    private fun save(bitmap: Bitmap) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "DualCamera_$stamp.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DualCamera")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, R.string.save_error, Toast.LENGTH_SHORT).show()
            return
        }
        val ok = contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
        } ?: false
        Toast.makeText(this, if (ok) R.string.saved else R.string.save_error, Toast.LENGTH_SHORT).show()
    }
}
