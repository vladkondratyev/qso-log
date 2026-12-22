package ru.r3xed.qsolog.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import ru.r3xed.qsolog.data.LatLon
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.data.Reference
import ru.r3xed.qsolog.tr

/**
 * Reference: amateur bands of the Russian Federation, Morse code (Latin and Cyrillic) and the spelling alphabets for
 * reading callsigns. Three tabs; the tables come from [Reference].
 */
@Composable
fun ReferenceScreen(onClose: () -> Unit, myPosition: LatLon? = null, start: Int = -1) {
    val x = LocalExtra.current
    // Opens on the band table; the keyboard keys come first in the row but matter only with a keyboard attached.
    var tab by rememberSaveable(start) { mutableIntStateOf(if (start in 0..10) start else 1) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад"), Modifier.size(30.dp))
            }
            Text(tr("Справка"), style = MaterialTheme.typography.headlineSmall)
        }
        // Eleven tabs: a row of pills that scrolls sideways; the chosen one is filled.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                tr("Клавиши"), tr("Частоты РФ"), tr("План и активность"), tr("Морзе"), tr("Фонетический алфавит"), tr("Коды"),
                tr("Уровни"), tr("Кабели"), tr("Антенны"), tr("Префиксы"), tr("Прохождение"),
            ).forEachIndexed { i, title ->
                val on = tab == i
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).padding(horizontal = 0.dp)
                        .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                        .selectable(selected = on, role = Role.Tab) { tab = i }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Column(
            // Each tab starts at its top.
            Modifier.weight(1f).verticalScroll(remember(tab) { ScrollState(0) }).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                0 -> {
                    RefNote(tr("Bluetooth- или USB-клавиатура: связи вводятся без касаний экрана. Этот же список открывается клавишей F1 или Ctrl+/."))
                    KeysList()
                }
                1 -> BandsTable()
                2 -> PlanTab()
                3 -> MorseTables()
                4 -> PhoneticTable()
                5 -> CodesTab()
                6 -> LevelsTab()
                7 -> CablesTab()
                8 -> AntennasTab()
                9 -> PrefixTab(myPosition)
                else -> PropagationTab()
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RefHeading(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted,
        letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun RefNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
}

@Composable
private fun BandsTable() {
    val x = LocalExtra.current
    RefNote(tr("Полосы частот любительской службы в Российской Федерации по решению ГКРЧ от 15.07.2010 № 10-07-01 (с изменениями)."))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.field)) {
        Reference.BANDS_RU.forEachIndexed { i, b ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(x.line))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
                Text(tr(b.name), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.width(76.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr(b.range), fontFamily = Mono, fontSize = 17.sp)
                    if (b.note.isNotEmpty()) Text(tr(b.note), style = MaterialTheme.typography.bodyMedium, color = x.muted)
                }
            }
        }
    }
    RefNote(
        tr("Мощность и разрешённые участки зависят от категории радиостанции (1–4). Диапазоны 630 м, 60 м и 6 м этим решением радиолюбителям РФ не выделены (по 6 м, 50,08–50,35 МГц, был проект СРР 2022 года). Проверяйте актуальную редакцию и условия для своей категории на srr.ru.")
    )
}

/** Dots and dashes drawn to proportion: a dot is a round mark, a dash three times as long. */
@Composable
private fun Signal(code: String) {
    val c = MaterialTheme.colorScheme.primary
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        code.forEach { s ->
            Box(Modifier.size(width = if (s == '.') 9.dp else 27.dp, height = 9.dp).clip(RoundedCornerShape(5.dp)).background(c))
        }
    }
}

/**
 * Morse signals in cells; a tap plays the signal. [chants]: the Russian learning chant under the letter, in grey;
 * [twins]: the Russian letter with the same signal, shown after it as "C/Ц".
 */
