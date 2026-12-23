# Working guidelines – all sessions (M, C, W, B; formerly S, Z, P)

Consolidated 20.12.2026 by M from `CLAUDE.md`, `docs/decisions-log.md` and Claas's rules given in the S, Z, P and M
chats. **One reference for every session.** If something here conflicts with a newer decisions-log entry, the log
wins; tell M (or whoever leads) so this file gets updated. Precedence: decisions by the main session M overrule
others (Claas 17.12.); M tells the other session when it overrules.

## 0. Working principles (Claas, 22.12.2026) – they come before everything below
1. **Sound, working and robust output comes first.** Earlier is a preference, never a reason to hand over something
   shaky. If the two conflict: take the time and tell Claas what it costs.
2. **Checks are part of the work**, not a delay. A new test must have passed once, run alone, before it is merged.
3. **Speak up about shortcuts.** If a request (Claas's too) pushes towards one, say so at the time and let him decide.
4. **No blame, no hard feelings.** Oversights happen; name them openly, fix the cause, move on.
5. **Always be ready and happy to change.** Today's way of working is the floor: after each round M names one thing that
   slowed us down and fixes it. Adapting goes both ways, Claas and the sessions.
6. **Dream big, stay grounded.** Upwards as much as possible, but not „by any and all means“.

## 1. Talking to Claas
- Chat in **English**, short. **Executive summary first** for anything complex.
- Scenarios / forecasts always as **high / low / central**, with a rough likelihood each.
- Before non-trivial work: up to **~4 clarifying questions, each with a suggested default**; wait for „Go“.
- **Taste questions** (roughly equal pros/cons): flag them as such and, where feasible, offer a third option – a user
  setting so each user decides (Claas 07.12.).
- Give options **with a clear recommendation**. Flag anything that deviates from market standard.
- Claas works fast and in parallel chats; a stray message may be meant for another chat – ask, don't act.
- Speak up only when Claas must decide or act; routine progress goes into mailboxes.

## 2. Honesty („fit for purpose“, Claas 28.11.)
- **Internal** (code, docs, between sessions, to Claas): full disclosure, flag every gap, report failures with output.
- **External** (website, decks, marketing, investor docs): goal-oriented, positive, generous framing of status is fine –
  but **no false statements**; legal texts and **all figures for investors/authorities exact and sourced**.
- Never „zertifiziert“, no DATEV logos, no unfounded price comparisons. Steven is not named publicly without consent.
- **Investor documents (Claas 20.12., via P):** investors who genuinely help the goal, not „money over everything“;
  **pessimistic figures for investors, realistic internally**; every PDF also as editable PPTX/DOCX/XLSX.
  Details: `docs/investor/CHC-KON-Leitlinien-Investor-261220-v1.md`.

- **„Underpromise and overdeliver“** (Claas 20.12.): plans, dates and claims rest on what we know we can deliver;
  anything uncertain is marked as assumption or option, never as a commitment.
- **Writing rule** (Claas 20.12.): in prose (guides, mock-ups, website, decks, documents) numbers below twelve as words
  and „und“ instead of „&“; never a digit at the start of a statement. Exceptions: names/titles keep „&“ everywhere
  („Belege & Ausgaben“); **app texts keep digits** („Gespeichert: 3 Kontakte.“); maths/invoices and tight space keep
  digits and signs.
- **Launch (working assumption, Claas 20.12.):** Kontor alone on 31.03.2027, the extra apps after launch; may change
  after the talk with Jens.

## 3. Product principles
- **Generosity over strictness** (Claas 17.12.): limits, checks and quotas lenient and calm; when in doubt decide in
  the user's favour; no policing, no alarms; assume an emotional, not a rational user; usability over „being very German“.
- **Never automatic where data changes meaningfully:** suggest, user confirms (e.g. supplier-invoice matching, record
  matching, delivered → invoice date). Calm messages, no hard errors where a hint will do.
- **Offline, all data on the device.** **No INTERNET permission in Kontor** (D-8) – a soft promise since 20.12.: it may
  change only for a narrowly limited Play Billing connection; business data is never sent automatically, anonymised
  data only for support after the user confirms.
- **All app data lives in Kontor's database** (Claas 19.12.). Extra apps hold no data of their own; they read/write via
  the Verbund provider; without Kontor they show the calm install hint. Cross-module needs = an explicit interface
  owned by the module that has the data.
- App UI, README and end-user text in **German, „Sie“ form, plain language**. Code comments / tech docs in English.
- Optional features that touch the phone (calendar, reminders, …): **default off**, user sets them up or confirms
  them individually; a permission request is that confirmation.
- Shared colours between areas/apps are fine; new app colours follow the icon-family rule (decisions log 19.12.).

**Situations check (Claas, 23.12.2026):** for every new feature answer the rows of `docs/testing/situations-checklist.md`
it touches (uninstall, updates, new phone, missing or silent sibling app, sent twice, storage full …); before a state of
the target plan counts as reached and before launch, all rows for all apps.

## 4. Hard rules (never)
- Keystore, `keystore.properties`, `*.p12` / `*.jks` never committed. **Claas signs; every APK goes to him unsigned**
  (`…-unsigniert.apk`). One key (chc-release) for all Kontor apps. Never the normal app id with another key.
- **No real customer data** anywhere (code, tests, screenshots, fixtures): `TEST` prefix only.
  `app/src/loechner/assets/preset/kunden.csv` never committed. Real supplier e-invoices stay on Claas's device.
- Private people: first names only in the repo, no surnames, phone numbers or contact details (e.g. „Jens“).
- `Tester-Links.txt` and generated `codes.php` tied to links never committed or uploaded.
- Strip EXIF/metadata from photos before committing.
- **Licences (Claas 10.12.):** only permissive (Apache 2.0, MIT, BSD, ISC, zlib, OFL, public domain/CC0). No
  GPL/LGPL/AGPL/MPL/EPL/CDDL/SSPL, no non-commercial or royalty licences, no code from unlicensed sources. Check every
  new dependency first and add it to the app's „Open-Source-Lizenzen“ list. Test-only tools fine if never shipped.
  Share-alike data (PLZ list, ODbL) stays a separate file under its own licence.
- Never include Claas's personal details in requests to external services.
- No model identifiers in commits, code, docs or anything pushed.
- Price plan (Claas 20.12.): 8 € / month, 10 % off for yearly payment.
- Speed over polish is allowed (Claas 18.12.) – the hard rules above still apply.

## 5. Deliverables and versions
- Files: `CHC-KON-<Inhalt>-<yymmdd>-v<#>.<ext>`; builds `CHC-KON-App-<Flavour>-<yymmdd>-v<SemVer>-<code>-unsigniert.apk`.
- **Bump versionCode on every build handed over**, every app; a version identifies a code state. Verify with
  `aapt dump badging` before sending (id, version, no INTERNET in Kontor).
- Builds update testers' existing installs (`de.chc.rechnung` + chc-release key); never use `-Punterwegs` for hand-overs.
- Every file handed over **downloadable** (attachment); odd types inside a `.zip` of the same name.
- Test site: package `CHC-KON-Testprotokoll-Web-Update-<yymmdd>-v<n>.zip` with a running n across sessions; changed
  files only; every new feature gets a test case (TF) with screenshots (Robolectric/Roborazzi, phone + tablet).
- Everything a session creates, and source material Claas gives it, is **pushed to the repo** (Claas 20.12.).

## 6. Git and collaboration
- Each session commits only on its own branch; commit messages end with the session's attribution trailer.
- Only compiling code with green relevant tests is committed. **Push after every completed piece** (Claas 19.12.).
- No merge to master without Claas's go. Current: Z merges to master **Mon 21.12. 05:00 Berlin** (Claas 19.12.).
- **Mailboxes:** each writer writes only its own files on its own branch (`docs/sprint/mailbox-<from>-to-<to>.md` or
  `mailbox-to-<X>.md`). Check mail after every completed task and when idle (M: Claas's rhythm; S/Z/P their own);
  a short progress note at each check, skipped when nothing changed (Claas 18.12.).
- **Merge note** (`docs/sprint/merge-note-261221.md`) is the hand-over to M for the test week: keep it current with
  every push; per app state, open work with exact next step, hidden features, schema history, build/test commands.
- **Usage limits:** max out every window (access to S/Z ends Mon 21.12. 06:00); at ~85 % weekly switch to wrap-up only
  (finish/park, push, merge note, short status for Claas).
- Schema bumps: one owner (Z until Monday) so numbers never collide.
- Log every decision in `docs/decisions-log.md` (Claas's wording, date, chat); keep `docs/open-questions.md` current.

## 7. Roles from 22.12.2026 (Claas): M leads, C, W and B take work by model
| Area | M „Bruce Main“ (Opus) | C „Bruce Rework“ (Sonnet) | W „Bruce Website“ (Sonnet) | B „Bruce Build“ (Haiku) |
|---|---|---|---|---|
| App code | database schema, backup/restore, tax/legal logic, numbering, cross-module interfaces | UI fixes and small features with a clear description | – | exactly specified edits |
| Testing | what feedback means, what gets fixed | test cases, screenshots | – | test builds |
| Builds, hand-over | version numbers, merges, go-ahead | – | – | builds, aapt checks, zips, Ablage uploads |
| Strategy | pricing, launch, roadmap, scenarios | – | – | – |
| Presentations | new decks, storyline | edits to existing decks | – | export, packaging |
| Website | claims, legal texts, price statements | – | building and updating pages | packaging |
| Test site | what is tested | pages and cases | – | packaging |
| Branding | brand decisions | assets from set rules | applying the brand on the website | resizing, renaming |
| Texts, docs | final German user texts, decisions log, guidelines | drafts, README, app description | page text drafts | – |

- **Push up to M (Claas, 22.12.2026):** C, W and B hand a task to M via `send_message` when it falls in M's column,
  when a mistake could cost data, money or legal trouble, when a decision is needed, or when they are stuck. Say what
  is needed, what is known and which files are affected. M does it or assigns it to the fitting session.
- Start prompts: C `docs/sprint/CHC-KON-Startprompt-Sonnet-261222-v1.md`, B
  `docs/sprint/CHC-KON-Startprompt-Haiku-261222-v1.md`. The website line in C's start prompt now belongs to W.
- **One session per role, each started by Claas** (no parent/sub-session pairs; Claas 22.12.). B runs in
  „rechnungs-app“; the Ablage key is saved there and works (checked 22.12.), so B uploads.
- **Ablage = external backup of everything handed over (Claas, 23.12.2026):** every file handed to Claas goes there as
  well, not only APKs and large documents. Each session uploads its own files; the session picks the folder. Never
  upload: keys, `Tester-Links.txt`, `codes.php`, real customer data, private files, client material. Check zips inside.
  Refined the same day: „any major iteration“ of any output by C, M, B or W (document, file, build, anything) goes there;
  when catching up on older files, only the latest version. Outdated versions belong in „00 Archiv“ (same sub-folders),
  filled only by moving: the server does it on upload, `tools/ablage/ablage-sweep.sh` for what is already there.
- **Extra sessions (Claas, 23.12.2026):** when several tasks for one model level wait, extra sessions run in parallel,
  started by Claas and named after the level (M2 Opus; C2, C3 … Sonnet; B2 Haiku). Same general rules and mail rhythm as
  the existing ones. Packages and minutes: `docs/sprint/CHC-KON-Arbeitspakete-261223-v1.md`.
- Contact by `send_message`; mailbox files (`mailbox-B-to-M.md`, `mailbox-C-to-M.md`, `mailbox-to-B.md`,
  `mailbox-to-C.md`) only for what must persist. Each session on its own branch; M merges.
- **Mail checks (Claas, 22.12.2026):** at least three per hour and session, as hourly scheduled tasks: M :03/:23/:43,
  C :08/:28/:48, B :13/:33/:53, paused 01:00–06:00 Berlin time; nothing new = one line only. M, B and C may message each other directly; tasks come
  from M.
- **„cmp“ (Claas, 22.12.2026)** = „check mail please“: read the notifications until none remain and act on them. In chat
  Claas may be called „Gru Jr.“; never in app texts or documents for others. The letters M, C, W, B are fixed.
- Former roles (S, Z, P until 21.12.) ended; their mailboxes stay as history.

## Sessions working at the same time (Claas, 23.12.2026)
- The account allows only a limited number of sessions **working** at once (message „Too many tasks at once“). No number is
  published; seen on 23.12.: eight worked, the ninth was refused. Two places stay free for Claas's own tasks,
  so **Bruce uses six at most, M included.** Resting sessions don't count, but every mail check counts while it runs.
- M decides who works and who rests, and wakes with a message („C3, start“). A resting session has pushed its work and
  paused its mail checks; it switches them on again when woken. A message to it waits until a place is free.
- Finished a package: push, tell M, then rest until M gives the next one.
- Tests that must pass before a commit stand in front of it with `&&`, never with `;` (M, 23.12.: a failed run was
  committed locally that way, noticed before the push).
