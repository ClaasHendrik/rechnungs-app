# Test findings – build 720 (0.9.7)

Raw findings from Claas's test rounds, recorded as reported (no triage yet).
Status: `offen` = recorded, not analysed; nothing fixed yet.

| # | Date | Device | Area | Finding | Status |
|---|------|--------|------|---------|--------|
| 1 | 07.12.2026 | Galaxy A13 (phone) | Navigation / Datensicherung | In the backup screen, tapping "Home" or any other bottom-bar item does nothing; only the top back arrow leaves the screen. Expected: bottom bar always works; where unsaved input would be lost, show a confirmation ("Verlassen ohne Speichern?") instead of blocking. | offen |
| 2 | 07.12.2026 | Galaxy A13 (phone) | Einstellungen (tabs Betrieb / App) | The settings screen with the tabs "Betrieb" / "App" has no back arrow in the top bar, so there is no visible way back to the previous options screen (screenshot: tab App, Startseite/Schrift/Daten). | offen |
