package com.farhanai.assistant

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var status: TextView
    private lateinit var listenButton: Button
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        listenButton = findViewById(R.id.listenButton)
        tts = TextToSpeech(this, this)

        listenButton.setOnClickListener { startListening() }
        findViewById<Button>(R.id.silentAccess).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale("ur", "PK")
    }

    private fun say(message: String) {
        status.text = message
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "farhan-ai")
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("آپ کے موبائل میں آواز پہچاننے کی سہولت دستیاب نہیں۔")
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = "سن رہا ہوں..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status.text = "سمجھ رہا ہوں..." }
            override fun onError(error: Int) { status.text = "آواز واضح نہیں آئی۔ دوبارہ کوشش کریں۔" }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                status.text = "آپ نے کہا: $words"
                handleCommand(words)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ur-PK")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Farhan AI کو حکم دیں")
        }
        recognizer?.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val c = raw.lowercase(Locale.ROOT)
        when {
            c.contains("silent") || c.contains("سائلنٹ") || c.contains("خاموش") || c.contains("mute") -> setSilent(true)
            c.contains("normal") || c.contains("آواز") || c.contains("unmute") || c.contains("رنگ") -> setSilent(false)
            c.contains("whatsapp") || c.contains("واٹس ایپ") -> openApp("com.whatsapp", "WhatsApp")
            c.contains("youtube") || c.contains("یوٹیوب") -> openApp("com.google.android.youtube", "YouTube")
            c.contains("chrome") || c.contains("کروم") -> openApp("com.android.chrome", "Chrome")
            c.contains("camera") || c.contains("کیمرہ") -> {
                try {
                    startActivity(Intent("android.media.action.IMAGE_CAPTURE"))
                    say("کیمرہ کھول رہا ہوں۔")
                } catch (_: Exception) { say("کیمرہ نہیں کھل سکا۔") }
            }
            c.contains("call") || c.contains("کال") || c.contains("فون کرو") -> {
                val number = Regex("[+]?[0-9][0-9 -]{5,}").find(raw)?.value
                if (number != null) {
                    startActivity(Intent(Intent.ACTION_DIAL).setData(android.net.Uri.parse("tel:${number.replace(" ", "").replace("-", "")}")))
                    say("کال کرنے کے لیے ڈائلر کھول رہا ہوں۔")
                } else say("ابھی نمبر کے ساتھ کال کہیں، مثلاً call 03001234567۔")
            }
            else -> say("یہ حکم ابھی میرے ابتدائی ورژن میں شامل نہیں۔ WhatsApp، YouTube، Chrome، Camera، Silent یا کال کہیں۔")
        }
    }

    private fun openApp(packageName: String, label: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            startActivity(launch)
            say("$label کھول رہا ہوں۔")
        } else say("$label آپ کے موبائل میں انسٹال نہیں ہے۔")
    }

    private fun setSilent(silent: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) {
                say("Silent موڈ کے لیے پہلے Allow Silent Mode Access دبائیں اور اجازت دیں۔")
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                return
            }
        }
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.ringerMode = if (silent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
        say(if (silent) "موبائل Silent کر دیا۔" else "موبائل کی آواز بحال کر دی۔")
    }

    override fun onDestroy() {
        recognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
