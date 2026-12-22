package com.espinosag.dualcamera

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Size
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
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
import androidx.activity.result.IntentSenderRequest
import androidx.appcompat.app.AlertDialog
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
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.google.common.collect.ImmutableList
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
    private lateinit var saveBtn: TextView
    private lateinit var galleryHint: TextView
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
    private lateinit var galleryTrash: TextView
    private lateinit var galleryTabAll: TextView
    private lateinit var galleryTabPhotos: TextView
    private lateinit var galleryTabVideos: TextView
    private lateinit var retakeBtn: TextView
    private lateinit var videoTexture: TextureView
    private lateinit var catRow: LinearLayout
    private lateinit var topRow: LinearLayout
    private val catButtons = mutableListOf<Button>()

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var step = 1 // 1 = cámara delantera, 2 = cámara trasera
    private var videoMode = false
    private var isRecording = false
    private var frontBitmap: Bitmap? = null
    private var contentW = 0 // tamaño de la foto/vídeo principal (para ajustar la composición)
    private var contentH = 0
    private var fitKey = ""

    // Resultado en vídeo
    private var videoFile: File? = null
    private var isVideoResult = false
    private var player: MediaPlayer? = null
    private var playerSurface: Surface? = null
    private var transformer: Transformer? = null
    private var exporting = false
    private var currentFilter = 0
    private var currentCat = 0

    // Idioma de la app (es / en)
    private var lang = "es"
    private lateinit var langCtx: Context
    private val worker = Executors.newSingleThreadExecutor()
    private val thumbPool = Executors.newFixedThreadPool(3)
    private val filterButtons = mutableListOf<Button>()

    // Anuncios
    private val launchTime = SystemClock.elapsedRealtime()
    private var adsInitialized = false
    private var adsRemoved = false // compra "Quitar anuncios"
    private var priceText: String? = null
    private lateinit var billing: BillingManager
    private lateinit var removeAdsBtn: TextView
    private var appOpenAd: AppOpenAd? = null
    private var bannerView: AdView? = null
    private var bannerLoaded = false

    // Galería
    private class GalleryItem(val uri: Uri, val video: Boolean)

    private var galleryItems: List<GalleryItem> = emptyList()
    private var pendingDelete: GalleryItem? = null
    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false

    // Confirmación del sistema para borrar fotos/vídeos que no creó esta instalación
    private val deleteLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val item = pendingDelete
            pendingDelete = null
            if (item != null && result.resultCode == RESULT_OK) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    afterDelete(item) // el sistema ya lo ha borrado
                } else {
                    deleteItem(item) // Android 10: ya hay permiso, se borra ahora
                }
            }
        }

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

    // Accesorios por categorías: dibujos (orejas, gorros), emojis y textos
    private class Acc(
        val emoji: String? = null,
        val drawable: Int = 0,
        val textRes: Int = 0,
        val text: String? = null
    )

    private class Category(val nameRes: Int, val items: List<Acc>)

    private fun emojis(vararg e: String): List<Acc> = e.map { Acc(emoji = it) }

    private val categories: List<Category> by lazy {
        listOf(
            // Orejas de animales dibujadas como imagen (colores sólidos, sin transparencias)
            Category(
                R.string.cat_ears,
                listOf(
                    R.drawable.ear_cat,
                    R.drawable.ear_fox,
                    R.drawable.ear_dog,
                    R.drawable.ear_bunny,
                    R.drawable.ear_bear,
                    R.drawable.ear_mouse,
                    R.drawable.ear_panda
                ).map { Acc(drawable = it) }
            ),
            Category(
                R.string.cat_hats,
                emojis("🎩", "👑", "🧢", "🤠", "🎓", "👒", "👲")
            ),
            Category(
                R.string.cat_xmas,
                listOf(
                    Acc(drawable = R.drawable.santa_hat),
                    Acc(drawable = R.drawable.reindeer_antlers),
                    Acc(textRes = R.string.sticker_merry_xmas)
                ) + emojis("🎅", "🤶", "🎄", "⛄", "🦌", "🎁", "🔔", "❄️", "🧦", "🕯️", "🌟", "🍪")
            ),
            Category(
                R.string.cat_newyear,
                listOf(
                    Acc(drawable = R.drawable.party_hat),
                    Acc(text = "2027"),
                    Acc(textRes = R.string.sticker_happy_ny)
                ) + emojis("🎆", "🎇", "🥂", "🍾", "🎉", "🎊", "🍇", "🧨", "✨", "🎈", "🕛")
            ),
            Category(
                R.string.cat_faces,
                emojis(
                    "😀", "😂", "😍", "😎", "🥳", "😜", "🤩", "😘", "😇", "🤪", "🥰",
                    "😴", "🤓", "😱", "🤯", "🤡", "👻", "😈", "🤗", "😏", "🙄", "😭",
                    "🕶️", "🎀", "⭐"
                )
            )
        )
    }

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
        removeAdsBtn = findViewById(R.id.removeAdsBtn)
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
        galleryHint = findViewById(R.id.galleryHint)
        galleryTrash = findViewById(R.id.galleryTrash)
        galleryTabAll = findViewById(R.id.galleryTabAll)
        galleryTabPhotos = findViewById(R.id.galleryTabPhotos)
        galleryTabVideos = findViewById(R.id.galleryTabVideos)
        videoTexture = findViewById(R.id.videoTexture)
        catRow = findViewById(R.id.catRow)
        topRow = findViewById(R.id.topRow)
        loadLang()

        shutter.setOnClickListener { if (videoMode && step == 2) toggleRecording() else takePhoto() }
        restartBtn.setOnClickListener { restart() }
        galleryThumb.setOnClickListener { openGallery() }
        modePhoto.setOnClickListener { setMode(false) }
        modeVideo.setOnClickListener { setMode(true) }
        findViewById<View>(R.id.closeBtn).setOnClickListener { restart() }
        retakeBtn.setOnClickListener { restart() }
        langBtn.setOnClickListener { showAdsMenu() }
        findViewById<View>(R.id.galleryBack).setOnClickListener { closeGallery() }
        galleryTrash.setOnClickListener { confirmDeleteSelected() }
        galleryTabAll.setOnClickListener { setFilter(0) }
        galleryTabPhotos.setOnClickListener { setFilter(1) }
        galleryTabVideos.setOnClickListener { setFilter(2) }
        saveBtn.setOnClickListener { saveResult() }
        galleryGrid.setOnItemLongClickListener { _, _, position, _ ->
            visibleItems().getOrNull(position)?.let { if (selecting) toggleSelected(it) else enterSelection(it) }
            true
        }
        galleryGrid.setOnItemClickListener { _, _, position, _ ->
            visibleItems().getOrNull(position)?.let { if (selecting) toggleSelected(it) else openItem(it) }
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
                    galleryScreen.visibility == View.VISIBLE -> if (selecting) exitSelection() else closeGallery()
                    resultScreen.visibility == View.VISIBLE -> restart()
                    else -> finish()
                }
            }
        })

        videoTexture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                if (isVideoResult) startPlayer()
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }

        buildRows()
        applyLanguage()
        updateModeUi()
        updateStepUi()
        loadLastThumbnail()
        cleanTempFiles()
        applyCameraLayout(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        updateOrientationLock()

        if (hasCameraPermission()) {
            startCamera(true)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }

        adsRemoved = getSharedPreferences("dual_camera", MODE_PRIVATE).getBoolean("ads_removed", false)
        billing = BillingManager(this, object : BillingManager.Listener {
            override fun onAdsRemovedChanged(removed: Boolean) {
                setAdsRemoved(removed)
            }

            override fun onPriceLoaded(price: String) {
                priceText = price
                updateRemoveAdsBtn()
            }

            override fun onPurchaseFinished(success: Boolean, cancelled: Boolean) {
                if (success) toast(str(R.string.toast_ads_removed))
                else if (!cancelled) toast(str(R.string.toast_purchase_fail))
            }
        })
        removeAdsBtn.setOnClickListener {
            if (!billing.purchase(this)) toast(str(R.string.toast_billing_unavailable))
        }
        updateRemoveAdsBtn()
        if (!adsRemoved) setupConsentAndAds()
    }

    override fun onResume() {
        super.onResume()
        if (isVideoResult) {
            try {
                player?.start()
            } catch (e: Exception) {
                // no pasa nada
            }
        }
        bannerView?.resume()
        maybeShowAppOpen()
        billing.connect() // comprueba la compra y el precio
    }

    override fun onPause() {
        try {
            player?.pause()
        } catch (e: Exception) {
            // no pasa nada
        }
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
        transformer?.cancel()
        billing.end()
        releasePlayer()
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
                if (videoMode && !front) {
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
        updateStepUi()
        showVideoResult(file)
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
        val cam = str(
            when {
                step == 1 -> R.string.step_front
                videoMode -> R.string.step_back_video
                else -> R.string.step_back
            }
        )
        stepLabel.text = when {
            isRecording -> str(R.string.step_recording)
            else -> str(R.string.step_photo, step, cam)
        }
        restartBtn.visibility = if (step == 2 && !isRecording) View.VISIBLE else View.GONE
        modeRow.visibility = if (step == 1 && !isRecording) View.VISIBLE else View.GONE
        shutter.setBackgroundResource(
            when {
                isRecording -> R.drawable.shutter_rec_bg
                videoMode && step == 2 -> R.drawable.shutter_video_bg
                else -> R.drawable.shutter_bg
            }
        )
    }

    private fun restart() {
        stopExport()
        releasePlayer()
        videoFile?.delete()
        videoFile = null
        isVideoResult = false
        videoTexture.visibility = View.GONE
        backImage.visibility = View.VISIBLE
        frontBitmap = null
        contentW = 0
        contentH = 0
        fitKey = ""
        step = 1
        wiggleAnimators.forEach { it.cancel() }
        wiggleAnimators.clear()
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
        backImage.visibility = View.VISIBLE
        videoTexture.visibility = View.GONE
        isVideoResult = false
        contentW = back.width
        contentH = back.height
        fitKey = ""
        cameraProvider?.unbindAll()
        cameraScreen.visibility = View.GONE
        resultScreen.visibility = View.VISIBLE
        shutter.isEnabled = true
        updateOrientationLock()
        loadInterstitial()
        compositionHolder.post { fitComposition() }
    }

    /**
     * Ajusta la composición al formato de la foto principal (vertical u horizontal),
     * para que la foto guardada tenga exactamente ese formato.
     */
    private fun fitComposition() {
        if (contentW == 0 || contentH == 0) return
        val hw = compositionHolder.width
        val hh = compositionHolder.height
        if (hw == 0 || hh == 0) return
        val key = hw.toString() + "x" + hh + "x" + contentW + "x" + contentH
        if (key == fitKey) return
        fitKey = key
        val s = minOf(hw.toFloat() / contentW, hh.toFloat() / contentH)
        val cw = (contentW * s).toInt().coerceAtLeast(1)
        val ch = (contentH * s).toInt().coerceAtLeast(1)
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

        categories.forEachIndexed { index, c ->
            val b = Button(this, null, android.R.attr.borderlessButtonStyle)
            b.text = str(c.nameRes)
            b.isAllCaps = false
            b.textSize = 13f
            b.minHeight = dp(34)
            b.minimumHeight = dp(34)
            b.setPadding(dp(12), 0, dp(12), 0)
            b.setTextColor(Color.WHITE)
            b.setOnClickListener { selectCategory(index) }
            catRow.addView(b)
            catButtons.add(b)
        }
        selectCategory(0)
    }

    private fun selectCategory(index: Int) {
        currentCat = index
        catButtons.forEachIndexed { i, b ->
            b.setBackgroundColor(if (i == index) 0x55FFFFFF else Color.TRANSPARENT)
        }
        hatRow.removeAllViews()
        categories[index].items.forEach { hatRow.addView(makeAccButton(it)) }
    }

    private fun makeAccButton(acc: Acc): View {
        val emoji = acc.emoji
        if (acc.drawable != 0) {
            val b = ImageButton(this, null, android.R.attr.borderlessButtonStyle)
            b.setImageResource(acc.drawable)
            b.scaleType = ImageView.ScaleType.FIT_CENTER
            b.setPadding(dp(6), dp(6), dp(6), dp(6))
            b.layoutParams = LinearLayout.LayoutParams(dp(84), dp(56))
            b.setOnClickListener { addEars(acc.drawable) }
            return b
        }
        val b = Button(this, null, android.R.attr.borderlessButtonStyle)
        if (emoji != null) {
            b.text = emoji
            b.textSize = 26f
            b.setOnClickListener { addSticker(emoji) }
        } else {
            b.text = acc.text ?: str(acc.textRes)
            b.textSize = 14f
            b.isAllCaps = false
            b.setTextColor(Color.parseColor("#FFD54F"))
            b.setOnClickListener { addTextSticker(acc.text ?: str(acc.textRes)) }
        }
        return b
    }

    /** Texto suelto (por ejemplo "2027") como accesorio. */
    private fun addTextSticker(text: String, tag: String? = null) {
        val tv = TextView(this)
        tv.text = text
        tv.tag = tag ?: when {
            text == "2027" || text == str(R.string.sticker_happy_ny) -> "ny_text"
            text == str(R.string.sticker_merry_xmas) -> "xmas_text"
            else -> "text_anim"
        }
        tv.textSize = 30f
        tv.typeface = Typeface.DEFAULT_BOLD
        tv.setTextColor(Color.parseColor("#FFD54F"))
        tv.setShadowLayer(8f, 0f, 3f, Color.BLACK)
        tv.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        tv.setOnTouchListener(DragScaleTouch(tv, stickerLayer, 0.4f, 6f, false, null))
        stickerLayer.addView(tv)
        maybeWiggle(tv)
    }

    private fun selectFilter(index: Int) {
        currentFilter = index
        val matrix = filters[index].matrix
        val f = if (matrix == null) null else ColorMatrixColorFilter(matrix)
        frontImage.colorFilter = f
        backImage.colorFilter = f
        videoTexture.setLayerPaint(if (f == null) null else Paint().apply { colorFilter = f })
        filterButtons.forEachIndexed { i, b ->
            b.setBackgroundColor(if (i == index) 0x55FFFFFF else Color.TRANSPARENT)
        }
    }

    private fun addSticker(emoji: String) {
        val tv = TextView(this)
        tv.text = emoji
        tv.tag = if (emoji in animatedHatEmojis) "hat_anim" else null
        tv.textSize = 64f
        tv.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        tv.setOnTouchListener(DragScaleTouch(tv, stickerLayer, 0.4f, 6f, false, null))
        stickerLayer.addView(tv)
        maybeWiggle(tv)
    }

    private fun addEars(res: Int) {
        val iv = ImageView(this)
        iv.setImageResource(res)
        iv.tag = when (res) {
            R.drawable.santa_hat -> "santa_hat"
            R.drawable.party_hat -> "party_hat"
            R.drawable.reindeer_antlers -> "reindeer_antlers"
            else -> null
        }
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        iv.alpha = 1f
        iv.layoutParams = FrameLayout.LayoutParams(dp(170), dp(110), Gravity.CENTER)
        iv.setOnTouchListener(DragScaleTouch(iv, stickerLayer, 0.4f, 6f, false, null))
        stickerLayer.addView(iv)
        maybeWiggle(iv)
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
        if (isVideoResult) {
            saveVideoResult()
            return
        }
        val w = composition.width
        val h = composition.height
        if (w == 0 || h == 0) return
        val scale = 2f
        val bmp = Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        composition.draw(canvas)

        setSaveEnabled(false)
        worker.execute {
            val uri = saveToGallery(bmp)
            runOnUiThread {
                setSaveEnabled(true)
                if (uri != null) {
                    toast(str(R.string.toast_photo_saved))
                    galleryThumb.setImageBitmap(Bitmap.createScaledBitmap(bmp, 160, (160f * h / w).toInt(), true))
                    showInterstitialAfterSave()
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
        exitSelection()
        updateTabs()
        galleryScreen.visibility = View.VISIBLE
        updateOrientationLock()
        worker.execute {
            val items = queryGallery()
            runOnUiThread {
                galleryItems = items
                refreshGrid()
            }
        }
        loadBanner()
    }

    // --------------- Selección múltiple y filtros de la galería
    private var galleryFilter = 0 // 0 = todo, 1 = fotos, 2 = vídeos
    private var selecting = false
    private val selected = LinkedHashSet<Uri>()

    private val bulkDeleteLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            exitSelection()
            reloadGallery()
        }

    private fun visibleItems(): List<GalleryItem> = when (galleryFilter) {
        1 -> galleryItems.filter { !it.video }
        2 -> galleryItems.filter { it.video }
        else -> galleryItems
    }

    private fun refreshGrid() {
        val items = visibleItems()
        galleryGrid.adapter = GalleryAdapter(items)
        galleryEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        updateGalleryHeader()
    }

    private fun setFilter(f: Int) {
        galleryFilter = f
        exitSelection()
        updateTabs()
        refreshGrid()
    }

    private fun updateTabs() {
        listOf(galleryTabAll, galleryTabPhotos, galleryTabVideos).forEachIndexed { i, tv ->
            val on = i == galleryFilter
            tv.setTextColor(if (on) Color.WHITE else Color.parseColor("#888888"))
            tv.setBackgroundColor(if (on) 0x33FFFFFF else Color.TRANSPARENT)
        }
    }

    private fun enterSelection(item: GalleryItem) {
        selecting = true
        selected.clear()
        selected.add(item.uri)
        updateGalleryHeader()
        galleryGrid.invalidateViews()
    }

    private fun exitSelection() {
        selecting = false
        selected.clear()
        updateGalleryHeader()
        galleryGrid.invalidateViews()
    }

    private fun toggleSelected(item: GalleryItem) {
        if (!selected.remove(item.uri)) selected.add(item.uri)
        if (selected.isEmpty()) exitSelection() else {
            updateGalleryHeader()
            galleryGrid.invalidateViews()
        }
    }

    private fun updateGalleryHeader() {
        galleryTrash.visibility = if (selecting) View.VISIBLE else View.GONE
        galleryTitle.text = if (selecting) str(R.string.gallery_selected, selected.size) else str(R.string.gallery_title)
        galleryHint.visibility = if (selecting) View.GONE else View.VISIBLE
    }

    private fun confirmDeleteSelected() {
        val items = galleryItems.filter { selected.contains(it.uri) }
        if (items.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle(str(R.string.delete_title))
            .setMessage(str(R.string.delete_msg_many, items.size))
            .setPositiveButton(str(R.string.btn_delete)) { _, _ -> deleteMany(items) }
            .setNegativeButton(str(R.string.btn_cancel), null)
            .show()
    }

    private fun deleteMany(items: List<GalleryItem>) {
        worker.execute {
            val denied = mutableListOf<Uri>()
            var done = 0
            for (item in items) {
                try {
                    if (contentResolver.delete(item.uri, null, null) > 0) done++
                } catch (e: SecurityException) {
                    denied.add(item.uri)
                } catch (e: Exception) {
                    // se ignora este elemento
                }
            }
            runOnUiThread {
                if (denied.isEmpty()) {
                    exitSelection()
                    reloadGallery()
                    toast(str(R.string.toast_deleted))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    try {
                        val sender = MediaStore.createDeleteRequest(contentResolver, denied).intentSender
                        bulkDeleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    } catch (e: Exception) {
                        toast(str(R.string.toast_delete_fail))
                        reloadGallery()
                    }
                } else {
                    toast(str(R.string.toast_delete_fail))
                    reloadGallery()
                }
            }
        }
    }

    private fun reloadGallery() {
        worker.execute {
            val items = queryGallery()
            runOnUiThread {
                galleryItems = items
                refreshGrid()
                if (items.isEmpty()) galleryThumb.setImageDrawable(null) else loadLastThumbnail()
            }
        }
    }

    private fun closeGallery() {
        galleryScreen.visibility = View.GONE
        updateOrientationLock()
        loadLastThumbnail()
    }

    private fun confirmDelete(item: GalleryItem) {
        AlertDialog.Builder(this)
            .setTitle(str(R.string.delete_title))
            .setMessage(str(if (item.video) R.string.delete_msg_video else R.string.delete_msg_photo))
            .setPositiveButton(str(R.string.btn_delete)) { _, _ -> deleteItem(item) }
            .setNegativeButton(str(R.string.btn_cancel), null)
            .show()
    }

    private fun deleteItem(item: GalleryItem) {
        try {
            val rows = contentResolver.delete(item.uri, null, null)
            if (rows > 0) afterDelete(item) else toast(str(R.string.toast_delete_fail))
        } catch (e: SecurityException) {
            // No es un archivo de esta instalación: se pide permiso al usuario
            try {
                val sender: IntentSender? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    MediaStore.createDeleteRequest(contentResolver, listOf(item.uri)).intentSender
                } else {
                    (e as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender
                }
                if (sender != null) {
                    pendingDelete = item
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } else {
                    toast(str(R.string.toast_delete_fail))
                }
            } catch (e2: Exception) {
                toast(str(R.string.toast_delete_fail))
            }
        } catch (e: Exception) {
            toast(str(R.string.toast_delete_fail))
        }
    }

    private fun afterDelete(item: GalleryItem) {
        val pos = galleryGrid.firstVisiblePosition
        galleryItems = galleryItems.filter { it.uri != item.uri }
        refreshGrid()
        galleryGrid.setSelection(pos)
        toast(str(R.string.toast_deleted))
        if (galleryItems.isEmpty()) galleryThumb.setImageDrawable(null) else loadLastThumbnail()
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
            val sel = selecting && selected.contains(item.uri)
            img.alpha = if (sel) 0.45f else 1f
            val check = cell.findViewWithTag<TextView>("check") ?: TextView(this@MainActivity).also {
                it.tag = "check"
                it.text = "✓"
                it.gravity = Gravity.CENTER
                it.textSize = 14f
                it.setTextColor(Color.WHITE)
                it.setBackgroundColor(0xFF4CAF50.toInt())
                it.layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END)
                    .apply { setMargins(0, dp(6), dp(6), 0) }
                cell.addView(it)
            }
            check.visibility = if (sel) View.VISIBLE else View.GONE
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
        if (adsInitialized || adsRemoved) return
        adsInitialized = true
        MobileAds.initialize(this) {}
        loadAppOpen()
        loadInterstitial()
        if (galleryScreen.visibility == View.VISIBLE) loadBanner()
    }

    /** Anuncio a pantalla completa que sale justo después de guardar. */
    private fun loadInterstitial() {
        if (!adsInitialized || adsRemoved || interstitial != null || interstitialLoading) return
        interstitialLoading = true
        InterstitialAd.load(
            this,
            AdsConfig.interstitialUnit,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    interstitialLoading = false
                }
            }
        )
    }

    private fun showInterstitialAfterSave() {
        if (adsRemoved) return
        val ad = interstitial
        if (ad == null) {
            loadInterstitial()
            return
        }
        if (isFinishing) return
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                loadInterstitial()
            }
        }
        ad.show(this)
    }

    private fun loadAppOpen() {
        if (appOpenShownInProcess || adsRemoved) return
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
        if (appOpenShownInProcess || isFinishing || adsRemoved) return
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
        if (!adsInitialized || bannerLoaded || adsRemoved) return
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

    /** Guarda si el usuario ha comprado "Quitar anuncios" y apaga o reactiva los anuncios. */
    private fun setAdsRemoved(removed: Boolean) {
        if (removed != adsRemoved) {
            adsRemoved = removed
            getSharedPreferences("dual_camera", MODE_PRIVATE).edit().putBoolean("ads_removed", removed).apply()
            if (removed) {
                interstitial = null
                appOpenAd = null
                bannerView?.destroy()
                bannerView = null
                bannerLoaded = false
                bannerContainer.removeAllViews()
            } else if (!adsInitialized) {
                setupConsentAndAds()
            }
        }
        updateRemoveAdsBtn()
    }

    private fun updateRemoveAdsBtn() {
        removeAdsBtn.visibility = View.GONE
        langBtn.visibility = if (adsRemoved) View.GONE else View.VISIBLE
    }

    private fun setSaveEnabled(enabled: Boolean) {
        saveBtn.isEnabled = enabled
        saveBtn.alpha = if (enabled) 1f else 0.5f
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------- Vídeo con el selfie encima

    /** Muestra el vídeo grabado con el selfie encima, igual que en las fotos. */
    private fun showVideoResult(file: File) {
        var w = 720
        var h = 1280
        try {
            val r = MediaMetadataRetriever()
            r.setDataSource(file.absolutePath)
            val vw = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val vh = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            r.release()
            if (vw > 0 && vh > 0) {
                if (rot == 90 || rot == 270) {
                    w = vh
                    h = vw
                } else {
                    w = vw
                    h = vh
                }
            }
        } catch (e: Exception) {
            // se usa un tamaño por defecto
        }
        videoFile = file
        isVideoResult = true
        contentW = w
        contentH = h
        fitKey = ""
        frontImage.setImageBitmap(frontBitmap)
        backImage.visibility = View.GONE
        videoTexture.visibility = View.VISIBLE
        cameraProvider?.unbindAll()
        cameraScreen.visibility = View.GONE
        resultScreen.visibility = View.VISIBLE
        shutter.isEnabled = true
        updateOrientationLock()
        loadInterstitial()
        compositionHolder.post { fitComposition() }
        if (videoTexture.isAvailable) startPlayer()
    }

    private fun startPlayer() {
        val f = videoFile ?: return
        val st = videoTexture.surfaceTexture ?: return
        releasePlayer()
        try {
            val surface = Surface(st)
            playerSurface = surface
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setSurface(surface)
            mp.isLooping = true
            mp.setOnPreparedListener { it.start() }
            mp.prepareAsync()
            player = mp
        } catch (e: Exception) {
            // sin vista previa; se podrá guardar igualmente
        }
    }

    private fun releasePlayer() {
        try {
            player?.release()
        } catch (e: Exception) {
            // nada
        }
        player = null
        try {
            playerSurface?.release()
        } catch (e: Exception) {
            // nada
        }
        playerSurface = null
    }

    private val animatedTags = setOf("xmas_text", "ny_text", "santa_hat", "party_hat", "reindeer_antlers", "hat_anim", "text_anim")
    private val animatedHatEmojis = setOf("🎩", "👑", "🧢", "🤠", "🎓", "👒", "👲")
    private val wiggleAnimators = mutableListOf<android.animation.ValueAnimator>()

    /** Ángulo de balanceo; el mismo valor se usa en la vista previa y en el vídeo guardado. */
    private fun wiggleAngle(tag: String?): Float = when (tag) {
        "santa_hat", "party_hat", "hat_anim" -> 6f
        "reindeer_antlers" -> 4f
        else -> 2f
    }

    private fun maybeWiggle(v: View) {
        val tag = v.tag as? String ?: return
        if (tag in animatedTags) startWiggle(v, wiggleAngle(tag))
    }

    private fun startWiggle(v: View, maxAngle: Float) {
        val a = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800L
            repeatCount = android.animation.ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                v.rotation = kotlin.math.sin(t * 2.0 * Math.PI).toFloat() * maxAngle
            }
        }
        wiggleAnimators.add(a)
        a.start()
    }

    /** Dibuja el selfie y los accesorios estáticos (sin el vídeo ni los animados) en una imagen transparente. */
    private fun buildOverlayBitmap(outW: Int, outH: Int): Bitmap? {
        val w = composition.width
        val h = composition.height
        if (w == 0 || h == 0 || outW <= 0 || outH <= 0) return null
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(outW.toFloat() / w, outH.toFloat() / h)
        val oldBg = composition.background
        val oldVis = videoTexture.visibility
        val hiddenViews = mutableListOf<Pair<View, Int>>()
        for (i in 0 until stickerLayer.childCount) {
            val child = stickerLayer.getChildAt(i)
            val tag = child.tag as? String
            if (tag != null && tag in animatedTags) {
                hiddenViews.add(child to child.visibility)
                child.visibility = View.INVISIBLE
            }
        }
        composition.background = null
        videoTexture.visibility = View.INVISIBLE
        composition.draw(canvas)
        videoTexture.visibility = oldVis
        composition.background = oldBg
        for ((child, vis) in hiddenViews) {
            child.visibility = vis
        }
        return bmp
    }

    /** Filtro de color (matriz 4x5 de Android) como matriz 4x4 para el vídeo; el desplazamiento va en la columna alfa. */
    private fun toRgbMatrix(cm: ColorMatrix): FloatArray {
        val a = cm.array
        val m = FloatArray(16)
        for (r in 0..3) for (c in 0..3) m[c * 4 + r] = a[r * 5 + c]
        for (r in 0..3) m[12 + r] += a[r * 5 + 4] / 255f
        return m
    }

    private class StaticRgbMatrix(private val m: FloatArray) : RgbMatrix {
        override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = m
    }

    private fun saveVideoResult() {
        val src = videoFile ?: return
        if (exporting) return
        val overlay = buildOverlayBitmap(contentW, contentH) ?: return
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = File(cacheDir, "exports")
        dir.mkdirs()
        val out = File(dir, "DualCamera_" + stamp + ".mp4")

        val videoEffects = ArrayList<Effect>()
        val matrix = filters[currentFilter].matrix
        if (matrix != null) videoEffects.add(StaticRgbMatrix(toRgbMatrix(matrix)))
        videoEffects.add(
            OverlayEffect(
                ImmutableList.of<TextureOverlay>(AnimatedFestiveOverlay(overlay, collectAnimatedOverlayItems(overlay.width, overlay.height)))
            )
        )
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(src)))
            .setEffects(Effects(emptyList<AudioProcessor>(), videoEffects))
            .build()

        exporting = true
        setSaveEnabled(false)
        saveBtn.text = str(R.string.btn_processing)
        toast(str(R.string.toast_processing))
        try {
            val t = Transformer.Builder(this)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finishExport(out, null)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        finishExport(out, exportException.errorCode)
                    }
                })
                .build()
            transformer = t
            t.start(edited, out.absolutePath)
        } catch (e: Exception) {
            finishExport(out, -1)
        }
    }

    private fun finishExport(out: File, errorCode: Int?) {
        transformer = null
        if (errorCode != null) {
            out.delete()
            exporting = false
            setSaveEnabled(true)
            saveBtn.text = str(R.string.btn_save)
            toast(str(R.string.toast_export_fail, errorCode))
            return
        }
        worker.execute {
            val uri = saveVideoToGallery(out)
            out.delete()
            runOnUiThread {
                exporting = false
                setSaveEnabled(true)
                saveBtn.text = str(R.string.btn_save)
                if (uri != null) {
                    toast(str(R.string.toast_video_saved))
                    loadLastThumbnail()
                    showInterstitialAfterSave()
                } else {
                    toast(str(R.string.toast_video_copy_fail))
                }
            }
        }
    }

    private fun stopExport() {
        transformer?.cancel()
        transformer = null
        if (exporting) {
            exporting = false
            setSaveEnabled(true)
            saveBtn.text = str(R.string.btn_save)
        }
    }

    /** Borra vídeos temporales que hayan quedado de otras sesiones. */
    private fun cleanTempFiles() {
        worker.execute {
            for (name in listOf("videos", "exports")) {
                File(cacheDir, name).listFiles()?.forEach { it.delete() }
            }
        }
    }

    // ---------------------------------------------------------------- Idioma

    private fun loadLang() {
        lang = if (Locale.getDefault().language == "es") "es" else "en"
        rebuildLangContext()
    }

    private fun rebuildLangContext() {
        val cfg = Configuration(resources.configuration)
        cfg.setLocale(Locale(lang))
        langCtx = createConfigurationContext(cfg)
    }

    private fun str(id: Int, vararg args: Any): String = langCtx.getString(id, *args)

    private fun showAdsMenu() {
        if (adsRemoved) return
        val popup = PopupMenu(this, langBtn)
        val price = priceText
        popup.menu.add(0, 1, 0, str(R.string.btn_remove_ads) + (if (price != null) " · " + price else ""))
        popup.setOnMenuItemClickListener {
            if (!billing.purchase(this)) toast(str(R.string.toast_billing_unavailable))
            true
        }
        popup.show()
    }

    /** Pone todos los textos de la pantalla en el idioma elegido. */
    private fun applyLanguage() {
        langBtn.text = "🛒"
        restartBtn.text = str(R.string.btn_repeat_x)
        updateRemoveAdsBtn()
        modePhoto.text = str(R.string.mode_photo)
        modeVideo.text = str(R.string.mode_video)
        retakeBtn.text = str(R.string.btn_retake)
        sizeLabel.text = str(R.string.label_size)
        rotLabel.text = str(R.string.label_rotate)
        filtersLabel.text = str(R.string.label_filters)
        accLabel.text = langCtx.getText(R.string.label_accessories)
        galleryHint.text = str(R.string.gallery_hint)
        galleryTabAll.text = str(R.string.gallery_tab_all)
        galleryTabPhotos.text = str(R.string.gallery_tab_photos)
        galleryTabVideos.text = str(R.string.gallery_tab_videos)
        saveBtn.text = str(R.string.btn_save)
        galleryTitle.text = str(R.string.gallery_title)
        galleryEmpty.text = str(R.string.gallery_empty)
        galleryThumb.contentDescription = str(R.string.desc_gallery)
        filterButtons.forEachIndexed { i, b -> b.text = str(filters[i].nameRes) }
        catButtons.forEachIndexed { i, b -> b.text = str(categories[i].nameRes) }
        selectCategory(currentCat)
        saveBtn.text = str(if (exporting) R.string.btn_processing else R.string.btn_save)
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
        val labelLp = stepLabel.layoutParams as LinearLayout.LayoutParams
        if (landscape) {
            labelLp.width = ViewGroup.LayoutParams.WRAP_CONTENT
            labelLp.weight = 0f
        } else {
            labelLp.width = 0
            labelLp.weight = 1f
        }
        stepLabel.layoutParams = labelLp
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

    private data class AnimatedOverlayItem(
        val bitmap: Bitmap?,
        val x: Float,
        val y: Float,
        val pivotX: Float,
        val pivotY: Float,
        val baseRotation: Float,
        val maxAngleDeg: Float,
        val scaleAmp: Float,
        val periodMs: Long,
        val text: String? = null,
        val textPaint: android.graphics.Paint? = null,
        val textColorCycle: IntArray? = null
    )

    private class AnimatedFestiveOverlay(
        private val baseOverlay: Bitmap,
        private val items: List<AnimatedOverlayItem>
    ) : androidx.media3.effect.BitmapOverlay() {
        private val frameBitmap = Bitmap.createBitmap(
            baseOverlay.width, baseOverlay.height, Bitmap.Config.ARGB_8888
        )
        private val canvas = android.graphics.Canvas(frameBitmap)
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val evaluator = android.animation.ArgbEvaluator()

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val ms = presentationTimeUs / 1000L
            canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            canvas.drawBitmap(baseOverlay, 0f, 0f, null)

            for (item in items) {
                val t = (ms % item.periodMs).toFloat() / item.periodMs
                val wave = kotlin.math.sin(t * 2.0 * Math.PI).toFloat()

                canvas.save()
                canvas.translate(item.pivotX, item.pivotY)
                canvas.rotate(item.baseRotation + wave * item.maxAngleDeg)
                val s = 1f + wave * item.scaleAmp
                canvas.scale(s, s)
                canvas.translate(-item.pivotX, -item.pivotY)

                if (item.textColorCycle != null && item.text != null && item.textPaint != null) {
                    val cIdx = (t * item.textColorCycle.size).toInt() % item.textColorCycle.size
                    val nextIdx = (cIdx + 1) % item.textColorCycle.size
                    val localT = (t * item.textColorCycle.size) - cIdx
                    val color = evaluator.evaluate(
                        localT, item.textColorCycle[cIdx], item.textColorCycle[nextIdx]
                    ) as Int
                    item.textPaint.color = color
                    canvas.drawText(item.text, item.x, item.y, item.textPaint)
                } else if (item.bitmap != null) {
                    canvas.drawBitmap(item.bitmap, item.x, item.y, paint)
                }
                canvas.restore()
            }
            return frameBitmap
        }
    }


    private fun collectAnimatedOverlayItems(outW: Int, outH: Int): List<AnimatedOverlayItem> {
        val list = mutableListOf<AnimatedOverlayItem>()
        val parent = stickerLayer
        val pw = parent.width.coerceAtLeast(1)
        val ph = parent.height.coerceAtLeast(1)
        val sx = outW.toFloat() / pw
        val sy = outH.toFloat() / ph

        for (i in 0 until parent.childCount) {
            val v = parent.getChildAt(i)
            val tag = v.tag as? String ?: continue
            if (tag in animatedTags) {
                val vw = v.width.coerceAtLeast(1)
                val vh = v.height.coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(bmp)
                v.draw(c)
                val targetW = (vw * v.scaleX * sx).toInt().coerceAtLeast(1)
                val targetH = (vh * v.scaleY * sy).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
                val centerX = (v.left + vw / 2f + v.translationX) * sx
                val centerY = (v.top + vh / 2f + v.translationY) * sy
                val x = centerX - scaled.width / 2f
                val y = centerY - scaled.height / 2f
                val maxAngle = wiggleAngle(tag)
                val scaleAmp = 0f // la vista previa solo gira, así coincide con el vídeo
                list.add(
                    AnimatedOverlayItem(
                        bitmap = scaled,
                        x = x,
                        y = y,
                        pivotX = centerX,
                        pivotY = centerY,
                        baseRotation = 0f,
                        maxAngleDeg = maxAngle,
                        scaleAmp = scaleAmp,
                        periodMs = 1800L
                    )
                )
            }
        }
        return list
    }

}
