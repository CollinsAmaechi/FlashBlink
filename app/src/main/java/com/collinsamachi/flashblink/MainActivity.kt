package com.collinsamachi.flashblink

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private lateinit var cameraManager: CameraManager
    private var cameraId: String? = null
    private var torchOn = false
    private var blinking = false
    private var blinkInterval = 360L
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var statusDetail: TextView
    private lateinit var powerSwitch: PowerSwitchView
    private lateinit var blinkButton: TextView
    private lateinit var speedLabel: TextView

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) initialiseFlash()
            else {
                updateStatus("PERMISSION NEEDED", "Allow camera access to control the LED flash.")
                Toast.makeText(this, "Camera permission is required to control the flashlight.", Toast.LENGTH_LONG).show()
            }
        }

    private val blinkTask = object : Runnable {
        override fun run() {
            if (!blinking) return
            if (!setTorch(!torchOn)) {
                stopBlinking()
                return
            }
            handler.postDelayed(this, blinkInterval)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        window.statusBarColor = Color.rgb(10, 16, 28)
        window.navigationBarColor = Color.rgb(10, 16, 28)
        buildInterface()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            initialiseFlash()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(30))
            setBackgroundColor(Color.rgb(10, 16, 28))
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "ϟ"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(28, 167, 119), 18)
        }
        brandRow.addView(logo, LinearLayout.LayoutParams(dp(54), dp(54)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        brandText.addView(textView("FlashBlink", 23f, Color.WHITE, true))
        brandText.addView(textView("LIGHT WHEN YOU NEED IT", 10f, Color.rgb(137, 153, 174), true).apply {
            letterSpacing = 0.12f
            setPadding(0, dp(3), 0, 0)
        })
        brandRow.addView(brandText)
        page.addView(brandRow)

        page.addView(textView("Your flashlight,\nunder control.", 29f, Color.WHITE, true).apply {
            setPadding(0, dp(34), 0, dp(8))
        })
        page.addView(textView("Tap the switch to power your phone's LED flash.", 14f, Color.rgb(153, 166, 186)).apply {
            setPadding(0, 0, 0, dp(24))
        })

        val powerCard = card()
        powerCard.addView(textView("POWER", 11f, Color.rgb(139, 156, 178), true).apply { letterSpacing = 0.15f })
        status = textView("FLASHLIGHT OFF", 20f, Color.WHITE, true).apply { setPadding(0, dp(10), 0, dp(4)) }
        powerCard.addView(status)
        statusDetail = textView("Ready when you are", 13f, Color.rgb(139, 156, 178)).apply {
            setPadding(0, 0, 0, dp(24))
        }
        powerCard.addView(statusDetail)

        powerSwitch = PowerSwitchView().apply {
            isClickable = true
            contentDescription = "Flashlight power switch"
            setOnClickListener {
                if (cameraId == null) return@setOnClickListener
                // Do not toggle again after stopBlinking() has already switched the LED off.
                if (blinking) stopBlinking() else setTorch(!torchOn)
            }
        }
        powerCard.addView(powerSwitch, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(82)))
        powerCard.addView(textView("TAP THE SWITCH TO TURN THE LIGHT ON OR OFF", 10f, Color.rgb(116, 134, 158), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.06f
            setPadding(0, dp(13), 0, 0)
        })
        page.addView(powerCard, spacedParams(bottom = 18))

        val blinkCard = card()
        val blinkHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val blinkTitles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        blinkTitles.addView(textView("BLINK MODE", 11f, Color.rgb(139, 156, 178), true).apply { letterSpacing = 0.15f })
        blinkTitles.addView(textView("Pulse the light", 19f, Color.WHITE, true).apply { setPadding(0, dp(7), 0, 0) })
        blinkHeader.addView(blinkTitles)
        blinkButton = textView("START", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(28, 167, 119), 14)
            setPadding(dp(19), dp(12), dp(19), dp(12))
            isClickable = true
            setOnClickListener { toggleBlinking() }
        }
        blinkHeader.addView(blinkButton)
        blinkCard.addView(blinkHeader)
        blinkCard.addView(textView("FLASH DURATION", 10f, Color.rgb(139, 156, 178), true).apply {
            letterSpacing = 0.13f
            setPadding(0, dp(26), 0, dp(7))
        })
        speedLabel = textView("360 ms  ·  balanced", 14f, Color.WHITE, true)
        blinkCard.addView(speedLabel)

        val speed = SeekBar(this).apply {
            max = 18
            progress = 4
            contentDescription = "Blink flash duration"
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(38, 190, 137))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    blinkInterval = (120 + progress * 60).toLong()
                    val feel = when {
                        blinkInterval <= 240 -> "fast"
                        blinkInterval <= 600 -> "balanced"
                        else -> "slow"
                    }
                    speedLabel.text = "${blinkInterval} ms  ·  $feel"
                    if (blinking) {
                        handler.removeCallbacks(blinkTask)
                        handler.post(blinkTask)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        blinkCard.addView(speed, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply {
            topMargin = dp(5)
        })
        val scale = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(textView("FAST", 10f, Color.rgb(116, 134, 158), true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(textView("SLOW", 10f, Color.rgb(116, 134, 158), true).apply { gravity = Gravity.END })
        }
        blinkCard.addView(scale)
        page.addView(blinkCard, spacedParams(bottom = 18))

        val tip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(17, 28, 44), 16)
            setPadding(dp(15), dp(14), dp(15), dp(14))
        }
        tip.addView(textView("i", 17f, Color.rgb(54, 202, 151), true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(27, 65, 62), 50)
        }, LinearLayout.LayoutParams(dp(28), dp(28)))
        tip.addView(textView("Blinking stops automatically when you leave the app.", 12f, Color.rgb(160, 174, 194)).apply {
            setPadding(dp(11), 0, 0, 0)
        })
        page.addView(tip)
        page.addView(textView("FLASHBLINK  •  SIMPLE. BRIGHT. RELIABLE.", 9f, Color.rgb(86, 103, 127), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setPadding(0, dp(24), 0, 0)
        })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(page)
        })
    }

    private fun toggleBlinking() {
        if (cameraId == null) return
        if (blinking) {
            stopBlinking()
        } else {
            blinking = true
            blinkButton.text = "STOP"
            blinkButton.background = rounded(Color.rgb(173, 68, 76), 14)
            updateStatus("BLINKING", "Flashing every ${blinkInterval} ms")
            // Start with an ON pulse, then alternate at the selected interval.
            if (setTorch(true)) handler.postDelayed(blinkTask, blinkInterval) else stopBlinking()
        }
    }

    private fun stopBlinking() {
        blinking = false
        handler.removeCallbacks(blinkTask)
        if (::blinkButton.isInitialized) {
            blinkButton.text = "START"
            blinkButton.background = rounded(Color.rgb(28, 167, 119), 14)
        }
        if (cameraId != null) setTorch(false)
        else if (::status.isInitialized) updateStatus("FLASHLIGHT OFF", "Ready when you are")
    }

    private fun setTorch(enabled: Boolean): Boolean {
        val id = cameraId ?: return false
        return try {
            cameraManager.setTorchMode(id, enabled)
            torchOn = enabled
            powerSwitch.isOn = enabled
            if (!blinking) updateStatus(
                if (enabled) "FLASHLIGHT ON" else "FLASHLIGHT OFF",
                if (enabled) "Your phone's LED is on" else "Ready when you are"
            )
            true
        } catch (error: Exception) {
            torchOn = false
            powerSwitch.isOn = false
            updateStatus("FLASHLIGHT UNAVAILABLE", "Check that no other app is using the camera flash.")
            Toast.makeText(this, "Could not control flashlight: ${error.localizedMessage}", Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun initialiseFlash() {
        cameraId = try {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) { null }

        if (cameraId == null) {
            updateStatus("NO FLASHLIGHT FOUND", "This device does not expose a camera LED flash.")
            powerSwitch.isEnabled = false
            blinkButton.isEnabled = false
            blinkButton.alpha = 0.4f
        } else {
            updateStatus("FLASHLIGHT OFF", "Ready when you are")
        }
    }

    private fun updateStatus(title: String, detail: String) {
        status.text = title
        statusDetail.text = detail
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.rgb(20, 30, 47), 22)
        setPadding(dp(19), dp(19), dp(19), dp(19))
    }

    private fun textView(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun spacedParams(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onStop() {
        stopBlinking()
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { cameraId?.let { cameraManager.setTorchMode(it, false) } } catch (_: Exception) {}
        super.onDestroy()
    }

    private inner class PowerSwitchView : View(this@MainActivity) {
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = dp(14).toFloat()
            textAlign = Paint.Align.CENTER
        }
        private var enabledState = false

        var isOn: Boolean
            get() = enabledState
            set(value) {
                enabledState = value
                contentDescription = if (value) "Flashlight on. Tap to turn off." else "Flashlight off. Tap to turn on."
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val h = height.toFloat()
            val w = width.toFloat()
            val inset = dp(3).toFloat()
            val track = RectF(inset, inset, w - inset, h - inset)
            trackPaint.color = if (enabledState) Color.rgb(24, 135, 94) else Color.rgb(43, 55, 73)
            canvas.drawRoundRect(track, h / 2f, h / 2f, trackPaint)

            val thumbRadius = h / 2f - dp(7)
            val thumbX = if (enabledState) w - h / 2f else h / 2f
            val thumbY = h / 2f
            thumbPaint.color = Color.WHITE
            canvas.drawCircle(thumbX, thumbY, thumbRadius, thumbPaint)

            textPaint.textSize = dp(14).toFloat()
            textPaint.color = if (enabledState) Color.WHITE else Color.rgb(216, 225, 237)
            val labelX = if (enabledState) h / 2f else w - h / 2f
            val baseline = thumbY - (textPaint.ascent() + textPaint.descent()) / 2f
            canvas.drawText(if (enabledState) "ON" else "OFF", labelX, baseline, textPaint)

            textPaint.color = if (enabledState) Color.rgb(24, 135, 94) else Color.rgb(43, 55, 73)
            textPaint.textSize = dp(25).toFloat()
            canvas.drawText("⏻", thumbX, baseline + dp(1), textPaint)
        }
    }
}
