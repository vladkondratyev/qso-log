package ru.r3xed.qsolog.cat

import ru.r3xed.qsolog.cw.CwConfig
import ru.r3xed.qsolog.cw.CwLine
import ru.r3xed.qsolog.data.SettingsSync
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RigProfilesTest {
    private val hf = CatConfig(enabled = true, rig = "IC-736", civAddress = 0x40, baud = 1200, link = CatLinkType.SERIAL, device = "COM5", followMode = false)
    private val hfKey = CwConfig(enabled = true, device = "COM6", ptt = true, wpm = 28)
    private val vhf = CatConfig(enabled = true, rig = "IC-9700", civAddress = 0xA2, baud = 115200, link = CatLinkType.NETWORK, host = "192.0.2.7", port = 50001, lanUser = "demo", lanPassword = "secret")

    private fun two(): RigProfiles.State {
        val s = RigProfiles.State().added("b", "a", hf, hfKey)
        assertEquals("b", s.active)
        return s.synced(vhf, hfKey.copy(device = "COM9", line = CwLine.RTS, wpm = 20))
    }

    @Test
    fun switchingBringsTheRadioAndItsKeyButNotTheCommonSettings() {
        val s = two()
        val a = s.list.first { it.id == "a" }
        val cat = RigProfiles.cat(vhf.copy(sMeterToRst = true), a)
        assertEquals("IC-736", cat.rig)
        assertEquals(0x40, cat.civAddress)
        assertEquals(1200, cat.baud)
        assertEquals("COM5", cat.device)
        assertEquals("", cat.lanPassword)
        // Common to all the radios: on or off, what the card takes, the messages' speed.
        assertTrue(cat.enabled && cat.sMeterToRst && cat.followMode)
        val cw = RigProfiles.cw(hfKey.copy(wpm = 33, names = List(8) { "N$it" }), a)
        assertEquals("COM6", cw.device)
        assertEquals(33, cw.wpm)
        assertEquals("N1", cw.names[1])
    }

    @Test
    fun keptWithoutThePasswordInThePlainSettings() {
        val s = two()
        val text = RigProfiles.encode(s.list)
        assertFalse("secret" in text)
        val back = RigProfiles.decode(text, RigProfiles.passwords(s.list))
        assertEquals(s.list, back)
        assertEquals("secret", RigProfiles.cat(hf, back.first { it.id == "b" }).lanPassword)
        assertEquals(emptyList(), RigProfiles.decode("not json"))
        assertTrue(SettingsSync.isLocal("rig_profiles") && SettingsSync.isLocal("rig_profile") && SettingsSync.isLocal("rig_profile_passwords"))
    }

    @Test
    fun roundRenameRemove() {
        val s = two()
        assertEquals("a", assertNotNull(s.next()).id)
        assertEquals("УКВ", RigProfiles.name(assertNotNull(s.renamed("УКВ").current)))
        assertEquals("IC-736", RigProfiles.name(s.list.first()))
        assertEquals(s, s.removed("b"))
        assertEquals(RigProfiles.State(), s.copy(active = "a").removed("b"))
        assertEquals(null, RigProfiles.State().next())
    }
}
