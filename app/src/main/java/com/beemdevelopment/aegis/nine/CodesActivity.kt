package com.beemdevelopment.aegis.nine

import android.content.Intent
import com.beemdevelopment.aegis.otp.HotpInfo
import com.beemdevelopment.aegis.vault.VaultEntry
import com.beemdevelopment.aegis.vault.VaultRepositoryException
import life.furrer.nine.core.ui.MenuItem
import java.util.UUID

/** A9's first screen: every account with its current code, ticking. OK copies the code, `#` opens
 *  the account, the `*` menu adds one. While the vault is locked (or not set up yet) it hands over
 *  to [UnlockActivity] or [SetupActivity] and comes back when they're done. */
class CodesActivity : ListScreen() {

    override val screenTitle = "Codes"
    override val tickMs = 1000L
    private var copiedKey: Any? = null

    override fun onResume() {
        val manager = A9.vaultManager(this)
        when {
            manager.isVaultInitNeeded -> {
                super.onResume()
                startActivity(Intent(this, SetupActivity::class.java))
                finish()
                return
            }
            !manager.isVaultLoaded -> {
                super.onResume()
                startActivity(Intent(this, UnlockActivity::class.java))
                finish()
                return
            }
        }
        super.onResume()
    }

    private fun entries(): List<VaultEntry> = A9.vault(this)?.let { A9.sorted(it.entries) } ?: emptyList()

    override fun buildRows(): List<Row> = entries().map { entry ->
        val info = entry.info
        val left = A9.secondsLeft(info)
        val code = A9.code(info)
        val detail = buildString {
            append(A9.label(entry))
            if (left != null) append(" · ${left}s")
            if (entry.uuid == copiedKey) append(" · copied")
        }
        Row(title = code, detail = detail, key = entry.uuid, big = true, dim = left != null && left <= 5)
    }

    override fun emptyText() = "No accounts yet.\n* → Scan a QR code or type a key."

    override fun hint(row: Row?): String =
        if (row == null) "* add · hold * settings" else "ok copy · # details · * menu"

    override fun onOk(row: Row?) {
        val entry = row?.key?.let { find(it as UUID) } ?: return
        val info = entry.info
        if (info is HotpInfo) {
            // A counter code is used up once it's read: the next one is the next counter.
            A9.vault(this)?.editEntry(entry) { e -> (e.info as HotpInfo).incrementCounter() }
            save()
        }
        A9.copy(this, A9.code(entry.info))
        copiedKey = entry.uuid
        refresh()
    }

    override fun onHash(row: Row?) {
        val uuid = row?.key as? UUID ?: return
        startActivity(EntryActivity.intent(this, uuid))
    }

    override fun onOpen(row: Row) = onHash(row)

    override fun menuItems(row: Row?): List<MenuItem> = buildList {
        add(MenuItem("Scan a QR code") { startActivity(Intent(this@CodesActivity, AddActivity::class.java).putExtra(AddActivity.EXTRA_SCAN, true)) })
        add(MenuItem("Type a key") { startActivity(Intent(this@CodesActivity, AddActivity::class.java)) })
        if (row != null) add(MenuItem("Details") { onHash(row) })
        add(MenuItem("Lock now") { lock() })
    }

    /** Back leaves A9 and, as in Aegis (Settings → Aegis's settings → auto-lock, on by default),
     *  locks the vault. Going home without Back leaves it open unless "on minimize" is set. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 && !menuSheet.isShown
        ) {
            val manager = A9.vaultManager(this)
            if (manager.isAutoLockEnabled(com.beemdevelopment.aegis.Preferences.AUTO_LOCK_ON_BACK_BUTTON)) manager.lock(false)
        }
        return super.dispatchKeyEvent(event)
    }

    private fun lock() {
        A9.vaultManager(this).lock(true)
        startActivity(Intent(this, UnlockActivity::class.java))
        finish()
    }

    private fun find(uuid: UUID): VaultEntry? = A9.vault(this)?.getEntryByUUID(uuid)

    private fun save() {
        try {
            A9.vaultManager(this).saveAndBackup()
        } catch (e: VaultRepositoryException) {
            hintBar.setText("couldn't save: ${e.message}")
        }
    }
}
