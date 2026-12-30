package com.jarvis

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import android.os.Bundle
import android.provider.MediaStore
import android.widget.TextView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

/**
 * On-device OCR and image labelling for a user-selected gallery image or camera photo.
 * Images are processed locally; no image is uploaded to Jarvis or a cloud AI provider.
 */
class CameraTextActivity : Activity() {
    private lateinit var resultView: TextView
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val imageLabeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
    }

    private enum class ScanMode { TEXT, OBJECTS }
    private var scanMode = ScanMode.TEXT
    private var pendingCameraUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val column = JarvisUi.column(this)
        column.addView(JarvisUi.title(this, "CAMERA & IMAGE SCAN"))
        column.addView(JarvisUi.caption(this, "ON-DEVICE RECOGNITION"))
        column.addView(
            JarvisUi.body(
                this,
                "Gallery se image chuno ya camera se photo lo. Text aur image labels isi phone par process honge; image cloud AI ko nahi bheji jayegi."
            )
        )
        column.addView(
            JarvisUi.actionButton(this, "IMAGE KA TEXT PADHO", "OCR mode", JarvisUi.ACCENT_SOFT) {
                scanMode = ScanMode.TEXT
                openGallery()
            }
        )
        column.addView(
            JarvisUi.actionButton(this, "IMAGE MEIN OBJECTS PEHCHANO", "On-device image labels", JarvisUi.ACCENT) {
                scanMode = ScanMode.OBJECTS
                openGallery()
            }
        )
        column.addView(
            JarvisUi.actionButton(this, "CAMERA SE PHOTO LO", "Current scan mode use hoga", JarvisUi.ACCENT) {
                openCamera()
            }
        )
        resultView = JarvisUi.body(this, "Abhi koi image select nahi ki gayi.")
        column.addView(resultView)
        column.addView(JarvisUi.plainButton(this, "RESULT COPY KARO") {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Jarvis image scan", resultView.text))
            JarvisUi.toast(this, "Result copy ho gaya.")
        })
        setContentView(JarvisUi.screen(this, column))
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
        startActivityForResult(Intent.createChooser(intent, "Image chuno"), REQUEST_GALLERY)
    }

    private fun openCamera() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) == null) {
            JarvisUi.toast(this, "Camera app available nahi hai.")
            return
        }
        try {
            val captureDir = File(cacheDir, "camera-captures").apply { mkdirs() }
            val outputFile = File.createTempFile("jarvis_capture_", ".jpg", captureDir)
            val outputUri = FileProvider.getUriForFile(
                this, "$packageName.fileprovider", outputFile
            )
            pendingCameraUri = outputUri
            intent.putExtra(MediaStore.EXTRA_OUTPUT, outputUri)
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivityForResult(intent, REQUEST_CAMERA)
        } catch (_: Exception) {
            pendingCameraUri = null
            JarvisUi.toast(this, "Camera photo save nahi ho saki. Storage space check karo.")
        }
    }

    @Deprecated("Uses the platform-compatible image picker and camera intent.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQUEST_GALLERY -> {
                val uri = data?.data ?: return
                try {
                    process(InputImage.fromFilePath(this, uri))
                } catch (_: Exception) {
                    resultView.text = "Image open nahi ho saki. Dusri image try karo."
                }
            }
            REQUEST_CAMERA -> {
                val uri = pendingCameraUri
                pendingCameraUri = null
                if (uri == null) {
                    resultView.text = "Camera photo ka address nahi mila. Dobara try karo."
                } else {
                    try {
                        process(InputImage.fromFilePath(this, uri))
                    } catch (_: Exception) {
                        resultView.text = "Camera photo open nahi ho saki. Dobara photo lo."
                    } finally {
                        try { contentResolver.delete(uri, null, null) } catch (_: Exception) { }
                    }
                }
            }
        }
    }

    private fun process(image: InputImage) {
        when (scanMode) {
            ScanMode.TEXT -> processText(image)
            ScanMode.OBJECTS -> processLabels(image)
        }
    }

    private fun processText(image: InputImage) {
        resultView.text = "Image ka text phone par read ho raha hai…"
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val extracted = visionText.text.trim()
                resultView.text = if (extracted.isBlank()) {
                    "Koi readable text nahi mila. Image clear karke dobara try karo."
                } else extracted
                SafetyCenter.record(this, "ON_DEVICE_OCR_COMPLETED")
            }
            .addOnFailureListener {
                resultView.text = "Text read nahi ho saka. Dusri image try karo."
                SafetyCenter.record(this, "ON_DEVICE_OCR_FAILED")
            }
    }

    private fun processLabels(image: InputImage) {
        resultView.text = "Image ke objects aur scene phone par analyse ho rahe hain…"
        imageLabeler.process(image)
            .addOnSuccessListener { labels ->
                val ranked = labels.sortedByDescending { it.confidence }.take(MAX_LABELS)
                resultView.text = if (ranked.isEmpty()) {
                    "Koi clear object/scene label nahi mila. Dusri image try karo."
                } else {
                    "Image mein ye cheezein ho sakti hain:\n" + ranked.joinToString("\n") {
                        "• ${it.text} — ${String.format(Locale.ROOT, "%.0f", it.confidence * 100)}% confidence"
                    } + "\n\nNote: Ye AI labels andaze hain, guaranteed identification nahi."
                }
                SafetyCenter.record(this, "ON_DEVICE_IMAGE_LABELS_COMPLETED")
            }
            .addOnFailureListener {
                resultView.text = "Image labels nahi mil sake. Dusri image try karo."
                SafetyCenter.record(this, "ON_DEVICE_IMAGE_LABELS_FAILED")
            }
    }

    override fun onDestroy() {
        if (::resultView.isInitialized) {
            recognizer.close()
            imageLabeler.close()
        }
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_GALLERY = 601
        private const val REQUEST_CAMERA = 602
        private const val MAX_LABELS = 10
    }
}
