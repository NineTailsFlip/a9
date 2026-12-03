package com.beemdevelopment.aegis.nine

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import com.beemdevelopment.aegis.encoding.Base32
import com.beemdevelopment.aegis.otp.GoogleAuthInfo
import com.beemdevelopment.aegis.otp.HotpInfo
import com.beemdevelopment.aegis.otp.OtpInfo
import com.beemdevelopment.aegis.otp.TotpInfo
import com.beemdevelopment.aegis.ui.ScannerActivity
import com.beemdevelopment.aegis.vault.VaultEntry
import com.beemdevelopment.aegis.vault.VaultRepositoryException
import life.furrer.nine.core.ui.MenuItem

/** Adding an account: scanned from its QR code (Aegis's scanner, with the camera), from an
 *  `otpauth://` link on the clipboard, or typed — issuer, account, the key the site shows, and
 *  the rare settings most sites leave at 6 digits / 30 s / SHA1. */
class AddActivity : ListScreen() {

    override val screenTitle = "Add an account"
    private var issuer = ""
    private var account = ""
    private var key = ""
    private var counterBased = false
    private var digits = OtpInfo.DEFAULT_DIGITS
    private var period = TotpInfo.DEFAULT_PERIOD
    private var algorithm = OtpInfo.DEFAULT_ALGORITHM
    private var editing: String? = null

    @Deprecated("Activity results, as NineActivity is a plain Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_SCAN -> {
                @Suppress("UNCHECKED_CAST", "DEPRECATION")
                val entries = data?.getSerializableExtra("entries") as? ArrayList<VaultEntry>
                if (resultCode == RESULT_OK && !entries.isNullOrEmpty()) addAll(entries) else if (intent.getBooleanExtra(EXTRA_SCAN, false)) finish()
            }
            REQUEST_PROMPT -> {
                val text = data?.getStringExtra(PromptActivity.EXTRA_TEXT)
                if (resultCode == RESULT_OK && text != null) {
                    when (editing) {
                        ROW_ISSUER -> issuer = text
                        ROW_ACCOUNT -> account = text
                        ROW_KEY -> key = text.replace(" ", "").uppercase()
                    }
                }
                editing = null
                refresh()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_SCAN, false)) startScan()
    }

    @Suppress("DEPRECATION")
    private fun startScan() = startActivityForResult(Intent(this, ScannerActivity::class.java), REQUEST_SCAN)

    override fun buildRows(): List<Row> = buildList {
        add(Row("Issuer", issuer.ifEmpty { "the site or service" }, ROW_ISSUER, dim = issuer.isEmpty()))
        add(Row("Account", account.ifEmpty { "your name or e-mail there" }, ROW_ACCOUNT, dim = account.isEmpty()))
        add(Row("Key", if (key.isEmpty()) "the code the site shows instead of the QR" else key.chunked(4).joinToString(" "), ROW_KEY, dim = key.isEmpty()))
        add(Row("Type", if (counterBased) "counter (HOTP)" else "time (TOTP)", ROW_TYPE))
        add(Row("Digits", digits.toString(), ROW_DIGITS))
        if (!counterBased) add(Row("Every", "$period s", ROW_PERIOD))
        add(Row("Algorithm", algorithm, ROW_ALGORITHM))
        add(Row("Add", "", ROW_ADD))
    }

    override fun hint(row: Row?): String = when (row?.key) {
        ROW_TYPE, ROW_DIGITS, ROW_PERIOD, ROW_ALGORITHM -> "ok change · * scan / paste · ‹ cancel"
        ROW_ADD -> "ok add · ‹ cancel"
        else -> "ok type · * scan / paste · ‹ cancel"
    }

    override fun onOk(row: Row?) {
        when (row?.key) {
            ROW_ISSUER -> edit(ROW_ISSUER, "Issuer", issuer)
            ROW_ACCOUNT -> edit(ROW_ACCOUNT, "Account", account)
            ROW_KEY -> edit(ROW_KEY, "Key", key, "Letters A–Z and digits 2–7, as the site shows them; spaces don't matter.", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
            ROW_TYPE -> counterBased = !counterBased
            ROW_DIGITS -> digits = cycle(listOf(6, 7, 8), digits)
            ROW_PERIOD -> period = cycle(listOf(30, 60, 15), period)
            ROW_ALGORITHM -> algorithm = cycle(listOf("SHA1", "SHA256", "SHA512"), algorithm)
            ROW_ADD -> addTyped()
        }
        refresh()
    }

    private fun <T> cycle(options: List<T>, current: T): T = options[(options.indexOf(current) + 1) % options.size]

    private fun edit(row: String, title: String, text: String, explanation: String = "", inputType: Int? = null) {
        editing = row
        @Suppress("DEPRECATION")
        startActivityForResult(PromptActivity.intent(this, title, text, explanation, inputType), REQUEST_PROMPT)
    }

    override fun menuItems(row: Row?): List<MenuItem> = listOf(
        MenuItem("Scan a QR code") { startScan() },
        MenuItem("Paste an otpauth:// link") { pasteLink() },
    )

    private fun pasteLink() {
        val text = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        if (text.isNullOrEmpty() || !text.startsWith("otpauth://")) {
            hintBar.setText("no otpauth:// link on the clipboard")
            return
        }
        try {
            addAll(listOf(VaultEntry(GoogleAuthInfo.parseUri(text))))
        } catch (e: Exception) {
            hintBar.setText("not a link A9 understands")
        }
    }

    private fun addTyped() {
        if (key.isEmpty()) {
            hintBar.setText("type the key first")
            return
        }
        val info = try {
            val secret = Base32.decode(key)
            if (counterBased) HotpInfo(secret, algorithm, digits, HotpInfo.DEFAULT_COUNTER.toLong()) else TotpInfo(secret, algorithm, digits, period)
        } catch (e: Exception) {
            hintBar.setText("that key isn't valid (A–Z, 2–7)")
            return
        }
        addAll(listOf(VaultEntry(info, account, issuer)))
    }

    private fun addAll(entries: List<VaultEntry>) {
        val vault = A9.vault(this) ?: return finish()
        entries.forEach { vault.addEntry(it) }
        try {
            A9.vaultManager(this).saveAndBackup()
        } catch (e: VaultRepositoryException) {
            hintBar.setText("couldn't save: ${e.message}")
            return
        }
        finish()
    }

    companion object {
        const val EXTRA_SCAN = "scan"
        private const val REQUEST_SCAN = 1
        private const val REQUEST_PROMPT = 2
        private const val ROW_ISSUER = "issuer"
        private const val ROW_ACCOUNT = "account"
        private const val ROW_KEY = "key"
        private const val ROW_TYPE = "type"
        private const val ROW_DIGITS = "digits"
        private const val ROW_PERIOD = "period"
        private const val ROW_ALGORITHM = "algorithm"
        private const val ROW_ADD = "add"
    }
}
