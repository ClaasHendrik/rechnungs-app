# Test findings – build 720 (0.9.7)

Raw findings from Claas's test rounds, recorded as reported (no triage yet).
Status: `offen` = recorded, not analysed; nothing fixed yet.

| # | Date | Device | Area | Finding | Status |
|---|------|--------|------|---------|--------|
| 1 | 07.12.2026 | Galaxy A13 (phone) | Navigation / Datensicherung | In the backup screen, tapping "Home" or any other bottom-bar item does nothing; only the top back arrow leaves the screen. Expected: bottom bar always works; where unsaved input would be lost, show a confirmation ("Verlassen ohne Speichern?") instead of blocking. | offen |
| 2 | 07.12.2026 | Galaxy A13 (phone) | Einstellungen (tabs Betrieb / App) | The settings screen with the tabs "Betrieb" / "App" has no back arrow in the top bar, so there is no visible way back to the previous options screen (screenshot: tab App, Startseite/Schrift/Daten). Follow-up 07.12.: Claas "understood the options part now" – the structure became clear on further use; keep as a discoverability note, not a blocker. | offen (low) |
| 3 | 07.12.2026 | Galaxy A13 (phone) | Datensicherung | Overall: the backup flow is "less than intuitive". | offen |
| 4 | 07.12.2026 | Galaxy A13 (phone) | Datensicherung | A manual backup is shown/labelled as an automatic backup. | offen |
| 5 | 07.12.2026 | Galaxy A13 (phone) | Datensicherung | No visible settings for the automatic backup (how often, time of day, which data, etc.) – where can they be changed? | offen |
| 6 | 07.12.2026 | Galaxy A13 (phone) | Datensicherung / „einzelne Datei“ | The single-file option asks for a password by default and saving seems impossible without one. Wanted: password optional. | offen |
| 7 | 07.12.2026 | Galaxy A13 (phone) | Adresseingabe (überall) | Feature wish: offline PLZ database – entering a PLZ suggests the matching town(s) wherever addresses are entered. If not too big, extend to street names per town, maybe even valid house numbers. First thoughts (not analysed): PLZ→Ort is small (~8,200 PLZ, a few hundred KB); streets are much larger (~1.2 M street/PLZ pairs, tens of MB) and depend on the data licence (OSM = ODbL, attribution/share-alike); house numbers are larger still. | offen (Wunsch) |
| 8 | 07.12.2026 | Galaxy A13 (phone) | Navigation / Home | "Home is home": tapping Home must always open the Home start page. Observed: opened a draft invoice from Home, switched to Einstellungen, tapped Home → landed back in the invoice editor (the Home tab remembers its last sub-screen). For the other tabs, returning to the last sub-screen is acceptable; the invoice editor belongs to Rechnungen in the user's mental model, not to Home. Related to #1 (unsaved-changes warning when leaving an editor). | offen |
