package com.cubadrak.voicecontrol

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }
        status = TextView(this).apply {
            text = "Asistente preparado. Concede los permisos para comenzar."
            textSize = 18f
        }
        root.addView(status)
        root.addView(actionButton("Conceder permiso de micrófono") {
            if (Build.VERSION.SDK_INT >= 23) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        })
        root.addView(actionButton("Configurar accesibilidad") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("Permitir controles flotantes") {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else status.text = "Permiso de superposición concedido."
        })
        root.addView(actionButton("Mostrar botones flotantes 1 · 2 · 3") {
            showFloatingControls()
        })
        root.addView(actionButton("Ocultar botones flotantes") {
            stopService(Intent(this, OverlayControlsService::class.java))
            status.text = "Controles flotantes ocultos."
        })
        root.addView(actionButton("Escuchar un comando") { listenOnce() })
        root.addView(actionButton("Abrir WhatsApp") { openApp("com.whatsapp") })
        root.addView(actionButton("Abrir Instagram") { openApp("com.instagram.android") })
        root.addView(actionButton("Abrir Facebook") { openApp("com.facebook.katana") })
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { action() } }

    private fun showFloatingControls() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            status.text = "Primero concede el permiso de controles flotantes."
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startService(Intent(this, OverlayControlsService::class.java))
        status.text = "Tres controles pequeños están visibles. Arrástralos para colocarlos."
    }

    private fun listenOnce() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di un comando")
        }
        try {
            startActivityForResult(intent, 20)
        } catch (_: Exception) {
            status.text = "No hay un servicio de reconocimiento de voz disponible."
        }
    }

    @Deprecated("Legacy activity result API kept for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 20 && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            status.text = "He escuchado: $phrase"
            executeCommand(phrase)
        }
    }

    private fun executeCommand(raw: String) {
        val command = raw.lowercase(Locale("es", "ES")).trim()
        when {
            command.contains("whatsapp") -> openApp("com.whatsapp")
            command.contains("instagram") -> openApp("com.instagram.android")
            command.contains("facebook") -> openApp("com.facebook.katana")
            command == "sube" || command.contains("sube la pantalla") ->
                VoiceAccessibilityService.instance?.scrollUp() ?: showAccessibilityHint()
            command == "baja" || command.contains("baja la pantalla") ->
                VoiceAccessibilityService.instance?.scrollDown() ?: showAccessibilityHint()
            command.contains("presionar uno") || command.contains("presiona uno") || command == "uno" ->
                pressFloatingButton(1)
            command.contains("presionar dos") || command.contains("presiona dos") || command == "dos" ->
                pressFloatingButton(2)
            command.contains("presionar tres") || command.contains("presiona tres") || command == "tres" ->
                pressFloatingButton(3)
            else -> status.text = "Comando no reconocido: $raw"
        }
    }

    private fun pressFloatingButton(number: Int) {
        val controls = OverlayControlsService.instance
        if (VoiceAccessibilityService.instance == null) {
            showAccessibilityHint()
            return
        }
        if (controls?.performButtonTap(number) == true) {
            status.text = "Ejecutando toque del botón $number."
        } else {
            status.text = "Muestra primero los tres botones flotantes."
        }
    }

    private fun openApp(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) Toast.makeText(this, "La aplicación no está instalada.", Toast.LENGTH_SHORT).show()
        else startActivity(launch)
    }

    private fun showAccessibilityHint() {
        status.text = "Activa el servicio de accesibilidad para permitir gestos."
    }
}
