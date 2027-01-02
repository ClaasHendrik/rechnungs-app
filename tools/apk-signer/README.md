# Kontor-Signierwerkzeug

Signs Kontor and its extra apps (Belege, Scanner, Zeiten, Einkauf & Lager, Termine) – one key for all (Claas, 19.12.2026).

Small desktop tool (Java 17+, Swing) for Claas: signs the unsigned Kontor release APK with the release key,
which stays on Claas's computer only (decision 04.12.2026, "safer option"). See the German user guide
`CHC-KON-Signierwerkzeug-Anleitung-*.txt` handed over with the JAR.

- Checks before signing: package is one of the six apps (`de.chc.rechnung`, `.belege`, `.scanner`, `.zeiten`, `.einkauf`, `.termine`; list in `KontorSigner.java`), build is not debuggable; refuses otherwise.
- Signs with apksig (v2 + v3; minSdk 26), writes `…-unsigniert.apk` → `….apk` next to the input, never overwrites the input.
- Verifies the result with `ApkVerifier` and checks the certificate is the one from the key file.
- Also signs a bundle for the Play Store (`…-unsigniert.aab` → `….aab`; trial, 02.01.2027): same checks, classic JAR signature only, every entry is
  checked afterwards. With Play App Signing this signature is the *upload* signature; see the page in the storage area.
  A bundle counts as a debug build unless its "debuggable" is missing or "false".
- APK: remembers the certificate SHA-256 of the first key used (java.util.prefs) and warns loudly on a different key.
- Bundle: remembers its key on its own (the last one used) and only adds a calm note on a different one; the two never mix, because the phones
  get the app signing key chosen at Google, not the key used here.
- Test mode without window: `java -jar Kontor-Signierwerkzeug.jar --cli <apk> <keyfile> <password>`.

**A new app joins the suite:** add its package to `KONTOR_APPS` in `KontorSigner.java`, build the tool, test it with a release build of every app and a
throwaway key, and hand over the new version with that app's first build (Termine was missing in version 2 because this step was skipped).

Build: `./build.sh /opt/android-sdk/build-tools/36.0.0/lib/apksigner.jar` → `out/Kontor-Signierwerkzeug.jar`.
No key material belongs in this directory or the repository.
