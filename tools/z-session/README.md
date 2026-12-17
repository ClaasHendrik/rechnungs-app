# Helper scripts of the module session (Z)

Kept in the repo so nothing lives only in a session (mailbox #10, 17.12.2026).

| File | What it does |
|---|---|
| `android-sdk-setup.sh` | `bash android-sdk-setup.sh <folder>` – installs the Android command-line tools, platform 36 and build-tools into `/opt/android-sdk`, writes `<folder>/repo/local.properties` and points Gradle at a Maven mirror; once per fresh cloud container. |
| `shot.js` | `node shot.js <page.html> <out-prefix>` – full-page screenshots of an HTML page at 1280 px and 420 px (Playwright). |
| `handwerk-pdf.js` | `node handwerk-pdf.js <folder>` – prints `<folder>/index.html` to an A4 landscape PDF (made `docs/planung/handwerk-zahlen.pdf`). |

The pages they made are in `docs/planung/`: roll-out timeline, competitor prices, trade statistics.
