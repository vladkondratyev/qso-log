package ru.r3xed.qsolog

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which inputs get the jacks warning: names as Windows, macOS and Linux give them. */
class SoundKindTest {
    @Test
    fun kinds() {
        val usb = listOf("Микрофон (USB Audio CODEC )" to "Direct Audio Device: DirectSound Capture", "Microphone (2- USB Audio CODEC)" to "", "USB Audio CODEC" to "", "USB PnP Sound Device" to "", "CODEC [plughw:1,0]" to "Direct Audio Device: USB Audio CODEC, USB Audio, USB Audio")
        usb.forEach { (n, d) -> assertEquals(SoundKind.USB, SoundKind.of(n, d), n) }
        listOf("BlackHole 2ch", "CABLE Output (VB-Audio Virtual Cable)", "Voicemeeter Out B1").forEach { assertEquals(SoundKind.VIRTUAL, SoundKind.of(it), it) }
        listOf("Line In (Realtek(R) Audio)", "Линейный вход (Realtek High Definition Audio)", "Лин. вход (Realtek)").forEach { assertEquals(SoundKind.LINE, SoundKind.of(it), it) }
        listOf("MacBook Air Microphone", "Микрофон (Realtek Audio)").forEach { assertEquals(SoundKind.MIC, SoundKind.of(it), it) }
        listOf("Default Audio Device", "PCH [plughw:0,0]", "Primary Sound Capture Driver").forEach { assertEquals(SoundKind.OTHER, SoundKind.of(it), it) }
    }
}
