package com.asmara.app

import android.Manifest
import android.app.SearchManager
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvStatus: TextView
    private lateinit var tvReply: TextView
    private lateinit var btnSpeak: Button
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val requestMicPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceInput()
            } else {
                respond("Microphone permission chahiye taake main aapki awaaz sun sakoon.")
            }
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spokenText = matches?.firstOrNull().orEmpty()
                if (spokenText.isNotBlank()) {
                    handleCommand(spokenText)
                } else {
                    respond("Awaaz clear nahi aayi, dobara bolen.")
                }
            } else {
                tvStatus.text = "Mic dabao aur command bolo"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvReply = findViewById(R.id.tvReply)
        btnSpeak = findViewById(R.id.btnSpeak)

        try {
            tts = TextToSpeech(this, this)
        } catch (e: Exception) {
            ttsReady = false
        }

        btnSpeak.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                startVoiceInput()
            } else {
                requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "US")
            ttsReady = true
        }
    }

    private fun startVoiceInput() {
        tvStatus.text = "Sun rahi hoon..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Asmara ko command dein...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            respond("Is device par voice recognition available nahi hai.")
        }
    }

    private fun handleCommand(rawText: String) {
        tvStatus.text = "Aap ne bola: \"$rawText\""
        val cmd = rawText.lowercase(Locale.ROOT).trim()

        when {
            cmd.contains("time") || cmd.contains("waqt") || cmd.contains("baj") -> {
                val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                respond("Abhi waqt $currentTime ho raha hai.")
            }

            cmd.contains("battery") || cmd.contains("charge") -> {
                val level = getBatteryPercentage()
                respond("Abhi battery $level percent hai.")
            }

            cmd.contains("youtube") -> {
                val query = cmd
                    .replace("youtube", "")
                    .replace("search", "")
                    .replace("play", "")
                    .replace("video", "")
                    .replace("open", "")
                    .replace("kholo", "")
                    .replace("chalao", "")
                    .trim()
                openYouTubeSearch(query)
            }

            cmd.contains("open") || cmd.contains("kholo") || cmd.contains("khol do") -> {
                val appName = cmd
                    .replace("open", "")
                    .replace("kholo", "")
                    .replace("khol do", "")
                    .replace("app", "")
                    .trim()
                openAppByName(appName)
            }

            else -> {
                respond("Main ne suna: $rawText. Aap time, battery, YouTube search, ya kisi app ka naam bol sakte hain.")
            }
        }
    }

    private fun getBatteryPercentage(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 0
    }

    private fun safeStartActivity(intent: Intent): Boolean {
        return try {
            startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun openYouTubeSearch(query: String) {
        if (query.isBlank()) {
            val ytIntent = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (ytIntent != null && safeStartActivity(ytIntent)) {
                respond("YouTube khol rahi hoon.")
            } else if (safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")))) {
                respond("Browser mein YouTube khol rahi hoon.")
            } else {
                respond("YouTube ya browser open nahi ho saka.")
            }
            return
        }

        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra(SearchManager.QUERY, query)
        }

        if (safeStartActivity(searchIntent)) {
            respond("YouTube par $query search kar rahi hoon.")
        } else {
            val url = "https://www.youtube.com/results?search_query=" + Uri.encode(query)
            if (safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) {
                respond("YouTube par $query search kar rahi hoon.")
            } else {
                respond("YouTube search open nahi ho saka.")
            }
        }
    }

    private fun openAppByName(spokenApp: String) {
        if (spokenApp.isBlank()) {
            respond("Kis app ka naam bolna hai?")
            return
        }

        val aliases = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "camera" to "com.android.camera",
            "gallery" to "com.google.android.apps.photos",
            "photos" to "com.google.android.apps.photos",
            "settings" to "com.android.settings"
        )

        val matchedAliasPkg = aliases.entries.firstOrNull { spokenApp.contains(it.key) }?.value
        if (matchedAliasPkg != null) {
            val intent = packageManager.getLaunchIntentForPackage(matchedAliasPkg)
            if (intent != null && safeStartActivity(intent)) {
                respond("$spokenApp khol rahi hoon.")
                return
            }
        }

        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = try {
            packageManager.queryIntentActivities(mainIntent, 0)
        } catch (e: Exception) {
            emptyList()
        }

        val matchedApp = resolveList.firstOrNull { info ->
            val label = info.loadLabel(packageManager).toString().lowercase(Locale.ROOT)
            label.contains(spokenApp) || spokenApp.contains(label)
        }

        if (matchedApp != null) {
            val launchIntent = packageManager.getLaunchIntentForPackage(matchedApp.activityInfo.packageName)
            if (launchIntent != null && safeStartActivity(launchIntent)) {
                respond("${matchedApp.loadLabel(packageManager)} khol rahi hoon.")
                return
            }
        }

        respond("Mujhe $spokenApp naam ki app nahi mili.")
    }

    private fun respond(message: String) {
        tvReply.text = message
        tvStatus.text = "Mic dabao aur command bolo"
        if (ttsReady) {
            try {
                tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "asmara_utterance")
            } catch (e: Exception) {
                // Ignore TTS speak errors
            }
        }
    }

    override fun onDestroy() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            // Ignore cleanup errors
        }
        super.onDestroy()
    }
}