@Composable
private fun MorseGrid(items: List<Pair<String, String>>, perRow: Int = 2, chants: Map<String, String> = emptyMap(), twins: Map<String, String> = emptyMap()) {
    val x = LocalExtra.current
    var playing by remember { mutableStateOf<String?>(null) }
    items.chunked(perRow).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (ch, code) ->
                val chant = chants[ch]
                val twin = twins[ch]
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        // The cell lights up while its signal sounds.
                        .background(if (playing == ch) MaterialTheme.colorScheme.primaryContainer else x.field)
                        .clickable(onClickLabel = tr("Послушать")) { playing = ch; MorseSound.play(code) { if (playing == ch) playing = null } }
                        .padding(horizontal = 12.dp, vertical = if (chant != null) 8.dp else 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (twin.isNullOrEmpty()) Text(ch, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.width(44.dp))
                        else Text(
                            // The Russian twin after it, in grey: "C/Ц".
                            buildAnnotatedString {
                                append(ch)
                                withStyle(SpanStyle(color = x.muted)) { append("/$twin") }
                            },
                            fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(56.dp),
                        )
                        Signal(code)
                    }
                    // The chant under the whole cell: long ones fit.
                    if (chant != null) Text(
                        chant, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1, softWrap = false,
                        // In the narrow two-per-row cells the longest (Ъ "ТВЁР-ДЫЙ-не-МЯГ-КИЙ") is a little smaller, so it stays on one line.
                        fontSize = if (perRow > 1 && chant.length > 16) 11.sp else MaterialTheme.typography.bodySmall.fontSize,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MorseTables() {
    // The table, a text played in Morse, or the trainer: sending with a key, receiving by ear.
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Chips(listOf(tr("Таблица"), tr("Текст"), tr("Передача"), tr("Приём")), mode) { mode = it }
    when (mode) {
        1 -> { MorseTextPlayer(rememberMorseStore()); return }
        2 -> { MorseSendTrainer(rememberMorseStore()); return }
        3 -> { MorseReceiveTrainer(rememberMorseStore()); return }
    }
    RefNote(tr("Точка — короткий сигнал, тире — втрое длиннее. Пауза между знаками буквы — одна точка, между буквами — три, между словами — семь. Нажмите на знак, чтобы услышать его (тон 700 Гц, 18 слов в минуту)."))
    RefHeading(tr("Основное: международная азбука и цифры"))
    RefNote(tr("Это нужно для экзамена на категорию. После латинской буквы — русская с тем же сигналом (C/Ц, V/Ж, W/В). Под буквой — напев, по которому её учат: слог на каждый знак, долгие слоги (тире) заглавными."))
    MorseGrid(Reference.MORSE_LATIN, chants = Reference.MORSE_LATIN_CHANTS, twins = Reference.MORSE_RUSSIAN_TWIN)
    // Five elements: one per row, so a phone shows them whole.
    MorseGrid(Reference.MORSE_DIGITS, perRow = 1, chants = Reference.MORSE_CHANTS)
    RefHeading(tr("Дополнительно: русские буквы"))
    MorseGrid(Reference.MORSE_RUSSIAN_ONLY, chants = Reference.MORSE_CHANTS)
    RefNote(tr("У этих букв свои сигналы, в международной азбуке их нет; остальные русские буквы — в таблице выше. Ъ в эфире почти не встречается."))
    RefHeading(tr("Дополнительно: знаки и служебные сигналы"))
    MorseGrid(Reference.MORSE_SIGNS, perRow = 1, chants = Reference.MORSE_CHANTS)
    RefNote(tr("AR — конец передачи, SK — конец связи, KN — ответ только вызванной станции, = (BT) — раздел. Напевы цифр и точки — классические, у остальных знаков — запоминалки по тому же правилу: слог на знак, долгие слоги заглавными."))
}

@Composable
private fun PhoneticTable() {
    val x = LocalExtra.current
    RefNote(tr("Как передать голосом по буквам позывной, имя, QTH или любое слово: по международному (ICAO) алфавиту или по русской таблице, которой пользуются радиолюбители. Например, UA3DEMO: Ульяна, Анна, Тройка, Дмитрий, Елена, Михаил, Ольга."))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.field)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("", Modifier.width(44.dp))
            Text("ICAO", style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.weight(1f))
            Text(tr("По-русски"), style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.weight(1f))
        }
        (Reference.PHONETIC + Reference.PHONETIC_DIGITS).forEach { (ch, icao, ru) ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(x.line))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ch, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.width(44.dp))
                Text(icao, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text(ru, fontSize = 17.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}
