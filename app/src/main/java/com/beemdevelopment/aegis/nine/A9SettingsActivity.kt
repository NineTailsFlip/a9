package com.beemdevelopment.aegis.nine

import android.content.Intent
import com.beemdevelopment.aegis.ui.PreferencesActivity
import life.furrer.nine.core.NineSurface
import life.furrer.nine.core.settings.NineSettingsActivity
import life.furrer.nine.core.settings.SettingsScreen

/** A9's Settings in the Nine look: the vault's state and locking it. Everything else about the
 *  vault — its password, automatic backups, importing from other authenticators, exporting — is
 *  Aegis's own settings screen, opened from here as it is. Theme, Backup (A9's own settings, not
 *  the codes) and About come from nine-core. */
class A9SettingsActivity : NineSettingsActivity() {

    override fun buildAppSections(screen: SettingsScreen, surface: NineSurface) {
        val manager = A9.vaultManager(this)
        screen.section("Vault") {
            action(
                label = "State",
                value = {
                    when {
                        manager.isVaultInitNeeded -> "not set up"
                        !manager.isVaultLoaded -> "locked"
                        manager.vault.isEncryptionEnabled -> "unlocked · encrypted · ${manager.vault.entries.size} accounts"
                        else -> "unlocked · NOT encrypted · ${manager.vault.entries.size} accounts"
                    }
                },
            ) {}
            action("Lock now") {
                if (manager.isVaultLoaded) manager.lock(true)
                finishAffinity()
                startActivity(Intent(this@A9SettingsActivity, UnlockActivity::class.java))
            }
            action("Password, backups, import, export", value = { "Aegis's settings" }) {
                startActivity(Intent(this@A9SettingsActivity, PreferencesActivity::class.java))
            }
        }
    }
}
