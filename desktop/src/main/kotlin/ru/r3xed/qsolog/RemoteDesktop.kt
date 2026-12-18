package ru.r3xed.qsolog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import ru.r3xed.qsolog.remote.Pcm
import ru.r3xed.qsolog.remote.Remote
import ru.r3xed.qsolog.remote.RemoteServer
import ru.r3xed.qsolog.remote.RemoteServerStatus

/** "Удалённая станция" on the computer: the radio's sound and CAT for the phone of the same home network. Off by default. */
class RemoteDesktop(private val state: AppState, private val prefs: Settings) {
    var on by mutableStateOf(prefs.text("remote_on") == "true"); private set
    var device by mutableStateOf(prefs.text("remote_input")); private set
    /** How [device] is wired, kept with it: on Linux only the description tells USB, and the input may be unplugged now. */
    var kind by mutableStateOf(SoundKind.entries.firstOrNull { it.name == prefs.text("remote_input_kind") } ?: SoundKind.of(device)); private set
    var code by mutableStateOf(prefs.text("remote_code")); private set
    var status by mutableStateOf<RemoteServerStatus>(RemoteServerStatus.Off); private set
    /** Why there is no sound; blank while it comes. */
    var soundError by mutableStateOf(""); private set
    /** The input's level, 0…1, a few times a second. */
    var level by mutableStateOf(0f); private set

    /** FT8 takes the same sound while both are on. */
    @Volatile var tap: ((FloatArray) -> Unit)? = null

    private var server: RemoteServer? = null
    private var input: SoundInput? = null

    fun toggle(v: Boolean) {
        on = v; prefs.putText("remote_on", v.toString())
        if (v && code.isBlank()) newCode() else restart()
    }

    /** Phones paired with the old code are let go. */
    fun newCode() { code = Remote.newCode(); prefs.putText("remote_code", code); restart() }

    fun changeDevice(d: SoundSource) {
        device = d.name; kind = d.kind
        prefs.putText("remote_input", d.name); prefs.putText("remote_input_kind", d.kind.name)
        restart()
    }

    /** The jacks warning was read for this input. */
    fun wiringKnown(d: SoundSource) = d.name in prefs.text("remote_wired_ok").split('\n')
    fun wiringRead(d: SoundSource) { if (!wiringKnown(d)) prefs.putText("remote_wired_ok", (prefs.text("remote_wired_ok").split('\n') + d.name).filter { it.isNotBlank() }.joinToString("\n")) }

    fun restart() {
        stop()
        if (!on) return
        lateinit var srv: RemoteServer
        srv = RemoteServer(
            Remote.DEFAULT_PORT, { code }, state.settings.myCall.ifBlank { "QSO-LOG" }, { state.catRig }, { state.remoteCommand(it) },
            { st -> state.scope.launch { if (server === srv) status = st } },
        )
        server = srv
        srv.start()
        // No input is taken by itself: the system's default is usually the microphone.
        if (device.isBlank()) { soundError = tr("выберите вход"); return }
        var peak = 0f; var frames = 0
        lateinit var inp: SoundInput
        inp = SoundInput(device, { f ->
            srv.sound(f)
            tap?.invoke(f)
            peak = maxOf(peak, Pcm.peak(f))
            if (++frames >= 10) { val p = peak; peak = 0f; frames = 0; state.scope.launch { if (input === inp) level = p } }
        }, { e -> state.scope.launch { if (input === inp) { soundError = e; if (e.isNotEmpty()) level = 0f } } })
        input = inp
        // The screenshots take no sound: the bar stands where it would with a live band.
        if (System.getProperty("qsolog.demo") == null) inp.start() else level = 0.55f
    }

    fun stop() {
        server?.stop(); server = null; input?.stop(); input = null
        status = RemoteServerStatus.Off; level = 0f; soundError = ""
    }
}
