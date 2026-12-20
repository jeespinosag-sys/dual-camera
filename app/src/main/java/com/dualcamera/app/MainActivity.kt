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
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Size
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var cameraScreen: View
    private lateinit var resultScreen: View
    private lateinit var galleryScreen: View
    private lateinit var stepLabel: TextView
    private lateinit var shutter: View
    private lateinit var galleryThumb: ImageView
    private lateinit var restartBtn: TextView
    private lateinit var modeRow: View
    private lateinit var modePhoto: TextView
    private lateinit var modeVideo: TextView
    private lateinit var composition: FrameLayout
    private lateinit var stickerLayer: FrameLayout
    private lateinit var frontImage: ImageView
    private lateinit var backImage: ImageView
    private lateinit var sizeSeek: SeekBar
    private lateinit var filterRow: LinearLayout
    private lateinit var hatRow: LinearLayout
    private lateinit var saveBtn: Button
    private lateinit var galleryGrid: GridView
    private lateinit var galleryEmpty: TextView
    private lateinit var bannerContainer: FrameLayout

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var step = 1 // 1 = cámara delantera, 2 = cámara trasera
    private var videoMode = false
    private var isRecording = false
    private var frontBitmap: Bitmap? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val thumbPool = Executors.newFixedThreadPool(3)
    private val filterButtons = mutableListOf<Button>()

    // Anuncios
    private val launchTime = SystemClock.elapsedRealtime()
    private var adsInitialized = false
    private var appOpenAd: AppOpenAd? = null
    private var bannerView: AdView? = null
    private var bannerLoaded = false

    // Galería
    private class GalleryItem(val uri: Uri, val video: Boolean)

    private var galleryItems: List<GalleryItem> = emptyList()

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

    // Orejas de animales dibujadas como imagen (colores sólidos, sin transparencias)
    private val ears = listOf(
        R.drawable.ear_cat,
        R.drawable.ear_fox,
        R.drawable.ear_dog,
        R.drawable.ear_bunny,
        R.drawable.ear_bear,
        R.drawable.ear_mouse,
        R.drawable.ear_panda
    )

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCamera(step == 1)
            } else {
                toast("Necesito el permiso de cámara para funcionar")
            }
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) toast("Sin permiso de micrófono, los vídeos no tendrán sonido")
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        cameraScreen = findViewById(R.id.cameraScreen)
        resultScreen = findViewById(R.id.resultScreen)
        galleryScreen = findViewById(R.id.galleryScreen)
        stepLabel = findViewById(R.id.stepLabel)
        shutter = findViewById(R.id.shutter)
        galleryThumb = findViewById(R.id.galleryThumb)
        restartBtn = findViewById(R.id.restartBtn)
        modeRow = findViewById(R.id.modeRow)
        modePhoto = findViewById(R.id.modePhoto)
        modeVideo = findViewById(R.id.modeVideo)
        composition = findViewById(R.id.composition)
        stickerLayer = findViewById(R.id.stickerLayer)
        frontImage = findViewById(R.id.frontImage)
        backImage = findViewById(R.id.backImage)
        sizeSeek = findViewById(R.id.sizeSeek)
        filterRow = findViewById(R.id.filterRow)
        hatRow = findViewById(R.id.hatRow)
        saveBtn = findViewById(R.id.saveBtn)
        galleryGrid = findViewById(R.id.galleryGrid)
        galleryEmpty = findViewById(R.id.galleryEmpty)
        bannerContainer = findViewById(R.id.bannerContainer)

        shutter.setOnClickListener { if (videoMode) toggleRecording() else takePhoto() }
        restartBtn.setOnClickListener { restart() }
        galleryThumb.setOnClickListener { openGallery() }
        modePhoto.setOnClickListener { setMode(false) }
        modeVideo.setOnClickListener { setMode(true) }
        findViewById<View>(R.id.closeBtn).setOnClickListener { restart() }
        findViewById<View>(R.id.retakeBtn).setOnClickListener { restart() }
        findViewById<View>(R.id.galleryBack).setOnClickListener { closeGallery() }
        findViewById<Button>(R.id.clearStickersBtn).setOnClickListener { stickerLayer.removeAllViews() }
        saveBtn.setOnClickListener { saveResult() }
        galleryGrid.setOnItemClickListener { _, _, position, _ ->
            galleryItems.getOrNull(position)?.let { openItem(it) }
        }

        // Tamaño del selfie con la barra deslizante
        sizeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val s = (progress + 40) / 100f
                    frontImage.scaleX = s
                    frontImage.scaleY = s
                    clampPip()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })

        // El selfie se arrastra con un dedo y se agranda/encoge pellizcando
        frontImage.setOnTouchListener(
            DragScaleTouch(frontImage, null, 0.4f, 2.6f) {
                clampPip()
                syncSeek()
            }
        )

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    galleryScreen.visibility == View.VISIBLE -> closeGallery()
                    resultScreen.visibility == View.VISIBLE -> restart()
                    else -> finish()
                }
            }
        })

        buildRows()
        updateModeUi()
        updateStepUi()
        loadLastThumbnail()

        if (hasCameraPermission()) {
            startCamera(true)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }

        setupConsentAndAds()
    }

    override fun onResume() {
        super.onResume()
        bannerView?.resume()
        maybeShowAppOpen()
    }

    override fun onPause() {
        bannerView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        bannerView?.destroy()
        worker.shutdown()
        thumbPool.shutdown()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    // ---------------------------------------------------------------- Cámara

    private fun startCamera(front: Boolean) {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
                provider.unbindAll()
                if (videoMode) {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.from(
                                Quality.HD,
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                            )
                        )
                        .build()
                    val vc = VideoCapture.withOutput(recorder)
                    videoCapture = vc
                    imageCapture = null
                    provider.bindToLifecycle(this, selector, preview, vc)
                } else {
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture
                    videoCapture = null
                    provider.bindToLifecycle(this, selector, preview, capture)
                }
            } catch (e: Exception) {
                toast("No se pudo abrir la cámara " + (if (front) "delantera" else "trasera"))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun setMode(video: Boolean) {
        if (isRecording || step != 1 || videoMode == video) return
        videoMode = video
        updateModeUi()
        updateStepUi()
        if (video && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (hasCameraPermission()) startCamera(true)
    }

    private fun updateModeUi() {
        val on = Color.parseColor("#FFB300")
        modePhoto.setTextColor(if (!videoMode) on else Color.WHITE)
        modeVideo.setTextColor(if (videoMode) on else Color.WHITE)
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

    // ----------------------------------------------------------------- Vídeo

    private fun toggleRecording() {
        val vc = videoCapture ?: return
        val current = recording
        if (current != null) {
            current.stop() // el resto lo hace onRecordEvent al terminar
            return
        }
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val name = "DualCamera_" + stamp + (if (step == 1) "_delantera" else "_trasera")
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/DualCamera")
            }
            val options = MediaStoreOutputOptions.Builder(
                contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values).build()
            var pending = vc.output.prepareRecording(this, options)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                pending = pending.withAudioEnabled()
            }
            isRecording = true
            updateStepUi()
            recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
                onRecordEvent(event)
            }
        } catch (e: Exception) {
            isRecording = false
            recording = null
            updateStepUi()
            toast("No se pudo empezar a grabar")
        }
    }

    private fun onRecordEvent(event: VideoRecordEvent) {
        if (event !is VideoRecordEvent.Finalize) return
        recording = null
        isRecording = false
        if (event.hasError()) {
            toast("No se pudo guardar el vídeo, inténtalo otra vez")
            updateStepUi()
            return
        }
        if (step == 1) {
            step = 2
            updateStepUi()
            startCamera(false)
        } else {
            toast("Vídeos guardados en la galería ✅")
            restart()
            loadLastThumbnail()
        }
    }

    private fun updateStepUi() {
        val cam = if (step == 1) "Cámara delantera 🤳" else "Ahora la cámara trasera 📷"
        stepLabel.text = when {
            isRecording -> "● Grabando… toca para parar"
            videoMode -> "Vídeo $step de 2 · $cam"
            else -> "Paso $step de 2 · $cam"
        }
        restartBtn.visibility = if (step == 2 && !isRecording) View.VISIBLE else View.GONE
        modeRow.visibility = if (step == 1 && !isRecording) View.VISIBLE else View.GONE
        shutter.setBackgroundResource(
            when {
                isRecording -> R.drawable.shutter_rec_bg
                videoMode -> R.drawable.shutter_video_bg
                else -> R.drawable.shutter_bg
            }
        )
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
        if (front != null) {
            composition.doOnLayout { setupPip(front) }
        }
    }

    /** Pone el selfie abajo a la izquierda, con un tamaño inicial razonable. */
    private fun setupPip(front: Bitmap) {
        val pad = dp(3)
        val pipW = (composition.width * 0.35f).toInt()
        val innerW = pipW - 2 * pad
        val innerH = (innerW * front.height.toFloat() / front.width).toInt()
        val lp = FrameLayout.LayoutParams(pipW, innerH + 2 * pad, Gravity.BOTTOM or Gravity.START)
        lp.setMargins(dp(12), 0, 0, dp(12))
        frontImage.layoutParams = lp
        frontImage.translationX = 0f
        frontImage.translationY = 0f
        frontImage.scaleX = 1f
        frontImage.scaleY = 1f
        sizeSeek.progress = 60 // escala 1,0
        // El tamaño crece desde la esquina de abajo a la izquierda
        frontImage.pivotX = 0f
        frontImage.pivotY = lp.height.toFloat()
    }

    /** Evita que el selfie se salga de la foto. */
    private fun clampPip() {
        val v = frontImage
        val w = composition.width.toFloat()
        val h = composition.height.toFloat()
        if (w == 0f || h == 0f) return
        val sw = v.width * v.scaleX
        val sh = v.height * v.scaleY
        val left = v.left + v.translationX
        val bottom = v.top + v.height + v.translationY
        val top = bottom - sh
        var dx = 0f
        var dy = 0f
        if (left + sw > w) dx = w - (left + sw)
        if (left + dx < 0f) dx = -left
        if (bottom > h) dy = h - bottom
        if (top + dy < 0f) dy = -top
        v.translationX += dx
        v.translationY += dy
    }

    private fun syncSeek() {
        sizeSeek.progress = (frontImage.scaleX * 100f - 40f).toInt().coerceIn(0, 220)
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

        ears.forEach { res ->
            val b = ImageButton(this, null, android.R.attr.borderlessButtonStyle)
            b.setImageResource(res)
            b.scaleType = ImageView.ScaleType.FIT_CENTER
            b.setPadding(dp(6), dp(6), dp(6), dp(6))
            b.layoutParams = LinearLayout.LayoutParams(dp(84), dp(56))
            b.setOnClickListener { addEars(res) }
            hatRow.addView(b)
        }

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
        tv.setOnTouchListener(DragScaleTouch(tv, stickerLayer, 0.4f, 6f, null))
        stickerLayer.addView(tv)
    }

    private fun addEars(res: Int) {
        val iv = ImageView(this)
        iv.setImageResource(res)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        iv.alpha = 1f
        iv.layoutParams = FrameLayout.LayoutParams(dp(170), dp(110), Gravity.CENTER)
        iv.setOnTouchListener(DragScaleTouch(iv, stickerLayer, 0.4f, 6f, null))
        stickerLayer.addView(iv)
    }

    /**
     * Arrastrar con un dedo y pellizcar con dos para el tamaño.
     * Si removeFrom no es null, un doble toque quita la vista (accesorios).
     */
    private inner class DragScaleTouch(
        private val target: View,
        private val removeFrom: ViewGroup?,
        private val minScale: Float,
        private val maxScale: Float,
        private val onChanged: (() -> Unit)?
    ) : View.OnTouchListener {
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
                    val layer = removeFrom ?: return false
                    layer.removeView(target)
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
                    if (removeFrom != null) target.bringToFront()
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (e.pointerCount == 2) {
                        startDist = dist(e)
                        startScale = target.scaleX
                        wasMulti = true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (e.pointerCount >= 2) {
                        if (startDist > 0f) {
                            val s = (startScale * dist(e) / startDist).coerceIn(minScale, maxScale)
                            target.scaleX = s
                            target.scaleY = s
                            onChanged?.invoke()
                        }
                    } else if (wasMulti) {
                        lastX = e.rawX
                        lastY = e.rawY
                        wasMulti = false
                    } else {
                        target.translationX += e.rawX - lastX
                        target.translationY += e.rawY - lastY
                        lastX = e.rawX
                        lastY = e.rawY
                        onChanged?.invoke()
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

    /** Fotos y vídeos guardados por la app, del más nuevo al más antiguo. */
    private fun queryGallery(): List<GalleryItem> {
        val found = mutableListOf<Triple<Long, Uri, Boolean>>()
        fun scan(base: Uri, folder: String, video: Boolean) {
            try {
                contentResolver.query(
                    base,
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED),
                    MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?",
                    arrayOf(folder + "%"),
                    MediaStore.MediaColumns.DATE_ADDED + " DESC"
                )?.use { c ->
                    while (c.moveToNext()) {
                        found.add(
                            Triple(c.getLong(1), ContentUris.withAppendedId(base, c.getLong(0)), video)
                        )
                    }
                }
            } catch (e: Exception) {
                // sin acceso: se ignora
            }
        }
        scan(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/DualCamera", false)
        scan(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/DualCamera", true)
        return found.sortedByDescending { it.first }.map { GalleryItem(it.second, it.third) }
    }

    private fun loadLastThumbnail() {
        worker.execute {
            try {
                val first = queryGallery().firstOrNull() ?: return@execute
                val thumb = contentResolver.loadThumbnail(first.uri, Size(240, 240), null)
                runOnUiThread { galleryThumb.setImageBitmap(thumb) }
            } catch (e: Exception) {
                // sin miniatura: no pasa nada
            }
        }
    }

    private fun openGallery() {
        galleryScreen.visibility = View.VISIBLE
        worker.execute {
            val items = queryGallery()
            runOnUiThread {
                galleryItems = items
                galleryGrid.adapter = GalleryAdapter(items)
                galleryEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }
        loadBanner()
    }

    private fun closeGallery() {
        galleryScreen.visibility = View.GONE
        loadLastThumbnail()
    }

    private fun openItem(item: GalleryItem) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, if (item.video) "video/*" else "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast("No encuentro una app para abrirlo")
        }
    }

    private inner class GalleryAdapter(private val items: List<GalleryItem>) : BaseAdapter() {
        private val cellSize = resources.displayMetrics.widthPixels / 3

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val cell: FrameLayout
            val img: ImageView
            val play: TextView
            if (convertView == null) {
                cell = FrameLayout(this@MainActivity)
                cell.layoutParams = AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cellSize
                )
                img = ImageView(this@MainActivity)
                img.scaleType = ImageView.ScaleType.CENTER_CROP
                img.setBackgroundColor(0xFF222222.toInt())
                cell.addView(
                    img,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                play = TextView(this@MainActivity)
                play.text = "▶"
                play.setTextColor(Color.WHITE)
                play.textSize = 20f
                cell.addView(
                    play,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM or Gravity.END
                    ).apply { setMargins(0, 0, dp(6), dp(4)) }
                )
            } else {
                cell = convertView as FrameLayout
                img = cell.getChildAt(0) as ImageView
                play = cell.getChildAt(1) as TextView
            }
            val item = items[position]
            img.setImageDrawable(null)
            img.tag = item.uri
            play.visibility = if (item.video) View.VISIBLE else View.GONE
            thumbPool.execute {
                try {
                    val t = contentResolver.loadThumbnail(item.uri, Size(300, 300), null)
                    runOnUiThread { if (img.tag == item.uri) img.setImageBitmap(t) }
                } catch (e: Exception) {
                    // sin miniatura
                }
            }
            return cell
        }
    }

    // --------------------------------------------------------------- Anuncios

    /** Pide el consentimiento (obligatorio en la UE) y, si se puede, inicia AdMob. */
    private fun setupConsentAndAds() {
        val info = UserMessagingPlatform.getConsentInformation(this)
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            this,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { _ ->
                    if (info.canRequestAds()) initAds()
                }
            },
            { _ ->
                if (info.canRequestAds()) initAds()
            }
        )
        if (info.canRequestAds()) initAds()
    }

    private fun initAds() {
        if (adsInitialized) return
        adsInitialized = true
        MobileAds.initialize(this) {}
        loadAppOpen()
        if (galleryScreen.visibility == View.VISIBLE) loadBanner()
    }

    private fun loadAppOpen() {
        if (appOpenShownInProcess) return
        AppOpenAd.load(
            this,
            AdsConfig.appOpenUnit,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    maybeShowAppOpen()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    appOpenAd = null
                }
            }
        )
    }

    /** Anuncio de inicio: solo al abrir la app (una vez por arranque) y si carga rápido. */
    private fun maybeShowAppOpen() {
        val ad = appOpenAd ?: return
        if (appOpenShownInProcess || isFinishing) return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (SystemClock.elapsedRealtime() - launchTime > 10_000) {
            appOpenAd = null
            return
        }
        appOpenShownInProcess = true
        appOpenAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdFailedToShowFullScreenContent(adError: AdError) {}
            override fun onAdDismissedFullScreenContent() {}
        }
        ad.show(this)
    }

    /** Banner de la galería. */
    private fun loadBanner() {
        if (!adsInitialized || bannerLoaded) return
        bannerLoaded = true
        val v = AdView(this)
        v.setAdSize(AdSize.BANNER)
        v.adUnitId = AdsConfig.bannerUnit
        bannerContainer.removeAllViews()
        bannerContainer.addView(
            v,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        bannerView = v
        v.loadAd(AdRequest.Builder().build())
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        // Para no repetir el anuncio de inicio si se recrea la pantalla
        private var appOpenShownInProcess = false
    }
}
