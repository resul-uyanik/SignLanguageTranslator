package com.example.signlanguagetranslator

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var tvDebug: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvResult: TextView
    private lateinit var btnSpeak: Button
    private lateinit var btnClear: Button
    private lateinit var cameraExecutor: ExecutorService

    private var handLandmarker: HandLandmarker? = null
    private var signModel: SignModel? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val confidenceThreshold = 0.70f
    private val stableFrames = 8
    private val emptyFramesToReset = 10
    private val maxWords = 8

    private val words = mutableListOf<String>()
    private var candidate: String? = null
    private var streak = 0
    private var emptyStreak = 0
    private var lastAccepted: String? = null

    @Volatile private var imageW = 1f
    @Volatile private var imageH = 1f

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else Toast.makeText(this, "Kamera izni gerekli", Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        tvDebug = findViewById(R.id.tvDebug)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        tvResult = findViewById(R.id.tvResult)
        btnSpeak = findViewById(R.id.btnSpeak)
        btnClear = findViewById(R.id.btnClear)
        cameraExecutor = Executors.newSingleThreadExecutor()

        setupModel()
        setupTts()
        setupButtons()
        setupHandLandmarker()

        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        if (granted == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun setupModel() {
        try {
            signModel = SignModel(this)
        } catch (e: Exception) {
            signModel = null
            Toast.makeText(this, "Model yuklenemedi, kural tabanli yontem kullanilacak: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun setupTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("tr", "TR"))
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ttsReady) {
                    Toast.makeText(this, "Turkce ses verisi bulunamadi", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Sesli okuma baslatilamadi", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setupButtons() {
        btnSpeak.setOnClickListener {
            if (words.isEmpty()) {
                Toast.makeText(this, "Okunacak bir cumle yok", Toast.LENGTH_SHORT).show()
            } else {
                speak(words.joinToString(" "), flush = true)
            }
        }
        btnClear.setOnClickListener {
            words.clear()
            lastAccepted = null
            tvSubtitle.text = "Alt yazi burada gorunecek"
            tts?.stop()
        }
    }

    private fun setupHandLandmarker() {
        try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task")
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener { result, _ -> onResults(result) }
                .setErrorListener { e ->
                    runOnUiThread {
                        Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
                .build()

            handLandmarker = HandLandmarker.createFromOptions(this, options)
        } catch (e: Exception) {
            Toast.makeText(this, "Model yuklenemedi: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also { it.setAnalyzer(cameraExecutor) { proxy -> analyze(proxy) } }

            val cameraSelector = when {
                cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                    CameraSelector.DEFAULT_FRONT_CAMERA
                cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                    CameraSelector.DEFAULT_BACK_CAMERA
                else -> {
                    Toast.makeText(this, "Kamera bulunamadi", Toast.LENGTH_LONG).show()
                    return@addListener
                }
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalyzer)
            } catch (e: Exception) {
                Toast.makeText(this, "Kamera acilamadi: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(imageProxy: ImageProxy) {
        val landmarker = handLandmarker
        if (landmarker == null) {
            imageProxy.close()
            return
        }

        val rotation = imageProxy.imageInfo.rotationDegrees
        val bitmap = Bitmap.createBitmap(
            imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888
        )
        imageProxy.use { bitmap.copyPixelsFromBuffer(it.planes[0].buffer) }

        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
        )
        imageW = rotated.width.toFloat()
        imageH = rotated.height.toFloat()

        val mpImage = BitmapImageBuilder(rotated).build()
        landmarker.detectAsync(mpImage, SystemClock.uptimeMillis())
    }

    private fun onResults(result: HandLandmarkerResult) {
        val hands = result.landmarks()
        var label: String? = null
        val debug: String

        if (hands.isEmpty()) {
            debug = "El bulunamadi"
        } else {
            val lm = hands[0]
            val prediction = signModel?.predict(lm, imageW, imageH)

            if (prediction != null && prediction.confidence >= confidenceThreshold) {
                label = prediction.word
                debug = "Model: ${prediction.word} (%${(prediction.confidence * 100).toInt()})"
            } else {
                val states = SignClassifier.fingerStates(lm, imageW, imageH)
                label = SignClassifier.classify(states)
                val modelInfo = if (prediction != null) {
                    "Model guveni dusuk (%${(prediction.confidence * 100).toInt()})"
                } else {
                    "Model yok"
                }
                debug = "$modelInfo | Kural (yedek)\n${states.describe()}"
            }
        }

        runOnUiThread { handleLabel(label, debug) }
    }

    private fun handleLabel(label: String?, debug: String) {
        tvDebug.text = debug

        if (label != null && label == candidate) {
            streak++
        } else {
            candidate = label
            streak = if (label != null) 1 else 0
        }

        if (label == null) emptyStreak++ else emptyStreak = 0
        if (emptyStreak >= emptyFramesToReset) lastAccepted = null

        val stable = if (candidate != null && streak >= stableFrames) candidate else null
        tvResult.text = "Algilanan: ${stable ?: "..."}"

        if (stable != null && stable != lastAccepted) {
            lastAccepted = stable
            addWord(stable)
        }
    }

    private fun addWord(word: String) {
        words.add(word)
        while (words.size > maxWords) words.removeAt(0)
        tvSubtitle.text = words.joinToString(" ")
        speak(word, flush = false)
    }

    private fun speak(text: String, flush: Boolean) {
        if (!ttsReady) return
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, "sign-${System.nanoTime()}")
    }

    override fun onDestroy() {
        super.onDestroy()
        val landmarker = handLandmarker
        handLandmarker = null
        landmarker?.close()
        cameraExecutor.shutdown()
        tts?.stop()
        tts?.shutdown()
    }
}
