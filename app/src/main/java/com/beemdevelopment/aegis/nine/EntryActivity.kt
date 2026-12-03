package com.beemdevelopment.aegis.nine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import com.beemdevelopment.aegis.encoding.Base32
import com.beemdevelopment.aegis.otp.HotpInfo
import com.beemdevelopment.aegis.otp.TotpInfo
import com.beemdevelopment.aegis.vault.VaultEntry
import com.beemdevelopment.aegis.vault.VaultRepositoryException
import life.furrer.nine.core.ui.MenuItem
import java.util.UUID

/** One account: its code, its issuer and name (OK changes them), favourite (pinned to the top),
 *  the key (shown only when asked), deleting it after a question. Kept off screenshots: the key
 *  and the code are on it. */
class EntryActivity : ListScreen() {

    override val screenTitle = "Account"
    override val tickMs = 1000L
    private var showKey = false
    private var editing: String? = null

    private val uuid: UUID by lazy { intent.getSerializableExtra(EXTRA_UUID, UUID::class.java)!! }
    private fun entry(): VaultEntry? = A9.vault(this)?.let { if (it.hasEntryByUUID(uuid)) it.getEntryByUUID(uuid) else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onResume() {
        super.onResume()
        if (entry() == null) finish()  // locked meanwhile, or deleted
    }

    override fun buildRows(): List<Row> {
        val entry = entry() ?: return emptyList()
        val info = entry.info
        val left = A9.secondsLeft(info)
        return buildList {
            add(Row(A9.code(info), if (left != null) "changes in ${left}s" else "counter ${(info as HotpInfo).counter}", ROW_CODE, big = true))
            add(Row("Issuer", entry.issuer.orEmpty().ifEmpty { "—" }, ROW_ISSUER))
            add(Row("Account", entry.name.orEmpty().ifEmpty { "—" }, ROW_ACCOUNT))
            add(Row("Favourite", if (entry.isFavorite) "yes, at the top of the list" else "no", ROW_FAVOURITE))
            val kind = if (info is TotpInfo) "time, every ${info.period} s" else "counter"
            add(Row("Type", "$kind · ${info.digits} digits · ${info.getAlgorithm(false)}", ROW_TYPE, dim = true))
            add(Row("Key", if (showKey) Base32.encode(info.secret).chunked(4).joinToString(" ") else "hidden · OK shows it", ROW_KEY))
            add(Row("Delete", "", ROW_DELETE))
        }
    }

    override fun hint(row: Row?): String = when (row?.key) {
        ROW_CODE -> "ok copy · ‹ back"
        ROW_DELETE -> "ok delete · ‹ back"
        ROW_TYPE -> "‹ back"
        else -> "ok change · ‹ back"
    }

    override fun onOk(row: Row?) {
        val entry = entry() ?: return
        when (row?.key) {
            ROW_CODE -> {
                A9.copy(this, A9.code(entry.info))
                hintBar.setText("copied · ‹ back")
                return
            }
            ROW_ISSUER -> edit(ROW_ISSUER, "Issuer", entry.issuer.orEmpty())
            ROW_ACCOUNT -> edit(ROW_ACCOUNT, "Account", entry.name.orEmpty())
            ROW_FAVOURITE -> change { it.setIsFavorite(!it.isFavorite) }
            ROW_KEY -> showKey = !showKey
            ROW_DELETE -> menuSheet.confirm("Delete ${A9.label(entry)}? Its codes are gone unless a backup has it.", yes = "Delete", no = "Keep") {
                A9.vault(this)?.removeEntry(entry)
                save()
                finish()
            }
        }
        refresh()
    }

    private fun edit(row: String, title: String, text: String) {
        editing = row
        @Suppress("DEPRECATION")
        startActivityForResult(PromptActivity.intent(this, title, text), REQUEST_PROMPT)
    }

    @Deprecated("Activity results, as NineActivity is a plain Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val text = data?.getStringExtra(PromptActivity.EXTRA_TEXT)
        if (requestCode == REQUEST_PROMPT && resultCode == RESULT_OK && text != null) {
            when (editing) {
                ROW_ISSUER -> change { it.issuer = text }
                ROW_ACCOUNT -> change { it.name = text }
            }
        }
        editing = null
        refresh()
    }

    private fun change(edit: (VaultEntry) -> Unit) {
        val entry = entry() ?: return
        A9.vault(this)?.editEntry(entry) { edit(it) }
        save()
    }

    private fun save() {
        try {
            A9.vaultManager(this).saveAndBackup()
        } catch (e: VaultRepositoryException) {
            hintBar.setText("couldn't save: ${e.message}")
        }
    }

    override fun menuItems(row: Row?): List<MenuItem> = emptyList()

    companion object {
        private const val EXTRA_UUID = "uuid"
        private const val REQUEST_PROMPT = 1
        private const val ROW_CODE = "code"
        private const val ROW_ISSUER = "issuer"
        private const val ROW_ACCOUNT = "account"
        private const val ROW_FAVOURITE = "favourite"
        private const val ROW_TYPE = "type"
        private const val ROW_KEY = "key"
        private const val ROW_DELETE = "delete"

        fun intent(context: Context, uuid: UUID): Intent = Intent(context, EntryActivity::class.java).putExtra(EXTRA_UUID, uuid)
    }
}
