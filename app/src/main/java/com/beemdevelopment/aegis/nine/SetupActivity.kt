package com.beemdevelopment.aegis.nine

import android.content.Intent
import android.os.Bundle
import com.beemdevelopment.aegis.crypto.CryptoUtils
import com.beemdevelopment.aegis.crypto.SCryptParameters
import com.beemdevelopment.aegis.vault.VaultFileCredentials
import com.beemdevelopment.aegis.vault.VaultRepositoryException
import com.beemdevelopment.aegis.vault.slots.PasswordSlot
import com.beemdevelopment.aegis.vault.slots.Slot
import life.furrer.nine.core.ui.MenuItem
import life.furrer.nine.core.ui.MenuSheet
import life.furrer.nine.core.util.Async

/** The first run: a new vault, protected by a password typed twice — as Aegis's intro does it, a
 *  password slot with Aegis's scrypt parameters holding a fresh master key. The Menu key offers a
 *  vault without encryption instead, after a question. */
class SetupActivity : PromptScreen() {

    override val heading = "A new vault"
    override val explanation: String
        get() = if (first == null) {
            "Choose a password for A9. It encrypts your codes; without it they can't be read, and it can't be recovered."
        } else {
            "Type the same password again."
        }
    override val secret = true
    override val hintText = "ok next · menu key: no password · ‹ delete / leave"
    private var first: CharArray? = null
    private lateinit var sheet: MenuSheet

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sheet = MenuSheet(this)
        addContentView(sheet, android.view.ViewGroup.LayoutParams(-1, -1))
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (sheet.interceptKeyEvent(event)) return true
        // `*` belongs to the keyboard while the field is focused (TG9's sign-in found this): the
        // choice without a password is on the Menu key.
        if (event.keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            if (event.action == android.view.KeyEvent.ACTION_UP) askNoPassword()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onSubmit(text: String) {
        if (text.isEmpty()) return
        val firstPassword = first
        if (firstPassword == null) {
            first = text.toCharArray()
            field.text.clear()
            recreateExplanation()
            showMessage("")
            return
        }
        if (!firstPassword.contentEquals(text.toCharArray())) {
            firstPassword.fill('\u0000')
            first = null
            field.text.clear()
            recreateExplanation()
            showMessage("The two didn't match. Choose the password again.")
            return
        }
        showMessage("Setting up the vault…")
        val password = firstPassword
        first = null
        Async.run({
            runCatching {
                val creds = VaultFileCredentials()
                val slot = PasswordSlot()
                val params = SCryptParameters(CryptoUtils.CRYPTO_SCRYPT_N, CryptoUtils.CRYPTO_SCRYPT_r, CryptoUtils.CRYPTO_SCRYPT_p, CryptoUtils.generateSalt())
                val key = slot.deriveKey(password, params)
                slot.setKey(creds.key, Slot.createEncryptCipher(key))
                creds.slots.add(slot)
                creds
            }
        }) { result ->
            password.fill('\u0000')
            result.fold(onSuccess = ::create, onFailure = { showMessage("Couldn't set up the vault: ${it.message}") })
        }
    }

    private fun askNoPassword() {
        sheet.confirm(
            "Keep the codes without a password? Anyone who gets the phone's files can read them.",
            yes = "No password",
            no = "Choose one",
        ) { create(null) }
    }

    private fun create(creds: VaultFileCredentials?) {
        try {
            A9.vaultManager(this).initNew(creds)
        } catch (e: VaultRepositoryException) {
            showMessage("Couldn't create the vault: ${e.message}")
            return
        }
        startActivity(Intent(this, CodesActivity::class.java))
        finish()
    }

    private fun recreateExplanation() {
        (message.parent as? android.view.ViewGroup)?.getChildAt(1)?.let { (it as? android.widget.TextView)?.text = explanation }
    }

    override fun onCancel() = finishAffinity()
}
