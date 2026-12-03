# A9 — Two-factor codes on 9 keys

The codes a site asks for after your password (TOTP/HOTP), for Android phones with a keypad and no
touchscreen. A9 is [Aegis Authenticator](https://github.com/beemdevelopment/Aegis) in the look of
NineTailsFlip's Nine apps: Aegis's encrypted vault, backups and imports, with its own screens on 9 keys.

## Features

- **Codes**: every account with its current code, grouped for reading ("123 456"), and the
  seconds it has left. OK copies the code (marked sensitive, so Android doesn't preview it).
- **Accounts**: scan a QR code with the camera (Aegis's scanner), paste an `otpauth://` link, or
  type the key the site shows. Time-based (TOTP) and counter-based (HOTP), 6–8 digits, SHA1/256/512.
- **Details** (`#`): rename the issuer or account, favourite (pinned to the top), show the key, delete.
- **The vault is Aegis's**: encrypted with a password (scrypt + AES-GCM), locked when A9 leaves the
  screen or the screen goes off; the same file format, so Aegis's backups and exports read in Aegis
  and back. Aegis's own settings screen stays for what A9 doesn't redo: changing the password,
  automatic backups, importing from other authenticators, exporting.
- Updates come through the phone's Settings → Updates.

## Keys

| Key | What it does |
|---|---|
| OK | Copy the selected code |
| `#` | The account's details |
| Up / Down, Left / Right | Move, a page |
| `*` | Menu: scan a QR code, type a key, lock now |
| Hold `*` | Settings |
| Back | Leave; the vault locks |

On the password screens, the Menu key offers a vault without a password (`*` belongs to the keyboard there).

## Building

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Gradle needs JDK 17–21. `nine-core/` is a git submodule (`git submodule update --init`). A9 builds
with Aegis's toolchain (AGP 8.10, Kotlin 2.1); its root build declares every plugin in the
`plugins` block so nine-core's Kotlin modules resolve against the same Kotlin plugin.

CI (`.github/workflows/build.yml`) tests, and on a tag `v<versionName>` publishes a release signed
with NineTailsFlip's release key and an `update.json`. A9 is a fork, so start it by hand:
`gh workflow run build.yml -R NineTailsFlip/a9 --ref v<version>`.

## Project structure

| Path | What's there |
|---|---|
| `app/src/main/java/com/beemdevelopment/aegis/nine/` | A9: `CodesActivity` (first screen), `UnlockActivity`, `SetupActivity`, `AddActivity`, `EntryActivity`, `PromptActivity`, `A9SettingsActivity`, `NineEntryPoint` (Hilt access from Kotlin) |
| `app/src/main/java/com/beemdevelopment/aegis/` | Aegis, unchanged except the Application (Nine's setup) and the build (app id, signing) |
| `nine-core/` | The Nine suite's UI |

The Java package stays Aegis's so changes from upstream merge: `git fetch upstream && git merge upstream/master`.

## License

GPL-3.0, as Aegis. Aegis is © Beem Development and its contributors; its original README is
[README.aegis.md](README.aegis.md).
