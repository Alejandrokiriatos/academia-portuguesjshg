package com.cubadrak.voicecontrol

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var permissionSummary: TextView
    private lateinit var dashboard: LinearLayout
    private lateinit var setupPanel: LinearLayout

    private val blue = 0xFF5B8CFF.toInt()
    private val backgroundColor = 0xFF0B1020.toInt()
    private val panelColor = 0xFF151E32.toInt()
    private val mutedColor = 0xFF9EABC4.toInt()
    private val white = 0xFFF4F7FF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) refreshPermissionState()
    }

    private fun render() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)

        content.addView(text("VOICE CONTROL", 12f, blue, true))
        content.addView(text("Tu teléfono,\ntu voz.", 32f, white, true).apply {
            setPadding(0, dp(8), 0, dp(8))
        })
        content.addView(text(
            "Un asistente sencillo para desplazarte, abrir aplicaciones y tocar tus tres puntos favoritos.",
            15f, mutedColor
        ))
        content.addView(space(20))

        setupPanel = card()
        setupPanel.addView(text("ANTES DE EMPEZAR", 13f, blue, true))
        setupPanel.addView(text(
            "Android exige que concedas estos permisos manualmente. La aplicación no puede activarlos por ti ni saltarse las pantallas de seguridad.",
            14f, white
        ))
        setupPanel.addView(space(8))
        setupPanel.addView(permissionSummaryText().also { permissionSummary = it })
        setupPanel.addView(actionButton("1 · Permitir micrófono") { requestMicrophone() })
        setupPanel.addView(actionButton("2 · Activar controles flotantes") { requestOverlay() })
        setupPanel.addView(actionButton("3 · Activar servicio de accesibilidad") { openAccessibilitySettings() })
        setupPanel.addView(actionButton("Permiso opcional · Ajustar brillo") { requestWriteSettings() })
        setupPanel.addView(text(
            "El permiso de accesibilidad permite realizar los gestos que tú ordenes. Actívalo solo para esta aplicación.",
            12f, mutedColor
        ))
        content.addView(setupPanel)

        dashboard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dashboard.addView(space(14))
        dashboard.addView(card().apply {
            addView(text("PRIMEROS PASOS", 13f, blue, true))
            addView(text("1. Pulsa «Escuchar comando».\n2. Di una orden clara.\n3. Para los puntos 1, 2 y 3, muestra los círculos y arrástralos a donde quieras.\n4. Di «presionar uno», «presionar dos» o «presionar tres».", 14f, white))
        })
        dashboard.addView(space(12))
        dashboard.addView(card().apply {
            addView(text("PRUEBA EN ESTA MISMA PANTALLA", 13f, blue, true))
            addView(text("Prueba los gestos aquí antes de salir a WhatsApp o cualquier otra aplicación.", 13f, mutedColor))
            addView(actionButton("🎙 Escuchar un comando") { listenOnce() })
            addView(actionButton("↑ Probar subir pantalla") {
                if (requireAccessibility()) {
                    VoiceAccessibilityService.instance?.scrollUp()
                    setStatus("Prueba enviada: desplazamiento hacia arriba.")
                }
            })
            addView(actionButton("↓ Probar bajar pantalla") {
                if (requireAccessibility()) {
                    VoiceAccessibilityService.instance?.scrollDown()
                    setStatus("Prueba enviada: desplazamiento hacia abajo.")
                }
            })
            addView(actionButton("Mostrar círculos 1 · 2 · 3") { showFloatingControls() })
            addView(actionButton("Ocultar círculos") {
                stopService(Intent(this@MainActivity, OverlayControlsService::class.java))
                setStatus("Los círculos están ocultos.")
            })
            addView(actionButton("Probar toque del punto 1") { testFloatingTap(1) })
            addView(actionButton("Probar toque del punto 2") { testFloatingTap(2) })
            addView(actionButton("Probar toque del punto 3") { testFloatingTap(3) })
        })
        dashboard.addView(space(12))
        dashboard.addView(card().apply {
            addView(text("ABRIR APLICACIONES", 13f, blue, true))
            addView(actionButton("Abrir WhatsApp") { openApp("com.whatsapp") })
            addView(actionButton("Abrir Instagram") { openApp("com.instagram.android") })
            addView(actionButton("Abrir Facebook") { openApp("com.facebook.katana") })
        })
        dashboard.addView(space(12))
        dashboard.addView(card().apply {
            addView(text("ESTADO DEL ASISTENTE", 13f, blue, true))
            status = text("Preparado. Haz una prueba cuando quieras.", 14f, white)
            addView(status)
            addView(actionButton("Revisar permisos") { refreshPermissionState(forceSetup = true) })
        })
        content.addView(dashboard)
        content.addView(space(18))
        content.addView(text("La escucha se inicia cuando tú pulsas el botón. No hay micrófono oculto ni escucha permanente.", 12f, mutedColor))

        setContentView(scroll)
        refreshPermissionState()
    }

    private fun refreshPermissionState(forceSetup: Boolean = false) {
        val mic = Build.VERSION.SDK_INT < 23 ||
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        val accessibility = VoiceAccessibilityService.instance != null || isAccessibilityEnabled()
        if (::permissionSummary.isInitialized) {
            permissionSummary.text = "Micrófono: ${mark(mic)}    Ventanas flotantes: ${mark(overlay)}\nAccesibilidad: ${mark(accessibility)}"
        }
        val ready = mic && overlay && accessibility
        setupPanel.visibility = if (ready || forceSetup) View.VISIBLE else View.VISIBLE
        dashboard.visibility = if (ready) View.VISIBLE else View.GONE
        if (ready) {
            setupPanel.alpha = 0.82f
            setStatus("Todo listo. Ya puedes probar los comandos.")
        } else {
            setupPanel.alpha = 1f
            if (::status.isInitialized) status.text = "Completa los permisos para desbloquear las pruebas."
        }
    }

    private fun mark(ok: Boolean) = if (ok) "✓ Concedido" else "○ Pendiente"

    private fun requestMicrophone() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
        } else refreshPermissionState()
    }

    private fun requestOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else refreshPermissionState()
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Toast.makeText(this, "Busca «Asistente de Voz» y activa el servicio.", Toast.LENGTH_LONG).show()
    }

    private fun requestWriteSettings() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
        } else Toast.makeText(this, "Permiso de brillo concedido.", Toast.LENGTH_SHORT).show()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = "$packageName/${VoiceAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun requireAccessibility(): Boolean {
        if (VoiceAccessibilityService.instance == null) {
            setStatus("Activa primero el servicio de accesibilidad y vuelve a esta pantalla.")
            openAccessibilitySettings()
            return false
        }
        return true
    }

    private fun showFloatingControls() {
        if (!Settings.canDrawOverlays(this)) {
            setStatus("Concede primero el permiso de ventanas flotantes.")
            requestOverlay()
            return
        }
        startService(Intent(this, OverlayControlsService::class.java))
        setStatus("Círculos 1, 2 y 3 visibles. Mantén pulsado y arrastra cada uno.")
    }

    private fun testFloatingTap(number: Int) {
        if (!requireAccessibility()) return
        val service = OverlayControlsService.instance
        if (service == null) {
            setStatus("Primero muestra los círculos flotantes.")
            return
        }
        if (service.performButtonTap(number)) setStatus("Toque de prueba enviado al punto $number.")
        else setStatus("No se pudo enviar el toque. Comprueba los permisos.")
    }

    private fun listenOnce() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestMicrophone()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di: sube, baja, abre WhatsApp o presionar uno")
        }
        try {
            startActivityForResult(intent, REQUEST_SPEECH)
        } catch (_: Exception) {
            setStatus("No hay un servicio de reconocimiento de voz disponible en este teléfono.")
        }
    }

    @Deprecated("Legacy activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            setStatus("He escuchado: $phrase")
            executeCommand(phrase)
        }
    }

    private fun executeCommand(raw: String) {
        val command = raw.lowercase(Locale("es", "ES")).trim()
        when {
            command.contains("whatsapp") -> openApp("com.whatsapp")
            command.contains("instagram") -> openApp("com.instagram.android")
            command.contains("facebook") -> openApp("com.facebook.katana")
            command == "sube" || command.contains("sube la pantalla") || command.contains("desplaza arriba") -> {
                if (requireAccessibility()) VoiceAccessibilityService.instance?.scrollUp()
            }
            command == "baja" || command.contains("baja la pantalla") || command.contains("desplaza abajo") -> {
                if (requireAccessibility()) VoiceAccessibilityService.instance?.scrollDown()
            }
            command.contains("presionar uno") || command.contains("presiona uno") || command == "uno" -> testFloatingTap(1)
            command.contains("presionar dos") || command.contains("presiona dos") || command == "dos" -> testFloatingTap(2)
            command.contains("presionar tres") || command.contains("presiona tres") || command == "tres" -> testFloatingTap(3)
            command.contains("brillo") && Regex("\\d+").containsMatchIn(command) -> setBrightness(Regex("\\d+").find(command)!!.value.toInt())
            else -> setStatus("Todavía no conozco ese comando: $raw")
        }
    }

    private fun setBrightness(percent: Int) {
        if (!Settings.System.canWrite(this)) {
            setStatus("Para cambiar el brillo, concede el permiso opcional de ajustes del sistema.")
            requestWriteSettings()
            return
        }
        val value = (percent.coerceIn(1, 100) * 255 / 100)
        val success = Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        setStatus(if (success) "Brillo ajustado al ${percent.coerceIn(1, 100)} %." else "No se pudo cambiar el brillo.")
    }

    private fun openApp(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) Toast.makeText(this, "Esa aplicación no está instalada.", Toast.LENGTH_SHORT).show()
        else startActivity(launch)
    }

    private fun setStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(panelColor)
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), 0xFF26334E.toInt())
        }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun permissionSummaryText() = text("", 13f, white)

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTextColor(white)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF243452.toInt())
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { action() }
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_MIC = 10
        private const val REQUEST_SPEECH = 20
    }
}
