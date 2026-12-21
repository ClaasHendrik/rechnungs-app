# Google Drive filing (Claas, 21.12.2026)

Every file handed to Claas is also copied to his Google Drive (Drive connector), in `Claude / Output / Bruce / <category>`.
Folder ids (for sessions with the Drive connector):

| Folder | Id |
|---|---|
| Claude | 1hmi1FFUVJJyD4uRcH8QkVmak5dWeDf2s |
| Claude/Output | 1NYexwAIK2kJ9__R3acyE0s1ob93Y1Mkk |
| Claude/Output/Bruce | 1N7LE-yZtIKOnLCEWT9pu3Ut_in-bRlwn |
| 01 App-Builds (APKs, signing tool) | 1UHQZgON4hXhdtwmc8K8G2oJpyTljoBXU |
| 02 Tests & Testprotokoll (test site packages, test plans, release notes, picture guides) | 1EtkTFvHAKhHi9yO48cps9RVIs3LLdSh3 |
| 03 Investoren & Finanzen (decks, summaries, financial model, talk sheets) | 1lcLjxUARJF_i-MWJR2JA4kfpbj2cIQUk |
| 04 Strategie & Planung (scoping, launch checklist, legal research, module status) | 1nhVuH9ht17TasB_bJKj8Rb8Gbws8ky57 |
| 05 Marketing & Website (website, Play texts, FAQ, adverts) | 1m4eXQmLXQqQPfoB81zc-5cnAlEbNNseN |
| 06 Marke & Design (brand, styles, icons, screen designs) | 1W4pS53_E5ThEpumimqmMfwUyxcp-CB_6 |
| 07 Projekt & Leitlinien (guidelines, decisions log, merge notes, hand-overs) | 1EBcqhYBGHJwPIVfsfHDeKE923KcBXVes |

Classification and names are provisional (Claas: open for now). Same file names as handed over (`CHC-KON-…`);
never real customer data, keys, tester links or `codes.php` on Drive.

## Uploaded 21.12.2026 (minimum set: strategy, app, investor docs of 20./21.12.)
Text documents became Google Docs; the timeline data became a Google Sheet. Decks and summaries went up as text only
(„(Text)“ in the title). The original PDF/PPTX files (≈ 0.3–1.1 MB) stay in the repo. Uploading them through the
connector costs too many tokens, so Claas drags them in himself if needed.
- 01 App-Builds: Versionshinweise-261220-v1
- 03 Investoren: Gespraechsnotiz-Jens v1, Summary-EN v1, Faktenbasis v1 (intern), Zusammenfassung-Jens-quer v7 (Text),
  Gespraech-Jens v13 (Text), Zeitplan-Daten v5 (Sheet)
- 04 Strategie: Launch-Kontor-v1-261220-v1

## Rule (Claas, 21.12.2026)
Claude puts text documents (Markdown → Google Docs) and small tables (CSV → Google Sheets) on Drive. Large PDFs,
decks and APKs stay chat attachments (download cards); Claas files them in Drive himself. Reason: the connector only
takes content inside the tool call (binary as base64), so files over a few dozen KB are too costly or too big.
Update 21.12.2026: large files (APKs, PDFs, decks) also go to the Strato Ablage (`tools/ablage/README.md`) – no tokens per file.
