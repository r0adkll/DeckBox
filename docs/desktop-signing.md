# Signing the macOS desktop app

`scripts/setup-desktop-signing` sets a Mac up to build a desktop app that is signed with a Developer ID certificate and notarised by Apple, using Compose Multiplatform's own packaging. It is for the maintainer ([#495](https://github.com/r0adkll/DeckBox/issues/495)). Nobody else needs it: without it, every build is unsigned and works as before.

The signed path is **untested** until the maintainer has run the wizard with real credentials.

## Running it

```bash
scripts/setup-desktop-signing             # the guided set-up, safe to re-run
scripts/setup-desktop-signing --check     # report what is set up, change nothing
scripts/setup-desktop-signing --dry-run   # walk every step, change nothing
scripts/setup-desktop-signing --verify    # only the build, signature and notarisation checks
```

`--check` and `--dry-run` hide names and ids, so their output can be pasted into an issue. The guided run and `--verify` show them.

| Step | What happens |
|---|---|
| 1. Apple's tools | Checks for `codesign`, `notarytool` and `stapler`. Installs nothing. |
| 2. Certificate | Finds a Developer ID Application identity, or walks you through creating one. |
| 3. Notarisation credentials | Runs `xcrun notarytool store-credentials`, which asks for the credentials itself and keeps them in the login keychain. |
| 4. Gradle | Shows the three lines below, then writes them if you agree. |
| 5. Check | Offers to build, check the signature, and notarise. Each part asks first. |

**It never asks for a secret.** Passwords and keys go into Apple's tools and websites only. Never paste one into the wizard's own prompts, a chat, an issue or a pull request.

## What it writes

One file, `gradle.properties` in the Gradle user home (`~/.gradle` unless `GRADLE_USER_HOME` is set). It first copies the file to `gradle.properties.deckbox-backup-<date>` beside it, readable only by you. No other line changes. The backup holds everything the original did, including any keys, so delete it once a build works.

| Property | Read by | Effect |
|---|---|---|
| `deckbox.desktop.signing.identity` | `desktopApp/build.gradle.kts` | Signs every macOS desktop package with this identity |
| `deckbox.desktop.notarization.teamId` | `desktopApp/build.gradle.kts` | Enables the notarisation block, used only by `notarizeDmg` |
| `deckbox.desktop.notarization.keychainProfile` | the wizard | Names the `notarytool` profile to notarise with |

The names are DeckBox's own. The Compose plugin's `compose.desktop.mac.sign` would also turn signing on for every other Compose project on the same Mac.

To sign single builds instead, save nothing and pass `-Pdeckbox.desktop.signing.identity="..."` to Gradle.

## Notarising

The wizard notarises with `notarytool` and the keychain profile:

```bash
xcrun notarytool submit <dmg> --keychain-profile <profile> --wait
xcrun stapler staple <dmg>
```

It does not use the plugin's `notarizeDmg` task, because that task cannot read a keychain profile, in 1.6.11 or in 1.13.0. It needs the password itself. For CI, `notarizeDmg` works when `deckbox.desktop.notarization.teamId` is set and these environment variables are present: `DECKBOX_NOTARIZATION_APPLE_ID` and `DECKBOX_NOTARIZATION_PASSWORD` (an app-specific password).

The plugin signs the app but not the disk image around it, so check the app with `codesign` and `spctl`, and the disk image with `stapler validate`.

## Afterwards: the Keychain check

A signed build is a means to an end: the macOS Keychain store has to be able to read its own item back. That check needs the store to exist and is issue [#498](https://github.com/r0adkll/DeckBox/issues/498). In short: save a key in a signed, notarised build, restart it, install a second signed build over it, and confirm the key is still read and whether macOS asks for permission. The full list is in [design 0005, Appendix C](design/0005-settings.md#appendix-c-desktop-key-storage).

macOS ties the item to the signing identity and to the bundle identifier, `app.deckbox`. Changing either can lock the app out of a key it saved earlier.

## Undoing it

1. Delete the three `deckbox.desktop.*` lines from the user-level `gradle.properties`. Builds are unsigned again.
2. Delete the backups beside it.
3. In Keychain Access, search for `com.apple.gke.notary.tool` and delete the item for the profile.
4. Revoke the app-specific password at <https://account.apple.com>, or the API key in App Store Connect.

Leave the certificate alone unless its private key has leaked. Revoking it affects every app signed with it.

## CI

**No workflow builds signed releases, and the wizard sets nothing on GitHub.** A future one would need these repository secrets. The names are suggestions.

| Secret | What it is |
|---|---|
| `MACOS_CERTIFICATE_P12_BASE64` | The certificate and private key, exported from Keychain Access as a password-protected `.p12`, then base64 encoded |
| `MACOS_CERTIFICATE_PASSWORD` | The password chosen for that export |
| `MACOS_KEYCHAIN_PASSWORD` | Any random string, for the runner's temporary keychain |
| `MACOS_SIGNING_IDENTITY` | The value of `deckbox.desktop.signing.identity` |
| `APPLE_TEAM_ID` | The team id |
| `APPLE_ID` | The Apple Account email, passed as `DECKBOX_NOTARIZATION_APPLE_ID` |
| `APPLE_APP_SPECIFIC_PASSWORD` | An app-specific password made for CI, passed as `DECKBOX_NOTARIZATION_PASSWORD` |

To create them:

1. In Keychain Access > My Certificates, right-click the Developer ID Application certificate and export it as a `.p12`, outside the repository.
2. Set it without printing it: `base64 -i <file>.p12 | gh secret set MACOS_CERTIFICATE_P12_BASE64`
3. Set each of the others with `gh secret set <NAME>`, which prompts for the value. Do not use `--body`, which leaves the value in your shell history.
4. Delete the `.p12`, or move it to a password manager.

The workflow would import the certificate into a temporary keychain, as in [GitHub's guide](https://docs.github.com/en/actions/how-tos/deploy/deploy-to-third-party-platforms/sign-xcode-applications).

## At the Compose Multiplatform 1.13 upgrade

The signing and notarisation properties and the `packageDmg` and `notarizeDmg` tasks are the same in 1.6.11 and 1.13.0, so the build file should need no change. Do these:

- Set `JDK_VERSION` in the wizard to the new toolchain version. The JDK that runs Gradle is the one bundled in the app.
- Version 1.6.11 cannot match a certificate whose name has non-ASCII characters, and the wizard stops if it finds one. Version 1.13.0 can. Lift that check (`is_plain`), and escape the name as `\uXXXX` when writing it to `gradle.properties`.
- Build, notarise and repeat the Keychain check once.

## Sources

- [Signing and notarizing distributions for macOS](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Signing_and_notarization_on_macOS/README.md) (JetBrains)
- [Native distributions](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) (JetBrains, Gradle DSL reference)
- [Customizing the notarization workflow](https://developer.apple.com/documentation/security/customizing-the-notarization-workflow) (Apple)
- [Create Developer ID certificates](https://developer.apple.com/help/account/certificates/create-developer-id-certificates/) (Apple)
