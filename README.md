# Klasörüm

Klasörüm is an Android app for organizing folders, notes, photos and documents locally on the device.

## My App Store publishing

- Store catalog: `dincer552/socialworst/app-catalog.json`
- Android package identity: `com.aistudio.klasorum.vzrkqm`
- Release asset: `klasor.apk`
- Signing profile ID: `klasor`
- Signing service: `https://signer.dinceryuksek.com`

GitHub Actions builds the release APK unsigned and submits it to the My App Store central signer with a short-lived GitHub OIDC token. The workflow never downloads or stores a JKS file or signing password in this repository.

### One-time key registration

Before the first signed release, open **My App Store → İMZALAMA** and enter:

- Repository: `https://github.com/dincer552/klasor`
- Key ID: `klasor`
- Package: `com.aistudio.klasorum.vzrkqm`
- Alias: `upload`

For the first registration, select the **existing Klasör AI Studio upload JKS** and enter its current password. Do not generate or substitute a new JKS if an earlier Klasör APK has already been installed; Android requires the same signing certificate for in-place updates. The Store keeps the key encrypted on the signing VM and links the GitHub repository to that key.

After registration, pushes to `main` build, sign, verify and publish `klasor.apk` automatically. The CI also compares the certificate against the latest release before publishing.
