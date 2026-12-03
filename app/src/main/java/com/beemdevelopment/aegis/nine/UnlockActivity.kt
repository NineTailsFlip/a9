package com.beemdevelopment.aegis.nine

import android.content.Intent
import android.os.Bundle
import com.beemdevelopment.aegis.ui.tasks.PasswordSlotDecryptTask
import com.beemdevelopment.aegis.vault.VaultFile
import com.beemdevelopment.aegis.vault.VaultFileCredentials
import com.beemdevelopment.aegis.vault.VaultRepository
import com.beemdevelopment.aegis.vault.VaultRepositoryException
import com.beemdevelopment.aegis.vault.slots.PasswordSlot
import life.furrer.nine.core.util.Async

/** The vault's password, the way Aegis checks it: the password's key opens one of the vault's
 *  password slots (scrypt, so it takes a second), whose master key decrypts the vault. A vault
 *  without encryption opens straight away. Back leaves A9. */
class UnlockActivity : PromptScreen() {

    override val heading = "A9 is locked"
    override val explanation = "Type the vault's password."
    override val secret = true
    override val hintText = "ok unlock · ‹ delete / leave"
    private var vaultFile: VaultFile? = null
    private var working = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = A9.vaultManager(this)
        if (manager.isVaultLoaded) return done()
        val file = try {
            VaultRepository.readVaultFile(this)
        } catch (e: VaultRepositoryException) {
            showMessage("Couldn't read the vault: ${e.message}")
            return
        }
        vaultFile = file
        if (!file.isEncrypted) {
            try {
                manager.loadFrom(file)
                done()
            } catch (e: VaultRepositoryException) {
                showMessage("Couldn't open the vault: ${e.message}")
            }
        }
    }

    override fun onSubmit(text: String) {
        val file = vaultFile ?: return
        if (working || text.isEmpty()) return
        working = true
        showMessage("Unlocking…")
        val slots = file.header.slots
        val passwordSlots = slots.findAll(PasswordSlot::class.java)
        val password = text.toCharArray()
        // A slot that's corrupt (not a wrong password) throws; it reads as "wrong" here, and Aegis's
        // own screen (Settings → Aegis's settings) can tell the two apart.
        Async.run({ runCatching { PasswordSlotDecryptTask.decrypt(passwordSlots, password) }.getOrNull() }) { result ->
            password.fill('\u0000')
            working = false
            if (result == null) {
                field.text.clear()
                showMessage("Wrong password.")
                return@run
            }
            try {
                A9.vaultManager(this).loadFrom(file, VaultFileCredentials(result.key, slots))
                if (result.isSlotRepaired) A9.vaultManager(this).saveAndBackup()
                done()
            } catch (e: VaultRepositoryException) {
                showMessage("The vault couldn't be decrypted: ${e.message}")
            }
        }
    }

    override fun onCancel() = finishAffinity()

    private fun done() {
        startActivity(Intent(this, CodesActivity::class.java))
        finish()
    }
}
