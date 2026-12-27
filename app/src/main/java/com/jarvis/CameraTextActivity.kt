package com.jarvis

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.widget.TextView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * On-device OCR for a user-selected gallery image or a photo returned by the camera app.
 * Images are processed locally; no image is uploaded to Jarvis or a cloud AI provider.
 */
class CameraTextActivity : Activity() {
    private lateinit var resultView: TextView
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val column = JarvisUi.column(this)
        column.addView(JarvisUi.title(this, "CAMERA & TEXT SCAN"))
        column.addView(JarvisUi.caption(this, "ON-DEVICE TEXT RECOGNITION"))
        column.addView(
            JarvisUi.body(
                this,
                "Gallery se image chuno ya camera se photo lo. Text isi phone par read hoga; image Jarvis server ya cloud AI ko nahi bheji jayegi. Camera app se aayi preview image ki quality limited ho sakti hai."
            )
        )
        column.addView(
            JarvisUi.actionButton(this, "GALLERY SE IMAGE CHUNO", "Image par likha text padho", JarvisUi.ACCENT_SOFT) {
                openGallery()
            }
        )
        column.addView(
            JarvisUi.actionButton(this, "CAMERA SE PHOTO LO", "Camera app khulega", JarvisUi.ACCENT) {
                openCamera()
            }
        )
        resultView = JarvisUi.body(this, "Abhi koi image select nahi ki gayi.")
        column.addView(resultView)
        column.addView(JarvisUi.plainButton(this, "TEXT COPY KARO") {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Jarvis OCR text", resultView.text))
            JarvisUi.toast(this, "Text copy ho gaya.")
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
        startActivityForResult(intent, REQUEST_CAMERA)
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
                val bitmap = data?.extras?.get("data") as? Bitmap
                if (bitmap == null) {
                    resultView.text = "Camera se image nahi mili. Gallery se full image select karke try karo."
                } else {
                    process(InputImage.fromBitmap(bitmap, 0))
                }
            }
        }
    }

    private fun process(image: InputImage) {
        resultView.text = "Image ka text phone par read ho raha hai…"
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val extracted = visionText.text.trim()
                resultView.text = if (extracted.isBlank()) {
                    "Koi readable text nahi mila. Image clear karke dobara try karo."
                } else {
                    extracted
                }
                SafetyCenter.record(this, "ON_DEVICE_OCR_COMPLETED")
            }
            .addOnFailureListener {
                resultView.text = "Text read nahi ho saka. Dusri image try karo."
                SafetyCenter.record(this, "ON_DEVICE_OCR_FAILED")
            }
    }

    override fun onDestroy() {
        if (::resultView.isInitialized) recognizer.close()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_GALLERY = 601
        private const val REQUEST_CAMERA = 602
    }
}
