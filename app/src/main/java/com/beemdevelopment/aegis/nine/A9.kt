package com.beemdevelopment.aegis.nine

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import com.beemdevelopment.aegis.otp.HotpInfo
import com.beemdevelopment.aegis.otp.OtpInfo
import com.beemdevelopment.aegis.otp.SteamInfo
import com.beemdevelopment.aegis.otp.TotpInfo
import com.beemdevelopment.aegis.vault.VaultEntry
import com.beemdevelopment.aegis.vault.VaultManager
import com.beemdevelopment.aegis.vault.VaultRepository
import dagger.hilt.android.EntryPointAccessors
import life.furrer.nine.core.KeyHelp
import life.furrer.nine.core.NineApp
import life.furrer.nine.core.NineSurface

/** A9's way into Aegis: the vault and how a code reads on 9 keys. Everything that keeps the codes
 *  safe — the vault file, its encryption, the password slots, backups, importers — is Aegis's,
 *  unchanged; A9 only draws it in the Nine look. */
object A9 {

    fun vaultManager(context: Context): VaultManager =
        EntryPointAccessors.fromApplication(context.applicationContext, NineEntryPoint::class.java).vaultManager()

    /** The loaded vault, or null while it's locked (or not set up yet). */
    fun vault(context: Context): VaultRepository? =
        vaultManager(context).let { if (it.isVaultLoaded) it.vault else null }

    /** Entries as the list shows them: favourites first, then by issuer and name. */
    fun sorted(entries: Collection<VaultEntry>): List<VaultEntry> =
        entries.sortedWith(
            compareByDescending<VaultEntry> { it.isFavorite }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.issuer.orEmpty() }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() },
        )

    /** "Issuer · account", or whichever of the two there is. */
    fun label(entry: VaultEntry): String =
        listOf(entry.issuer, entry.name).filter { !it.isNullOrBlank() }.joinToString(" · ").ifEmpty { "(no name)" }

    /** The current code, grouped for reading aloud: "123 456", "1234 5678", Steam's 5 as they are. */
    fun code(info: OtpInfo): String {
        val raw = try {
            info.otp
        } catch (e: Exception) {
            return "error"
        }
        return group(raw, info !is SteamInfo)
    }

    internal fun group(code: String, split: Boolean): String {
        if (!split || code.length < 6) return code
        val half = (code.length + 1) / 2
        return code.substring(0, half) + " " + code.substring(half)
    }

    /** Seconds until a time-based code changes, or null for a counter-based one. */
    fun secondsLeft(info: OtpInfo): Int? =
        (info as? TotpInfo)?.let { ((it.millisTillNextRotation + 999) / 1000).toInt() }

    fun isCounter(info: OtpInfo): Boolean = info is HotpInfo

    /** Puts a code on the clipboard, marked sensitive so Android doesn't show it in its preview. */
    fun copy(context: Context, code: String) {
        val clip = ClipData.newPlainText("code", code.replace(" ", ""))
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    val app = NineApp(
        id = "a9",
        name = "A9",
        tagline = "Two-factor codes on 9 keys",
        settingsActivity = A9SettingsActivity::class.java,
        websiteUrl = "https://github.com/NineTailsFlip/a9",
        sourceUrl = "https://github.com/NineTailsFlip/a9",
        trackerUrl = "https://github.com/NineTailsFlip/a9/issues",
        surfaces = listOf(
            NineSurface(
                id = "",
                name = "Codes",
                introText = """
                    A9 keeps your two-factor codes — the six digits a site asks for after your
                    password. It's Aegis (an open-source authenticator) in the Nine look: the same
                    encrypted vault, backups and imports, on 9 keys.

                    The list shows every account with its current code and how many seconds it has
                    left. OK copies the selected code; paste it where it's asked for.

                    Add an account from the * menu: scan its QR code with the camera, or type the
                    key the site shows instead.
                """.trimIndent(),
                keyMap = listOf(
                    KeyHelp("OK", "Copy the selected code"),
                    KeyHelp("#", "Details: edit, delete, favourite"),
                    KeyHelp("Up / Down", "Move; Left / Right a page"),
                    KeyHelp("*", "Menu: add, lock"),
                    KeyHelp("Hold *", "Settings"),
                    KeyHelp("Back", "Leave (the vault locks)"),
                ),
            ),
        ),
    )
}
