package ru.r3xed.qsolog.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.HorizontalPageIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PageIndicatorState
import androidx.wear.compose.material.Text
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.data.Air
import ru.r3xed.qsolog.tr
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val HM = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC)
private val HMS = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)
private val MUTED = Color(0xFF9FB0BF)
private val ACCENT = Color(0xFF7CC4F5)
internal val GRADES = mapOf(2 to 0xFF4CC27A, 1 to 0xFFF0B429, 0 to 0xFFE5695E, -1 to 0xFF55616C)

/** QSO-LOG on the watch: the conditions, the last spot, the transceiver, the callsign timer. */
class WatchActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.load(this)
        val page = intent.getIntExtra("page", 0)
        setContent { MaterialTheme { Pages(page) } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Pages(first: Int) {
    val c = LocalContext.current
    val pager = rememberPagerState(first.coerceIn(0, 3)) { 4 }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000 - now % 1000) } }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Store.refresh(c.applicationContext) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { p ->
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                when (p) {
                    0 -> AirPage(now)
                    1 -> SpotPage(now)
                    2 -> RadioPage(pager.currentPage == 2)
                    else -> TimerPage(now)
                }
            }
        }
        HorizontalPageIndicator(object : PageIndicatorState {
            override val pageCount = 4
            override val pageOffset get() = pager.currentPageOffsetFraction
            override val selectedPage get() = pager.currentPage
        }, Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
    }
}

@Composable
private fun Title(t: String) { Text(t, color = ACCENT, fontSize = 13.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(4.dp)) }

@Composable
private fun Dot(v: String) = Box(Modifier.size(11.dp).clip(CircleShape).background(Color(GRADES.getValue(Air.grade(v)))))

@Composable
private fun AirPage(now: Long) {
    val a = Store.air ?: Air()
    Text(HMS.format(Instant.ofEpochMilli(now)), fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    Text("UTC", fontSize = 11.sp, color = MUTED)
    Spacer(Modifier.height(3.dp))
    if (a.at == 0L) Text(tr("Прохождение загружается…"), fontSize = 13.sp, color = MUTED, textAlign = TextAlign.Center)
    else {
        Text("SFI ${a.sfi}  A ${a.a}  K ${a.k}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        a.bands.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.bands.replace("m-", "–"), Modifier.width(70.dp), fontSize = 13.sp)
                Dot(b.day); Spacer(Modifier.width(10.dp)); Dot(b.night)
            }
        }
        Text(tr("день · ночь"), fontSize = 10.sp, color = MUTED)
    }
    Text(tr("Сегодня: %s QSO", a.today), fontSize = 13.sp)
}

@Composable
private fun SpotPage(now: Long) {
    val a = Store.air ?: Air()
    Title(tr("Последний спот"))
    if (a.spot.isBlank()) Text(tr("Здесь появится станция, о которой предупредит DX-кластер на телефоне."), fontSize = 13.sp, color = MUTED, textAlign = TextAlign.Center)
    else {
        Text(a.spot, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        val min = ((now - a.spotAt) / 60_000).coerceAtLeast(0)
        Text(HM.format(Instant.ofEpochMilli(a.spotAt)) + " UTC · " + if (min < 120) tr("%s мин назад", min) else tr("%s ч назад", min / 60), fontSize = 12.sp, color = MUTED)
    }
}

@Composable
private fun RadioPage(shown: Boolean) {
    val c = LocalContext.current
    var rig by remember { mutableStateOf<List<String>?>(null) }
    var heard by remember { mutableStateOf(0L) }
    var near by remember { mutableStateOf(true) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    DisposableEffect(Unit) {
        val l = MessageClient.OnMessageReceivedListener { m -> if (m.path == "/rig") { rig = String(m.data).split('|').takeIf { it.size == 4 }; heard = System.currentTimeMillis() } }
        val client = Wearable.getMessageClient(c)
        client.addListener(l)
        onDispose { client.removeListener(l) }
    }
    // Asked only while the page is in sight.
    LaunchedEffect(shown) { while (shown && isActive) { near = withContext(Dispatchers.IO) { Store.ask(c, "/rig") }; if (System.currentTimeMillis() - heard > 8000) rig = null; delay(1500) } }
    Title(tr("Трансивер"))
    val r = rig
    val hz = r?.get(0)?.toLongOrNull()
    if (r == null || hz == null) {
        Text(if (near) tr("Откройте QSO-LOG на телефоне и включите CAT.") else tr("Телефон не на связи."), fontSize = 13.sp, color = MUTED, textAlign = TextAlign.Center)
        return
    }
    Text(CatFormat.khz(hz), fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = if (r[3] == "true") Color(0xFFFF6B5E) else Color.White)
    Text(listOfNotNull(r[1].ifBlank { null }, r[2].toIntOrNull()?.let(CatFormat::sMeter)).joinToString(" · "), fontSize = 15.sp, color = MUTED)
    Spacer(Modifier.height(8.dp))
    fun band(d: String) { scope.launch(Dispatchers.IO) { Store.ask(c, "/band", d); delay(400); Store.ask(c, "/rig") } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { band("-") }, Modifier.size(46.dp), colors = ButtonDefaults.secondaryButtonColors()) { Text("−", fontSize = 22.sp) }
        Text(tr("диапазон"), fontSize = 12.sp, color = MUTED)
        Button(onClick = { band("+") }, Modifier.size(46.dp), colors = ButtonDefaults.secondaryButtonColors()) { Text("+", fontSize = 22.sp) }
    }
}

@Composable
private fun TimerPage(now: Long) {
    val c = LocalContext.current
    var on by remember { mutableStateOf(CallTimer.minutes(c)) }
    Title(tr("Назвать позывной"))
    if (on > 0) {
        val left = ((CallTimer.next(c) - now) / 1000).coerceAtLeast(0)
        Text("%d:%02d".format(left / 60, left % 60), fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(tr("вибрация каждые %s мин", on), fontSize = 12.sp, color = MUTED)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { CallTimer.stop(c); on = 0 }, Modifier.width(96.dp).height(40.dp), colors = ButtonDefaults.secondaryButtonColors()) { Text(tr("Стоп")) }
    } else {
        Text(tr("Часы завибрируют, когда пора назвать себя"), fontSize = 12.sp, color = MUTED, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 30).forEach { m -> Button(onClick = { CallTimer.start(c, m); on = m }, Modifier.size(46.dp)) { Text("$m", fontWeight = FontWeight.Bold) } }
        }
        Text(tr("минут"), Modifier.padding(top = 4.dp), fontSize = 11.sp, color = MUTED)
    }
}
