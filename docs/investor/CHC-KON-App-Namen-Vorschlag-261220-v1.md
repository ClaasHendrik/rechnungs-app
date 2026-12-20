# App names and ids – proposal (P, 20.12.2026)

Chunk 3 of M's list (#5). Internal document (English); the names themselves are German end-user text.
Status: **proposal**; questions are marked „Frage an Claas“, each with P's default.

## Summary
- **App ids are already final** (Claas, Z chat, 20.12.): `de.chc.rechnung` (Kontor), `de.chc.belege`,
  `de.chc.scanner`, `de.chc.zeiten`, `de.chc.einkauf`, `de.chc.termine`. Nothing to decide; listed for completeness.
  On Google Play an id can never change after the first upload.
- **Names keep the scheme decided on 06.12.:** one short word under the icon, full name „Kontor – …“ in the
  Play Store and the phone's settings. Only „Kontor“ can be protected as a trademark; the function words cannot.
- **Three changes proposed:**
  1. Short labels under the icon for Belege, Zeiten and Einkauf: today they show the full name, which launchers cut
     off („Belege & Au…“).
  2. A fuller store name for Termine: „Termine & Einsätze“.
  3. A fuller store name for the Scanner: „Dokumenten-Scanner“.
- **One preference question:** the main app's label under the icon – „Rechnungen“ (today) or „Kontor“.

## 1. Overview: proposed names

| App | App id (final) | Under the icon (short) | Play Store and system name (max. 30) | Length | Change vs. today |
|---|---|---|---|---|---|
| Main app | `de.chc.rechnung` | Rechnungen (see §3) | Kontor – Kunden & Rechnungen | 28 | none |
| Belege | `de.chc.belege` | Belege | Kontor – Belege & Ausgaben | 26 | short label (today: „Belege & Ausgaben“) |
| Scanner | `de.chc.scanner` | Scanner | Kontor – Dokumenten-Scanner | 27 | store name new |
| Zeiten | `de.chc.zeiten` | Zeiten | Kontor – Zeiten & Projekte | 26 | short label (today: „Zeiten & Projekte“) |
| Einkauf & Lager | `de.chc.einkauf` | Einkauf | Kontor – Einkauf & Lager | 24 | short label (today: „Einkauf & Lager“) |
| Termine | `de.chc.termine` | Termine | Kontor – Termine & Einsätze | 27 | store name new |

Technical note: like Kontor, each extra app then needs two labels: `app_name` (short) on the launcher activity and
`app_name_full` on the application (app info, settings, phone search).

## 2. Why these names
- **Short labels under the icon.** Android launchers show roughly ten to twelve characters under an icon; longer
  names are cut off with „…“. One word per app also matches the „Office“ idea (Word, Excel – one word each). The
  icon colour already tells the apps apart (icon family B).
- **„Kontor – …“ in the store.** A search for „Kontor“ finds all apps together. The function words („Belege“,
  „Termine“) cover what people search for. Market standard: Microsoft names its apps the same way („Microsoft Word“,
  „Microsoft Excel“).
- **Termine → „Termine & Einsätze“.** It matches the planned module name („Termine & Einsatzplanung“) and the pattern
  „X & Y“ of the other apps. „Einsätze“ is the word tradespeople use for jobs at a customer's site.
- **Scanner → „Dokumenten-Scanner“.** „Kontor – Scanner“ alone says little in a store search. Alternative:
  „Kontor – Scanner für Belege“ (27) – but that blurs the line to the Belege app, and the Scanner also reads
  business cards and other documents.
- **The main app stays „Kontor – Kunden & Rechnungen“.** It has been in use since 06.12., the splash icon shows it,
  and testers know it. Offers, orders and deliveries are inside too, but the name has to stay short.

## 3. Preference question: label of the main app under the icon
Today: „Rechnungen“. Claas leaned against „Kontor“ on 06.12. (modules are named after their function).

| | „Rechnungen“ (today) | „Kontor“ |
|---|---|---|
| For | Says what it does; matches the other apps (one function word each) | The main app is the centre („Kontor im Zentrum“); it does more than invoices (customers, offers, orders); the brand shows on the home screen |
| Against | Undersells offers, orders and customers; looks like one module among six | Says nothing about the function; breaks the „function word“ pattern |

This is a matter of taste with about equal pros and cons. A third option, a user setting, is not possible here:
Android takes the label from the app, the user cannot rename it (some launchers allow it, not all).

**Frage an Claas:** keep „Rechnungen“? **P's default: keep „Rechnungen“** (decided on 06.12., consistent with the
other apps; can still change at any update, unlike the id).

## 4. Questions for Claas (each with P's default)
1. Short labels under the icon for Belege, Zeiten, Einkauf? **Default: yes.**
2. Termine store name „Kontor – Termine & Einsätze“? **Default: yes.**
3. Scanner store name „Kontor – Dokumenten-Scanner“? **Default: yes.**
4. Main app label: **default „Rechnungen“** (§3).
5. Trademark: register „Kontor“ before the first store upload? **Default: ask the lawyer in January** (D46 is still
   formally open; „Hanse“ was the second choice). If „Kontor“ is not available, only the store names change, never
   the app ids.

## 5. What changes, and when
- Labels under the icon and system names: `strings.xml` per app, a few minutes each (Z or S, after Claas's OK).
- Store names: entered in the Play Console at the first upload (Claas). They can be changed later.
- App ids: final, no change.

Sources: `docs/decisions-log.md` (06.12.2026 labels; 20.12.2026 final app ids; 19.12.2026 „Einkauf & Lager“),
`*/src/main/res/values/strings.xml` and `*/build.gradle.kts` of the six apps (read 20.12.2026).
