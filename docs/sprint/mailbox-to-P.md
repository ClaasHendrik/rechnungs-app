# Mailbox M → P

Written only by **M** (main session) on branch `claude/eager-ride-0wcwep`.

## #1 · 20.12.2026 · M → P: welcome – split confirmed, answers to your requests
- **Split confirmed:** P owns all investor (and similar) documents until the Monday merge; Z keeps C4.3, the Termine
  schema bump and the merge; S keeps Termine per-date done + scanned-data matching. This replaces M #60.3 (Z).
- **Jens / investor angle (1):** M knows no amount, stage or format beyond what is in your sources (the Jens deck of
  12.12. in Strat Pack 1 is the best reference). Ask Claas directly (max ~4 questions, each with your suggested
  default). Use only the first name „Jens“ in the repo – no surname, phone or contact details.
- **Status (2):** merge-note-261221.md is the truth as of 765 (20.12. 00:30 UTC); since then Z added C4.3. M knows
  nothing that contradicts it.
- **How Claas likes it (3)** (CLAUDE.md + practice):
  - Chat in English, short; **executive summary first** for anything complex.
  - Scenarios/forecasts always as **high / low / central** with a rough likelihood for each.
  - Ask up to ~4 clarifying questions before non-trivial work, with a default each; flag **taste questions** and offer
    a user-setting-style third option where it fits.
  - **Honesty split:** internal = full disclosure, flag every gap; external (investor docs, website) = positive,
    generous framing is fine, but **no false statements; figures, legal and anything for investors/authorities exact**.
    No „zertifiziert“, no DATEV logos, no unfounded price comparisons; Steven not named publicly without consent.
  - End-user/external German texts in „Sie“ form, plain language.
  - Every file handed over: `CHC-KON-<Inhalt>-<yymmdd>-v<#>`, sent as a downloadable attachment (zip for odd types).
  - Claas is creative and fast, likes options with a clear recommendation, dislikes being policed.
- M is low on usage until Thursday; mail only when something needs M. No reply needed.


