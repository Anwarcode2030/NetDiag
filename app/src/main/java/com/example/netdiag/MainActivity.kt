package com.example.netdiag


import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var infoText: TextView
    private lateinit var outputText: TextView
    private lateinit var hostInput: EditText
    private lateinit var pingBtn: Button
    private lateinit var portBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B1220"))
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(24))
        }

        val title = TextView(this).apply {
            text = "NetDiag"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
        }

        val subtitle = TextView(this).apply {
            text = "Network Diagnostics • CodePro International"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4), 0, dp(16))
        }

        infoText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = Typeface.MONOSPACE
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = cardBg("#111C31", "#1E293B")
        }

        val refreshBtn = makeButton("تحديث معلومات الشبكة", "#0284C7").apply {
            setOnClickListener { loadNetworkInfo() }
        }

        hostInput = EditText(this).apply {
            hint = "Host / IP (مثال: 8.8.8.8)"
            setText("8.8.8.8")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = cardBg("#0F172A", "#334155")
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(12))
        }

        pingBtn = makeButton("فحص Ping", "#0EA5E9").apply {
            setOnClickListener { runPingTest() }
        }

        portBtn = makeButton("فحص المنافذ", "#10B981").apply {
            setOnClickListener { runPortScan() }
        }

        val leftParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(6)
        }
        val rightParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
        }
        btnRow.addView(pingBtn, leftParams)
        btnRow.addView(portBtn, rightParams)

        outputText = TextView(this).apply {
            text = "جاهز لبدء الفحص..."
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#A7F3D0"))
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = cardBg("#070D19", "#1E293B")
            minHeight = dp(180)
        }

container.addView(title)
        container.addView(subtitle)
        container.addView(infoText)
        container.addView(space(dp(10)))
        container.addView(refreshBtn)
        container.addView(space(dp(18)))
        container.addView(hostInput)
        container.addView(btnRow)
        container.addView(outputText)

        root.addView(container)
        setContentView(root)

        loadNetworkInfo()
    }

    private fun loadNetworkInfo() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val caps = if (active != null) cm.getNetworkCapabilities(active) else null
        val props = if (active != null) cm.getLinkProperties(active) else null

        val connType = when {
            caps == null -> "غير متصل"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات الجوال"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "متصل"
        }

        val downMbps = if (caps != null) caps.linkDownstreamBandwidthKbps / 1000.0 else 0.0
        val upMbps = if (caps != null) caps.linkUpstreamBandwidthKbps / 1000.0 else 0.0
        val dnsList = props?.dnsServers?.mapNotNull { it.hostAddress }?.joinToString(", ").orEmpty()
        val gatewayList = props?.routes
            ?.filter { it.isDefaultRoute && it.gateway != null }
            ?.mapNotNull { it.gateway?.hostAddress }
            ?.distinct()
            ?.joinToString(", ")
            .orEmpty()

        val localIps = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            if (interfaces != null) {
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            localIps.add("${nif.name}: ${addr.hostAddress}")
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        val sb = StringBuilder()
        sb.appendLine("الحالة   : $connType")
        sb.appendLine("IP المحلي: ${if (localIps.isEmpty()) "غير متاح" else localIps.joinToString(" | ")}")
        sb.appendLine("البوابة  : ${if (gatewayList.isEmpty()) "غير متاحة" else gatewayList}")
        sb.appendLine("DNS      : ${if (dnsList.isEmpty()) "غير متاح" else dnsList}")
        if (caps != null) {
            sb.append("السعة    : D=${"%.1f".format(downMbps)} Mbps / U=${"%.1f".format(upMbps)} Mbps")
        }
        infoText.text = sb.toString()
    }

    private fun sanitizeHost(): String? {
        val raw = hostInput.text.toString().trim()
        val valid = Regex("^[a-zA-Z0-9._-]+$")
        return if (raw.isNotEmpty() && raw.length <= 253 && valid.matches(raw)) raw else null
    }

    private fun setBusy(busy: Boolean) {
        pingBtn.isEnabled = !busy
        portBtn.isEnabled = !busy
    }

    private fun runPingTest() {
        val host = sanitizeHost()
        if (host == null) {
            outputText.text = "أدخل عنوان IP أو نطاقاً صحيحاً (مثل 8.8.8.8)."
            return
        }
        setBusy(true)
        outputText.text = "جاري تنفيذ Ping على $host ..."

        executor.execute {
            val result = StringBuilder()
            try {
                val proc = ProcessBuilder("/system/bin/ping", "-c", "4", "-W", "2", host)


.redirectErrorStream(true)
                    .start()
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        result.appendLine(line)
                        line = reader.readLine()
                    }
                }
                proc.waitFor()
            } catch (e: Exception) {
                result.appendLine("تعذر تنفيذ ping: ${e.message}")
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    outputText.text = result.toString().ifBlank { "لم يرد الخادم على Ping." }
                    setBusy(false)
                }
            }
        }
    }

    private fun runPortScan() {
        val host = sanitizeHost()
        if (host == null) {
            outputText.text = "أدخل عنوان IP أو نطاقاً صحيحاً قبل الفحص."
            return
        }
        val ports = listOf(22 to "SSH", 53 to "DNS", 80 to "HTTP", 443 to "HTTPS", 8080 to "HTTP-Alt")
        setBusy(true)
        outputText.text = "جاري فحص المنافذ الشائعة على $host ..."

        executor.execute {
            val sb = StringBuilder()
            sb.appendLine("نتائج فحص المنافذ ($host):")
            for ((port, label) in ports) {
                val status = try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host, port), 1200)
                        "مفتوح [OPEN]"
                    }
                } catch (_: Exception) {
                    "مغلق/مفلتر"
                }
                sb.appendLine("- $port ($label): $status")
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    outputText.text = sb.toString()
                    setBusy(false)
                }
            }
        }
    }

    private fun makeButton(label: String, hexColor: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            backgroundTintList = null
            background = cardBg(hexColor, hexColor)
        }
    }

    private fun cardBg(fillHex: String, strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun space(heightPx: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightPx
            )
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }
}