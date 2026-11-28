package com.collinsamachi.flashblink

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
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
    private var blinkInterval = 500L
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var powerButton: Button
    private lateinit var blinkButton: Button

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) initialiseFlash()
            else Toast.makeText(this, "Camera permission is required to control the flashlight.", Toast.LENGTH_LONG).show()
        }

    private val blinkTask = object : Runnable {
        override fun run() {
            if (!blinking) return
            setTorch(!torchOn)
            status.text = if (torchOn) "BLINKING • ON" else "BLINKING • OFF"
            handler.postDelayed(this, blinkInterval)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        buildInterface()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            initialiseFlash()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(12, 15, 22))
        }

        val title = TextView(this).apply {
            text = "FlashBlink"
            textSize = 32f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "FLASHLIGHT OFF"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 34)
        }

        powerButton = makeButton("TURN FLASHLIGHT ON") {
            stopBlinking()
            setTorch(!torchOn)
        }
        blinkButton = makeButton("START BLINKING") { toggleBlinking() }

        val speedLabel = TextView(this).apply {
            text = "Blink speed: 500 ms"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, 28, 0, 8)
        }

        val speed = SeekBar(this).apply {
            max = 19
            progress = 4
            contentDescription = "Blink speed"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    blinkInterval = (100 + progress * 100).toLong()
                    speedLabel.text = "Blink speed: ${blinkInterval} ms"
                    if (blinking) {
                        handler.removeCallbacks(blinkTask)
                        handler.post(blinkTask)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        val note = TextView(this).apply {
            text = "Use the speed slider to adjust the blinking interval."
            textSize = 13f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 26, 0, 0)
        }

        root.addView(title, matchWrap())
        root.addView(status, matchWrap())
        root.addView(powerButton, matchWrap())
        root.addView(
            blinkButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = 14
            }
        )
        root.addView(speedLabel, matchWrap())
        root.addView(speed, matchWrap())
        root.addView(note, matchWrap())
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 15f
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun matchWrap() =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun initialiseFlash() {
        cameraId = try {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }

        if (cameraId == null) {
            status.text = "NO FLASHLIGHT FOUND"
            powerButton.isEnabled = false
            blinkButton.isEnabled = false
        }
    }

    private fun setTorch(enabled: Boolean) {
        val id = cameraId ?: return
        try {
            cameraManager.setTorchMode(id, enabled)
            torchOn = enabled
            if (!blinking) {
                status.text = if (enabled) "FLASHLIGHT ON" else "FLASHLIGHT OFF"
            }
            powerButton.text = if (enabled) "TURN FLASHLIGHT OFF" else "TURN FLASHLIGHT ON"
        } catch (error: Exception) {
            Toast.makeText(this, "Could not control flashlight: ${error.localizedMessage}", Toast.LENGTH_SHORT).show()
            torchOn = false
            status.text = "FLASHLIGHT UNAVAILABLE"
        }
    }

    private fun toggleBlinking() {
        if (cameraId == null) return
        if (blinking) {
            stopBlinking()
        } else {
            blinking = true
            blinkButton.text = "STOP BLINKING"
            status.text = "BLINKING"
            handler.post(blinkTask)
        }
    }

    private fun stopBlinking() {
        blinking = false
        handler.removeCallbacks(blinkTask)
        blinkButton.text = "START BLINKING"
        if (cameraId != null && torchOn) setTorch(false)
        else if (cameraId != null) status.text = "FLASHLIGHT OFF"
    }

    override fun onStop() {
        stopBlinking()
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            cameraId?.let { cameraManager.setTorchMode(it, false) }
        } catch (_: Exception) {}
        super.onDestroy()
    }
}
