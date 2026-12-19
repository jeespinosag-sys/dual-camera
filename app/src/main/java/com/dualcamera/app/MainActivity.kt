package com.dualcamera.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var cameraScreen: View
    private lateinit var resultScreen: View
    private lateinit var stepLabel: TextView
    private lateinit var shutter: View
    private lateinit var galleryThumb: ImageView
    private lateinit var restartBtn: TextView
    private lateinit var composition: FrameLayout
    private lateinit var stickerLayer: FrameLayout
    private lateinit var frontImage: ImageView
    private lateinit var backImage: ImageView
    private lateinit var filterRow: LinearLayout
    private lateinit var hatRow: LinearLayout
    private lateinit var saveBtn: Button

    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var step = 1 // 1 = cámara delantera, 2 = cámara trasera
    private var frontBitmap: Bitmap? = null
    private var lastUri: Uri? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val filterButtons = mutableListOf<Button>()

    private class Filter(val name: String, val matrix: ColorMatrix?)

    private fun cm(vararg v: Float) = ColorMatrix(v)

    private val filters: List<Filter> by lazy {
        listOf(
            Filter("Normal", null),
            Filter("B/N", ColorMatrix().apply { setSaturation(0f) }),
            Filter(
                "Sepia",
                cm(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter("Vívido", ColorMatrix().apply { setSaturation(1.7f) }),
            Filter(
                "Cálido",
                cm(
                    1.15f, 0f, 0f, 0f, 8f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 0.85f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                "Frío",
                cm(
                    0.9f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1.15f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                "Vintage",
                cm(
                    0.9f, 0.1f, 0f, 0f, 25f,
                    0.1f, 0.8f, 0.1f, 0f, 12f,
                    0f, 0.1f, 0.7f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                "Contraste",
                cm(
                    1.4f, 0f, 0f, 0f, -51f,
                    0f, 1.4f, 0f, 0f, -51f,
                    0f, 0f, 1.4f, 0f, -51f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                "Negativo",
                cm(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    private val hats = listOf("🎩", "👑", "🧢", "🤠", "🎓", "👒", "🎅", "🕶️", "🎀", "⭐")

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCamera(step == 1)
            } else {
                toast("Necesito el permiso de cámara para funcionar")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        cameraScreen = findViewById(R.id.cameraScreen)
        resultScreen = findViewById(R.id.resultScreen)
        stepLabel = findViewById(R.id.stepLabel)
        shutter = findViewById(R.id.shutter)
        galleryThumb = findViewById(R.id.galleryThumb)
        restartBtn = findViewById(R.id.restartBtn)
        composition = findViewById(R.id.composition)
        stickerLayer = findViewById(R.id.stickerLayer)
        frontImage = findViewById(R.id.frontImage)
        backImage = findViewById(R.id.backImage)
        filterRow = findViewById(R.id.filterRow)
        hatRow = findViewById(R.id.hatRow)
        saveBtn = findViewById(R.id.saveBtn)

        shutter.setOnClickListener { takePhoto() }
        restartBtn.setOnClickListener { restart() }
        galleryThumb.setOnClickListener { openGallery() }
        findViewById<Button>(R.id.retakeBtn).setOnClickListener { restart() }
        findViewById<Button>(R.id.clearStickersBtn).setOnClickListener { stickerLayer.removeAllViews() }
        saveBtn.setOnClickListener { saveResult() }

        buildRows()
        updateStepUi()
        loadLastThumbnail()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera(true)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        worker.shutdown()
    }

    // ---------------------------------------------------------------- Cámara

    private fun startCamera(front: Boolean) {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = capture
                val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview, capture)
            } catch (e: Exception) {
                toast("No se pudo abrir la cámara " + (if (front) "delantera" else "trasera"))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val isFront = step == 1
        shutter.isEnabled = false
        capture.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val rotation = image.imageInfo.rotationDegrees
                    val raw = image.toBitmap()
                    image.close()
                    val m = Matrix()
                    m.postRotate(rotation.toFloat())
                    if (isFront) m.postScale(-1f, 1f) // efecto espejo como en la vista previa
                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                    val bmp = downscale(rotated)
                    runOnUiThread { onPhotoTaken(bmp) }
                } catch (e: Exception) {
                    runOnUiThread {
                        toast("Error al procesar la foto")
                        shutter.isEnabled = true
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                runOnUiThread {
                    toast("Error al hacer la foto")
                    shutter.isEnabled = true
                }
            }
        })
    }

    private fun downscale(b: Bitmap, max: Int = 1800): Bitmap {
        val m = maxOf(b.width, b.height)
        if (m <= max) return b
        val s = max.toFloat() / m
        return Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
    }

    private fun onPhotoTaken(bmp: Bitmap) {
        if (step == 1) {
            frontBitmap = bmp
            step = 2
            updateStepUi()
            shutter.isEnabled = true
            startCamera(false)
        } else {
            showResult(frontBitmap, bmp)
        }
    }

    private fun updateStepUi() {
        if (step == 1) {
            stepLabel.text = "Paso 1 de 2 · Cámara delantera 🤳"
            restartBtn.visibility = View.GONE
        } else {
            stepLabel.text = "Paso 2 de 2 · Ahora la cámara trasera 📷"
            restartBtn.visibility = View.VISIBLE
        }
    }

    private fun restart() {
        frontBitmap = null
        step = 1
        stickerLayer.removeAllViews()
        selectFilter(0)
        resultScreen.visibility = View.GONE
        cameraScreen.visibility = View.VISIBLE
        updateStepUi()
        shutter.isEnabled = true
        startCamera(true)
    }

    // ------------------------------------------------------------- Resultado

    private fun showResult(front: Bitmap?, back: Bitmap) {
        frontImage.setImageBitmap(front)
        backImage.setImageBitmap(back)
        cameraProvider?.unbindAll()
        cameraScreen.visibility = View.GONE
        resultScreen.visibility = View.VISIBLE
        shutter.isEnabled = true
    }

    private fun buildRows() {
        filters.forEachIndexed { index, f ->
            val b = Button(this, null, android.R.attr.borderlessButtonStyle)
            b.text = f.name
            b.isAllCaps = false
            b.setTextColor(Color.WHITE)
            b.setOnClickListener { selectFilter(index) }
            filterRow.addView(b)
            filterButtons.add(b)
        }
        selectFilter(0)

        hats.forEach { emoji ->
            val b = Button(this, null, android.R.attr.borderlessButtonStyle)
            b.text = emoji
            b.textSize = 26f
            b.setOnClickListener { addSticker(emoji) }
            hatRow.addView(b)
        }
    }

    private fun selectFilter(index: Int) {
        val matrix = filters[index].matrix
        val f = if (matrix == null) null else ColorMatrixColorFilter(matrix)
        frontImage.colorFilter = f
        backImage.colorFilter = f
        filterButtons.forEachIndexed { i, b ->
            b.setBackgroundColor(if (i == index) 0x55FFFFFF else Color.TRANSPARENT)
        }
    }

    private fun addSticker(emoji: String) {
        val tv = TextView(this)
        tv.text = emoji
        tv.textSize = 64f
        tv.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        tv.setOnTouchListener(StickerTouch(tv))
        stickerLayer.addView(tv)
    }

    /** Arrastrar con un dedo, pellizcar con dos para el tamaño, doble toque para quitar. */
    private inner class StickerTouch(private val sticker: View) : View.OnTouchListener {
        private var lastX = 0f
        private var lastY = 0f
        private var startDist = 0f
        private var startScale = 1f
        private var wasMulti = false

        private val detector = GestureDetector(
            this@MainActivity,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    stickerLayer.removeView(sticker)
                    return true
                }
            }
        )

        private fun dist(e: MotionEvent): Float =
            hypot(e.getRawX(0) - e.getRawX(1), e.getRawY(0) - e.getRawY(1))

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            detector.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = e.rawX
                    lastY = e.rawY
                    wasMulti = false
                    sticker.bringToFront()
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (e.pointerCount == 2) {
                        startDist = dist(e)
                        startScale = sticker.scaleX
                        wasMulti = true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (e.pointerCount >= 2) {
                        if (startDist > 0f) {
                            val s = (startScale * dist(e) / startDist).coerceIn(0.4f, 6f)
                            sticker.scaleX = s
                            sticker.scaleY = s
                        }
                    } else if (wasMulti) {
                        lastX = e.rawX
                        lastY = e.rawY
                        wasMulti = false
                    } else {
                        sticker.translationX += e.rawX - lastX
                        sticker.translationY += e.rawY - lastY
                        lastX = e.rawX
                        lastY = e.rawY
                    }
                }
            }
            return true
        }
    }

    // --------------------------------------------------------------- Guardar

    private fun saveResult() {
        val w = composition.width
        val h = composition.height
        if (w == 0 || h == 0) return
        val scale = 2f
        val bmp = Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        composition.draw(canvas)

        saveBtn.isEnabled = false
        worker.execute {
            val uri = saveToGallery(bmp)
            runOnUiThread {
                saveBtn.isEnabled = true
                if (uri != null) {
                    toast("Foto guardada en la galería ✅")
                    lastUri = uri
                    galleryThumb.setImageBitmap(Bitmap.createScaledBitmap(bmp, 160, (160f * h / w).toInt(), true))
                } else {
                    toast("No se pudo guardar la foto")
                }
            }
        }
    }

    private fun saveToGallery(bmp: Bitmap): Uri? {
        return try {
            val name = "DualCamera_" +
                SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DualCamera")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            null
        }
    }

    // --------------------------------------------------------------- Galería

    private fun loadLastThumbnail() {
        worker.execute {
            try {
                val cursor = contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?",
                    arrayOf("Pictures/DualCamera%"),
                    MediaStore.Images.Media.DATE_ADDED + " DESC"
                )
                cursor?.use { c ->
                    if (c.moveToFirst()) {
                        val uri = ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0)
                        )
                        val thumb = contentResolver.loadThumbnail(uri, Size(240, 240), null)
                        runOnUiThread {
                            lastUri = uri
                            galleryThumb.setImageBitmap(thumb)
                        }
                    }
                }
            } catch (e: Exception) {
                // sin miniatura: no pasa nada
            }
        }
    }

    private fun openGallery() {
        val uri = lastUri
        val intent = if (uri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast("No encuentro una app de galería")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
