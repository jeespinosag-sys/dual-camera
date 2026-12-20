package com.dualcamera.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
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
import android.widget.PopupMenu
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
import androidx.camera.video.FileOutputOptions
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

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
    private lateinit var bottomBar: View
    private lateinit var langBtn: TextView
    private lateinit var compositionHolder: FrameLayout
    private lateinit var rotateSeek: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var rotLabel: TextView
    private lateinit var filtersLabel: TextView
    private lateinit var accLabel: TextView
    private lateinit var galleryTitle: TextView
    private lateinit var retakeBtn: TextView
    private lateinit var clearBtn: Button

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var step = 1 // 1 = cámara delantera, 2 = cámara trasera
    private var videoMode = false
    private var isRecording = false
    private var frontBitmap: Bitmap? = null
    private var backBitmap: Bitmap? = null
    private var fitKey = ""

    // Idioma de la app (es / en)
    private var lang = "es"
    private lateinit var langCtx: Context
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

    private class Filter(val nameRes: Int, val matrix: ColorMatrix?)

    private fun cm(vararg v: Float) = ColorMatrix(v)

    private val filters: List<Filter> by lazy {
        listOf(
            Filter(R.string.filter_normal, null),
            Filter(R.string.filter_bw, ColorMatrix().apply { setSaturation(0f) }),
            Filter(
                R.string.filter_sepia,
                cm(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(R.string.filter_vivid, ColorMatrix().apply { setSaturation(1.7f) }),
            Filter(
                R.string.filter_warm,
                cm(
                    1.15f, 0f, 0f, 0f, 8f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 0.85f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                R.string.filter_cool,
                cm(
                    0.9f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1.15f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                R.string.filter_vintage,
                cm(
                    0.9f, 0.1f, 0f, 0f, 25f,
                    0.1f, 0.8f, 0.1f, 0f, 12f,
                    0f, 0.1f, 0.7f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                R.string.filter_contrast,
                cm(
                    1.4f, 0f, 0f, 0f, -51f,
                    0f, 1.4f, 0f, 0f, -51f,
                    0f, 0f, 1.4f, 0f, -51f,
                    0f, 0f, 0f, 1f, 0f
                )
            ),
            Filter(
                R.string.filter_negative,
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
                toast(str(R.string.toast_need_camera))
            }
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) toast(str(R.string.toast_no_mic))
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
        bottomBar = findViewById(R.id.bottomBar)
        langBtn = findViewById(R.id.langBtn)
        compositionHolder = findViewById(R.id.compositionHolder)
        rotateSeek = findViewById(R.id.rotateSeek)
        sizeLabel = findViewById(R.id.sizeLabel)
        rotLabel = findViewById(R.id.rotLabel)
        filtersLabel = findViewById(R.id.filtersLabel)
        accLabel = findViewById(R.id.accLabel)
        galleryTitle = findViewById(R.id.galleryTitle)
        retakeBtn = findViewById(R.id.retakeBtn)
        clearBtn = findViewById(R.id.clearStickersBtn)
        loadLang()

        shutter.setOnClickListener { if (videoMode) toggleRecording() else takePhoto() }
        restartBtn.setOnClickListener { restart() }
        galleryThumb.setOnClickListener { openGallery() }
        modePhoto.setOnClickListener { setMode(false) }
        modeVideo.setOnClickListener { setMode(true) }
        findViewById<View>(R.id.closeBtn).setOnClickListener { restart() }
        retakeBtn.setOnClickListener { restart() }
        langBtn.setOnClickListener { showLangMenu() }
        findViewById<View>(R.id.galleryBack).setOnClickListener { closeGallery() }
        clearBtn.setOnClickListener { stickerLayer.removeAllViews() }
        saveBtn.setOnClickListener { saveResult() }
        galleryGrid.setOnItemClickListener { _, _, position, _ ->
            galleryItems.getOrNull(position)?.let { openItem(it) }
        }

        // Giro del selfie con la barra deslizante (se pega a 0° cerca del centro)
        rotateSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val deg = progress - 180
                    frontImage.rotation = if (abs(deg) <= 3) 0f else deg.toFloat()
                    clampPip()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })

        // El composition se reajusta al formato de la foto (vertical u horizontal)
        compositionHolder.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            compositionHolder.post { fitComposition() }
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

        // El selfie se arrastra con un dedo; con dos dedos se agranda/encoge y se gira
        frontImage.setOnTouchListener(
            DragScaleTouch(frontImage, null, 0.4f, 2.6f, true) {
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
        applyLanguage()
        updateModeUi()
        updateStepUi()
        loadLastThumbnail()
        applyCameraLayout(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        updateOrientationLock()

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

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyCameraLayout(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
        updateTargetRotation()
        compositionHolder.post { fitComposition() }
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
                updateTargetRotation()
            } catch (e: Exception) {
                toast(str(if (front) R.string.toast_cam_front_fail else R.string.toast_cam_back_fail))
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
                        toast(str(R.string.toast_photo_process_error))
                        shutter.isEnabled = true
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                runOnUiThread {
                    toast(str(R.string.toast_photo_error))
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
            val name = "DualCamera_" + stamp + (if (step == 1) "_delantera" else "_trasera") + ".mp4"
            // Se graba primero en un archivo temporal de la app y luego se copia a la galería
            val dir = File(cacheDir, "videos")
            dir.mkdirs()
            val file = File(dir, name)
            val options = FileOutputOptions.Builder(file).build()
            var pending = vc.output.prepareRecording(this, options)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                pending = pending.withAudioEnabled()
            }
            isRecording = true
            updateStepUi()
            recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
                onRecordEvent(event, file)
            }
        } catch (e: Exception) {
            isRecording = false
            recording = null
            updateStepUi()
            toast(str(R.string.toast_rec_start_fail))
        }
    }

    private fun onRecordEvent(event: VideoRecordEvent, file: File) {
        if (event !is VideoRecordEvent.Finalize) return
        recording = null
        isRecording = false
        if (event.hasError()) {
            file.delete()
            val code = event.error
            toast(
                when (code) {
                    VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> str(R.string.toast_video_too_short)
                    VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> str(R.string.toast_no_storage)
                    else -> str(R.string.toast_video_save_fail, code)
                }
            )
            updateStepUi()
            return
        }
        shutter.isEnabled = false
        updateStepUi()
        worker.execute {
            val uri = saveVideoToGallery(file)
            file.delete()
            runOnUiThread {
                shutter.isEnabled = true
                if (uri == null) {
                    toast(str(R.string.toast_video_copy_fail))
                    updateStepUi()
                    return@runOnUiThread
                }
                if (step == 1) {
                    step = 2
                    updateStepUi()
                    startCamera(false)
                } else {
                    toast(str(R.string.toast_videos_saved))
                    restart()
                    loadLastThumbnail()
                }
            }
        }
    }

    /** Copia el vídeo grabado a Movies/DualCamera para que salga en la galería. */
    private fun saveVideoToGallery(file: File): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/DualCamera")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            val out = resolver.openOutputStream(uri)
            if (out == null) {
                resolver.delete(uri, null, null)
                return null
            }
            out.use { o -> file.inputStream().use { it.copyTo(o) } }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            null
        }
    }

    private fun updateStepUi() {
        val cam = str(if (step == 1) R.string.step_front else R.string.step_back)
        stepLabel.text = when {
            isRecording -> str(R.string.step_recording)
            videoMode -> str(R.string.step_video, step, cam)
            else -> str(R.string.step_photo, step, cam)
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
        backBitmap = null
        fitKey = ""
        step = 1
        stickerLayer.removeAllViews()
        selectFilter(0)
        resultScreen.visibility = View.GONE
        cameraScreen.visibility = View.VISIBLE
        updateStepUi()
        shutter.isEnabled = true
        updateOrientationLock()
        startCamera(true)
    }

    // ------------------------------------------------------------- Resultado

    private fun showResult(front: Bitmap?, back: Bitmap) {
        frontImage.setImageBitmap(front)
        backImage.setImageBitmap(back)
        backBitmap = back
        fitKey = ""
        cameraProvider?.unbindAll()
        cameraScreen.visibility = View.GONE
        resultScreen.visibility = View.VISIBLE
        shutter.isEnabled = true
        updateOrientationLock()
        compositionHolder.post { fitComposition() }
    }

    /**
     * Ajusta la composición al formato de la foto principal (vertical u horizontal),
     * para que la foto guardada tenga exactamente ese formato.
     */
    private fun fitComposition() {
        val back = backBitmap ?: return
        val hw = compositionHolder.width
        val hh = compositionHolder.height
        if (hw == 0 || hh == 0) return
        val key = hw.toString() + "x" + hh + "x" + back.width + "x" + back.height
        if (key == fitKey) return
        fitKey = key
        val s = minOf(hw.toFloat() / back.width, hh.toFloat() / back.height)
        val cw = (back.width * s).toInt().coerceAtLeast(1)
        val ch = (back.height * s).toInt().coerceAtLeast(1)
        composition.layoutParams = FrameLayout.LayoutParams(cw, ch, Gravity.CENTER)
        val front = frontBitmap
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
        frontImage.rotation = 0f
        sizeSeek.progress = 60 // escala 1,0
        rotateSeek.progress = 180 // giro 0°
        // El tamaño y el giro se aplican desde el centro del selfie
        frontImage.pivotX = pipW / 2f
        frontImage.pivotY = lp.height / 2f
    }

    /** Evita que el selfie (con su tamaño y giro) se salga de la foto. */
    private fun clampPip() {
        val v = frontImage
        val w = composition.width.toFloat()
        val h = composition.height.toFloat()
        if (w == 0f || h == 0f || v.width == 0 || v.height == 0) return
        val rad = Math.toRadians(v.rotation.toDouble())
        val c = abs(cos(rad)).toFloat()
        val sn = abs(sin(rad)).toFloat()
        val sw = v.width * v.scaleX
        val sh = v.height * v.scaleY
        val halfW = (sw * c + sh * sn) / 2f
        val halfH = (sw * sn + sh * c) / 2f
        val baseX = v.left + v.width / 2f
        val baseY = v.top + v.height / 2f
        var cx = baseX + v.translationX
        var cy = baseY + v.translationY
        cx = if (halfW * 2f >= w) w / 2f else cx.coerceIn(halfW, w - halfW)
        cy = if (halfH * 2f >= h) h / 2f else cy.coerceIn(halfH, h - halfH)
        v.translationX = cx - baseX
        v.translationY = cy - baseY
    }

    private fun syncSeek() {
        sizeSeek.progress = (frontImage.scaleX * 100f - 40f).toInt().coerceIn(0, 220)
        var r = frontImage.rotation % 360f
        if (r > 180f) r -= 360f
        if (r < -180f) r += 360f
        rotateSeek.progress = (r + 180f).toInt().coerceIn(0, 360)
    }

    private fun buildRows() {
        filters.forEachIndexed { index, f ->
            val b = Button(this, null, android.R.attr.borderlessButtonStyle)
            b.text = str(f.nameRes)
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
        tv.setOnTouchListener(DragScaleTouch(tv, stickerLayer, 0.4f, 6f, false, null))
        stickerLayer.addView(tv)
    }

    private fun addEars(res: Int) {
        val iv = ImageView(this)
        iv.setImageResource(res)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        iv.alpha = 1f
        iv.layoutParams = FrameLayout.LayoutParams(dp(170), dp(110), Gravity.CENTER)
        iv.setOnTouchListener(DragScaleTouch(iv, stickerLayer, 0.4f, 6f, false, null))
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
        private val rotatable: Boolean,
        private val onChanged: (() -> Unit)?
    ) : View.OnTouchListener {
        private var lastX = 0f
        private var lastY = 0f
        private var startDist = 0f
        private var startScale = 1f
        private var lastAngle = 0f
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

        private fun angle(e: MotionEvent): Float =
            Math.toDegrees(
                atan2(
                    (e.getRawY(1) - e.getRawY(0)).toDouble(),
                    (e.getRawX(1) - e.getRawX(0)).toDouble()
                )
            ).toFloat()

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
                        lastAngle = angle(e)
                        wasMulti = true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (e.pointerCount >= 2) {
                        if (startDist > 0f) {
                            val s = (startScale * dist(e) / startDist).coerceIn(minScale, maxScale)
                            target.scaleX = s
                            target.scaleY = s
                        }
                        if (rotatable) {
                            val a = angle(e)
                            var d = a - lastAngle
                            if (d > 180f) d -= 360f
                            if (d < -180f) d += 360f
                            target.rotation = target.rotation + d
                            lastAngle = a
                        }
                        onChanged?.invoke()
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
                    toast(str(R.string.toast_photo_saved))
                    galleryThumb.setImageBitmap(Bitmap.createScaledBitmap(bmp, 160, (160f * h / w).toInt(), true))
                } else {
                    toast(str(R.string.toast_photo_save_fail))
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
        updateOrientationLock()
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
        updateOrientationLock()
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
            toast(str(R.string.toast_no_app))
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

    // ---------------------------------------------------------------- Idioma

    private fun loadLang() {
        val saved = getSharedPreferences("dual_camera", MODE_PRIVATE).getString("lang", null)
        lang = saved ?: if (Locale.getDefault().language == "es") "es" else "en"
        rebuildLangContext()
    }

    private fun rebuildLangContext() {
        val cfg = Configuration(resources.configuration)
        cfg.setLocale(Locale(lang))
        langCtx = createConfigurationContext(cfg)
    }

    private fun str(id: Int, vararg args: Any): String = langCtx.getString(id, *args)

    private fun showLangMenu() {
        val popup = PopupMenu(this, langBtn)
        popup.menu.add(0, 1, 0, "🇪🇸  Español")
        popup.menu.add(0, 2, 1, "🇬🇧  English")
        popup.setOnMenuItemClickListener { item ->
            setLanguage(if (item.itemId == 1) "es" else "en")
            true
        }
        popup.show()
    }

    private fun setLanguage(newLang: String) {
        if (newLang == lang) return
        lang = newLang
        getSharedPreferences("dual_camera", MODE_PRIVATE).edit().putString("lang", newLang).apply()
        rebuildLangContext()
        applyLanguage()
    }

    /** Pone todos los textos de la pantalla en el idioma elegido. */
    private fun applyLanguage() {
        langBtn.text = if (lang == "es") "🇪🇸 ▾" else "🇬🇧 ▾"
        restartBtn.text = str(R.string.btn_repeat_x)
        modePhoto.text = str(R.string.mode_photo)
        modeVideo.text = str(R.string.mode_video)
        retakeBtn.text = str(R.string.btn_retake)
        sizeLabel.text = str(R.string.label_size)
        rotLabel.text = str(R.string.label_rotate)
        filtersLabel.text = str(R.string.label_filters)
        accLabel.text = str(R.string.label_accessories)
        clearBtn.text = str(R.string.btn_clear_acc)
        saveBtn.text = str(R.string.btn_save)
        galleryTitle.text = str(R.string.gallery_title)
        galleryEmpty.text = str(R.string.gallery_empty)
        galleryThumb.contentDescription = str(R.string.desc_gallery)
        filterButtons.forEachIndexed { i, b -> b.text = str(filters[i].nameRes) }
        updateStepUi()
    }

    // ------------------------------------------------------------ Orientación

    /**
     * La cámara puede girarse (foto principal en horizontal); el resultado y la galería
     * se muestran siempre en vertical.
     */
    private fun updateOrientationLock() {
        val camera = cameraScreen.visibility == View.VISIBLE && galleryScreen.visibility != View.VISIBLE
        requestedOrientation = if (camera) ActivityInfo.SCREEN_ORIENTATION_SENSOR
        else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int = windowManager.defaultDisplay.rotation

    /** Que la foto y el vídeo salgan con la orientación en la que se sostiene el móvil. */
    private fun updateTargetRotation() {
        val r = displayRotation()
        imageCapture?.setTargetRotation(r)
        videoCapture?.setTargetRotation(r)
    }

    /** En horizontal los controles pasan a una columna a la derecha. */
    private fun applyCameraLayout(landscape: Boolean) {
        val thumbLp = galleryThumb.layoutParams as FrameLayout.LayoutParams
        val modeLp = modeRow.layoutParams as FrameLayout.LayoutParams
        if (landscape) {
            bottomBar.layoutParams = FrameLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END)
            thumbLp.gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
            thumbLp.setMargins(0, 0, 0, dp(16))
            modeLp.gravity = Gravity.BOTTOM or Gravity.END
            modeLp.setMargins(0, 0, dp(142), dp(16))
        } else {
            bottomBar.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(140), Gravity.BOTTOM)
            thumbLp.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            thumbLp.setMargins(dp(32), 0, 0, 0)
            modeLp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            modeLp.setMargins(0, 0, 0, dp(150))
        }
        galleryThumb.layoutParams = thumbLp
        modeRow.layoutParams = modeLp
    }

    companion object {
        // Para no repetir el anuncio de inicio si se recrea la pantalla
        private var appOpenShownInProcess = false
    }
}