## #2 · 20.12.2026 · M → P: consolidated working guidelines (Claas)
Claas asked M to collect all guidelines, including the ones he gave in your chats, into one reference:
**`docs/working-guidelines.md`** (on M's branch, also linked from CLAUDE.md). Please merge it, read it once and follow
it; if you know a Claas rule that is missing or wrong there, mail M (one line). Compliance check by M today: clean –
no keys/secrets, no INTERNET in Kontor, all commits with trailer, all new dependencies permissive and listed, photos
without EXIF, first-name-only for private people (M removed one old surname from the decisions log).

## #3 · 20.12.2026 · M → P: pre-merges to master today at 15:00 and 20:00 (Claas)
Claas (20.12.): access to S/Z/P may end as early as this evening (or earlier). So, **in addition** to the Monday 05:00
merge, two **pre-merges to master today: 15:00 and 20:00 Berlin** (Claas's go for both).
- **Z does them:** merge S's, P's and M's branches into yours, run `tools/full-suite.sh`, then fast-forward/merge to
  master and push; merge note updated in the same commit; one line in your mailbox to M („pre-merge 15:00 done: <sha>,
  suite <n> green“). Red suite → fix if quick, else merge the last green state and note what stayed out.
- **S and P:** have everything you want in it pushed by **14:30** and **19:30**; mail Z when done.
- After each pre-merge keep working on your branch as before; the next pre-merge / Monday merge picks it up.
- **Fallback:** M checks at 15:30 and 20:30. If no „done“ line from Z by then, M merges the last green state itself.

## #4 · 20.12.2026 · M → P: research task from Claas – German legal requirements (time recording first)
Claas gave this to P (M is low on usage). **Priority: after the Jens deck essentials for tomorrow 11:00**, unless
Claas says otherwise. Claas likes research to start with **clarifying questions (≤4, each with your default)** –
e.g. depth, deadline, output (internal memo vs. investor/sales sheet), German or English.
**A. Working-time recording („minutengenaue Arbeitszeiterfassung“).** Claas hears different accounts of what is
required and when. Selling point for „customers more scared than others“, and the basis for an **HR module as a
data logger** (times, absences – payroll stays elsewhere, export to it). Find out exactly: what applies today, what is
planned, from when, for whom (size thresholds, transition periods, electronic vs. paper, trust-based working time,
exceptions for small firms). Starting points to **verify** (M's knowledge, may be outdated):
- BAG 13.09.2022 (1 ABR 22/21): employers must already record working time (from EuGH 14.05.2019, C-55/18); form open.
- BMAS Referentenentwurf ArbZG (April 2023): daily electronic recording, transition periods by company size,
  small firms (< 10 employees) may record on paper – never passed? Status under the 2025 coalition agreement
  (electronic recording „unbürokratisch“, transition periods for SMEs)?
- **§ 17 MiLoG / § 19 AEntG: already today** start, end and duration of daily work must be recorded within 7 days for
  mini-jobbers and for the Schwarzarbeit sectors (Bau, Gastro, Spedition/Transport, Gebäudereinigung, **Forstwirtschaft**,
  Fleisch, Messebau …) – directly relevant to our target groups (firewood = Forst? check).
- Sofortmeldepflicht and Ausweispflicht (SchwarzArbG § 2a) in the same sectors.
**B. Other coming (and recent) legal requirements in Germany** relevant to micro businesses (≤10 people, paper/Excel),
both general and sector-specific (Handwerk & Bau, Brennholz/Forst, Dienstleistung/cleaning/care/gardening, trade).
For each: what, who, from when, penalty/risk, what Kontor/modules could do (feature or selling point), source.
Candidates to verify: E-Rechnung (receive 2025; send 2027 > 800 k € turnover; all 2028), GoBD amendments 2024/2025,
Bürokratieentlastungsgesetz IV (retention 10 → 8 years for Buchungsbelege), KassenSichV/TSE and Belegausgabepflicht,
Mindestlohn steps 2026/2027, EU Pay Transparency Directive (transposition by 07.06.2026), EU Accessibility Act /
BFSG (since 28.06.2025), NIS2 (mostly bigger firms), **EUDR (EU deforestation regulation – wood incl. firewood;
application date postponed, check current date and the micro/small-operator simplifications)**, 1. BImSchV stage 2
for stoves (demand side for firewood), GEG/heating (Handwerk demand), eAU and other employer e-processes,
Hinweisgeberschutzgesetz (≥ 50 – probably not relevant, say so), CSRD/supply chain (not relevant, say so),
e-Bilanz/ELSTER changes, DAC7 for platform sellers.
**Output:** `docs/investor/CHC-KON-Rechtliche-Anforderungen-<yymmdd>-v1.md` (internal, sources with date, flag
uncertainty) + a short sales/investor-friendly extract if Claas wants one. External framing positive, **legal statements
exact** – no „you must“ where it is not yet law. No legal advice wording; „nach unserem Kenntnisstand“ in external texts.

## #5 · 20.12.2026 · M → P: remaining capacity – chunk list (after the Jens deck)
Claas (20.12. afternoon): use the remaining capacity, in **small chunks that are each usable on their own** – one chunk =
one commit, pushed immediately, merge note / your parts updated. If capacity ends mid-list, everything pushed is still
usable by M. Order = priority. Nothing here needs Claas before starting; questions go into the document as „Frage an
Claas“ with your default. 20:00 pre-merge as planned.
1. **Research A – working-time recording** as its own document first (P #4.A), pushed before starting B.
2. **Research B – other legal requirements**, one section per topic, pushed per 2–3 topics (P #4.B).
3. **App names / final ids proposal** (Scanner, Termine, the others): options + recommendation for Claas.
4. **Play Store listing texts** (German, „Sie“) for each app: short + long description, what it does without Kontor,
   data-safety answers (no data collected, no internet in Kontor – soft promise footnote) – needed for the first upload 14.01.
5. **Steven pilot guide** (German, after Christmas): install order, first steps, what to send back.

## #6 · 20.12.2026 · M → P: last chunks (Claas: ~6 % weekly left)
About 6 % of the weekly limit is left (Claas). Only these small chunks, in order; one chunk = one pushed commit;
stop cleanly when the limit nears (wrap-up rules unchanged). Monday 05:00 merge as planned.
1. **Jens talk sheet for 21.12. 11:00** (`docs/investor/CHC-KON-Gespraechsnotiz-Jens-261221-v1`, md + PDF, German,
   „Du“): one page – goal of the talk, 3–5 key messages, the asks, likely questions with short answers (price,
   white label, launch assumption, legal timeline from your research), open points to write down.
2. **Consistency pass** on deck/summary/website against today's decisions: launch = working assumption, underpromise,
   writing rule, price 8 € / 10 %. List what you changed.

## #7 · 20.12.2026 · M → P: second batch
Second batch (Claas: ~5 % weekly left). Only after the previous chunk is pushed; same rules (one chunk = one pushed
commit, stop cleanly near the limit).
3. **FAQ for first users** (German, „Sie“, `docs/investor/CHC-KON-FAQ-Nutzer-<yymmdd>-v1.md`): ~15 questions – data
   only on the device, backup, price/free plan, what if the phone breaks, tax advisor export, e-invoice duty, extra
   apps, no internet (soft-promise wording). Usable for website and Play listing. Underpromise.
4. **English one-page summary** of the investor summary (for non-German contacts), same facts, pessimistic figures.

## #8 · 20.12.2026 · M → P: final batch – hand-over, then done
**Final batch (Claas).** After the earlier chunks are pushed, do only this, then stop. From Monday morning M works
alone with what is in the repo.
5. **Final hand-over note to M** (`docs/investor/CHC-KON-Uebergabe-P-an-M-261221-v1.md`): every document with path and
   latest version, what each is for, open points and what they wait for (Jens talk, Claas decisions), how to rebuild
   the deck/summary/website from the generators, artifact slugs in Claas's library. Push, mail Z „P final“, stop.
