package com.habib.gamedns

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

private val Bg = Color(0xFF080D14)
private val Panel = Color(0xFF111B27)
private val Green = Color(0xFF47E6A1)
private val Muted = Color(0xFF91A2B5)

class MainActivity : ComponentActivity() {
    private var pendingConnect by mutableStateOf(false)
    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingConnect) startDnsVpn()
        pendingConnect = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HabibDnsScreen(
                onConnect = {
                    val request = VpnService.prepare(this)
                    if (request != null) {
                        pendingConnect = true
                        vpnPermission.launch(request)
                    } else startDnsVpn()
                },
                onDisconnect = { stopService(Intent(this, DnsVpnService::class.java)) }
            )
        }
    }

    private fun startDnsVpn() {
        val prefs = getSharedPreferences("habib_dns", MODE_PRIVATE)
        val server = prefs.getString("upstream", "1.1.1.1") ?: "1.1.1.1"
        val intent = Intent(this, DnsVpnService::class.java).apply {
            action = DnsVpnService.ACTION_START
            putExtra(DnsVpnService.EXTRA_UPSTREAM, server)
        }
        androidx.core.content.ContextCompat.startForegroundService(this, intent)
    }
}

@Composable
private fun HabibDnsScreen(onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("habib_dns", Activity.MODE_PRIVATE) }
    var upstream by remember { mutableStateOf(prefs.getString("upstream", "1.1.1.1") ?: "1.1.1.1") }
    var connected by remember { mutableStateOf(prefs.getBoolean("connected", false)) }
    var expanded by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf("-- ms") }
    var fetching by remember { mutableStateOf(false) }
    var fetchMessage by remember { mutableStateOf("برای دریافت فهرست DNS روی دکمه زیر بزنید") }
    var fetchedDns by remember { mutableStateOf(listOf<String>()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) {
            connected = prefs.getBoolean("connected", false)
            delay(700)
        }
    }

    val dnsOptions = listOf("1.1.1.1" to "Cloudflare", "8.8.8.8" to "Google", "9.9.9.9" to "Quad9")
    MaterialTheme(colorScheme = darkColorScheme(primary = Green, background = Bg, surface = Panel)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF101D2B), Bg, Color(0xFF070A10)))
            )
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Green.copy(.13f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Bolt, null, tint = Green, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("HABIB", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("GAME DNS", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    }
                    Surface(color = Panel, shape = CircleShape, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(.08f))) {
                        Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(if (connected) Green else Muted, CircleShape))
                            Spacer(Modifier.width(7.dp))
                            Text(if (connected) "متصل" else "آماده", color = if (connected) Green else Muted, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
                Text("تجربه اتصال پایدارتر", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(7.dp))
                Text("مدیریت DNS برای بازی‌ها و برنامه‌ها", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(30.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(218.dp).border(1.dp, Green.copy(.12f), CircleShape).padding(13.dp).border(1.dp, Green.copy(.18f), CircleShape))
                    Surface(
                        onClick = { if (connected) onDisconnect() else onConnect() },
                        modifier = Modifier.size(162.dp),
                        shape = CircleShape,
                        color = if (connected) Color(0xFF15382D) else Color(0xFF102B25),
                        border = androidx.compose.foundation.BorderStroke(2.dp, Green.copy(.8f)),
                        shadowElevation = 18.dp
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(if (connected) Icons.Default.PowerSettingsNew else Icons.Default.PlayArrow, null, tint = Green, modifier = Modifier.size(47.dp))
                            Spacer(Modifier.height(5.dp))
                            Text(if (connected) "قطع اتصال" else "اتصال", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
                Spacer(Modifier.height(25.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("وضعیت تونل", if (connected) "فعال" else "غیرفعال", if (connected) Green else Muted, Modifier.weight(1f))
                    StatCard("پاسخ DNS", testResult, Color.White, Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                Column(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp))
                        .border(1.dp, Color.White.copy(.06f), RoundedCornerShape(20.dp)).padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Dns, null, tint = Green)
                        Spacer(Modifier.width(9.dp))
                        Text("انتخاب DNS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box {
                        OutlinedButton(
                            onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(.15f))
                        ) {
                            Text("${dnsOptions.firstOrNull { it.first == upstream }?.second ?: "DNS سفارشی"}  •  $upstream")
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Default.ExpandMore, null)
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            dnsOptions.forEach { option ->
                                DropdownMenuItem(text = { Text("${option.second} (${option.first})") }, onClick = {
                                    upstream = option.first
                                    prefs.edit().putString("upstream", upstream).apply()
                                    expanded = false
                                })
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Button(
                        onClick = {
                            if (!testing) {
                                testing = true
                                scope.launch {
                                    testResult = withContext(Dispatchers.IO) { DnsProbe.measure(upstream) }
                                    testing = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1C3440), contentColor = Green)
                    ) {
                        Icon(Icons.Default.Speed, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (testing) "در حال آزمایش..." else "آزمایش پاسخ DNS")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(.06f), RoundedCornerShape(18.dp)).padding(15.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudDownload, null, tint = Green)
                        Spacer(Modifier.width(8.dp))
                        Text("دریافت DNS از سرورهای GetDNS", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(fetchMessage, color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
                    Spacer(Modifier.height(9.dp))
                    Button(
                        onClick = {
                            if (!fetching) {
                                fetching = true
                                fetchMessage = "در حال ارتباط با سرورهای GetDNS..."
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { GetDnsFetcher.fetch() }
                                    fetchedDns = result.addresses
                                    fetchMessage = result.message
                                    if (result.addresses.isNotEmpty()) {
                                        if (upstream !in result.addresses) {
                                            upstream = result.addresses.first()
                                            prefs.edit().putString("upstream", upstream).apply()
                                        }
                                    }
                                    fetching = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !fetching,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1C3440), contentColor = Green)
                    ) {
                        Icon(Icons.Default.CloudDownload, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (fetching) "در حال دریافت..." else "دریافت DNS با یک کلیک")
                    }
                    fetchedDns.forEach { address ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = upstream == address,
                                onClick = {
                                    upstream = address
                                    prefs.edit().putString("upstream", address).apply()
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = Green)
                            )
                            Text(address, color = Color.White, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            TextButton(onClick = {
                                upstream = address
                                prefs.edit().putString("upstream", address).apply()
                            }) { Text("انتخاب", color = Green) }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("HABIB GAME DNS  •  نسخه 1.0.1", color = Muted, fontSize = 10.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "این نسخه فقط درخواست‌های DNS روی IPv4 را هدایت می‌کند؛ ترافیک بازی از VPN عبور نمی‌کند.",
                    color = Muted, fontSize = 10.sp, lineHeight = 15.sp
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(17.dp)).border(1.dp, Color.White.copy(.06f), RoundedCornerShape(17.dp)).padding(14.dp)) {
        Text(title, color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(7.dp))
        Text(value, color = valueColor, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

private object DnsProbe {
    fun measure(server: String): String = try {
        val query = byteArrayOf(
            0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x07, 0x65, 0x78, 0x61, 0x6d, 0x70, 0x6c, 0x65,
            0x03, 0x63, 0x6f, 0x6d, 0x00, 0x00, 0x01, 0x00, 0x01
        )
        DatagramSocket().use { socket ->
            socket.soTimeout = 2500
            val address = InetAddress.getByName(server)
            socket.send(DatagramPacket(query, query.size, address, 53))
            val response = DatagramPacket(ByteArray(1500), 1500)
            val start = System.nanoTime()
            socket.receive(response)
            "${(System.nanoTime() - start) / 1_000_000} ms"
        }
    } catch (_: Exception) { "ناموفق" }
}


private data class GetDnsResult(val addresses: List<String>, val message: String)

private object GetDnsFetcher {
    private val endpoints = listOf(
        "https://ir.get.188-wz.ir/getdns",
        "https://tv.novatechland.ir/getdns"
    )
    private val ipv4 = Regex("""(?<![\d.])(?:25[0-5]|2[0-4]\d|1?\d?\d)(?:\.(?:25[0-5]|2[0-4]\d|1?\d?\d)){3}(?![\d.])""")

    fun fetch(): GetDnsResult {
        val failures = mutableListOf<String>()
        for (endpoint in endpoints) {
            try {
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("User-Agent", "HABIB-GAME-DNS/1.0.1")
                    instanceFollowRedirects = true
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                connection.disconnect()
                if (code !in 200..299) {
                    failures += "$endpoint پاسخ HTTP $code داد"
                    continue
                }
                val found = extractAddresses(body)
                if (found.isNotEmpty()) {
                    return GetDnsResult(found, "تعداد ${found.size} آدرس DNS دریافت شد. یکی را انتخاب کنید.")
                }
                failures += "$endpoint پاسخ داد، اما IP قابل‌تشخیص در پاسخ نبود"
            } catch (e: Exception) {
                failures += "$endpoint: ${e.javaClass.simpleName}"
            }
        }
        return GetDnsResult(emptyList(), "دریافت انجام نشد. سرورها ممکن است در دسترس نباشند یا قالب پاسخ تغییر کرده باشد. " + failures.joinToString("؛ "))
    }

    private fun extractAddresses(body: String): List<String> {
        val values = linkedSetOf<String>()
        // Accept JSON arrays, objects and plain-text responses. Extract only valid IPv4 addresses.
        fun scanText(text: String) {
            ipv4.findAll(text).forEach { match ->
                val candidate = match.value
                try {
                    val parsed = InetAddress.getByName(candidate)
                    if (parsed is java.net.Inet4Address && parsed.hostAddress == candidate &&
                        !candidate.startsWith("0.") && candidate != "255.255.255.255"
                    ) values.add(candidate)
                } catch (_: Exception) {}
            }
        }
        scanText(body)
        return values.toList()
    }
}
