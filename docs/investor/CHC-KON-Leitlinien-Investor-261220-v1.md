# Guiding principles for investor documents – CHC-KON-Leitlinien-Investor-261220-v1

Claas, P chat, 20.12.2026. Applies to every investor-facing file P (or anyone later) produces.

1. **The right investors, not just money.** The goal is investors who genuinely help the product's goal (simple,
   offline, fair software for micro businesses) – not "money over everything". Content, tone and asks must filter for
   that: show values, the long-term plan and where help is needed (channels, expertise, network), not only returns.
2. **Two number sets.** Investor documents use **pessimistic** numbers (conservative scenario, clearly labelled
   assumptions). Internal planning uses **realistic** numbers. Both live in one model so they never drift apart;
   only the pessimistic set leaves the house.
3. **Facts exact** (CLAUDE.md, M #60.3): every figure from the fact base (`CHC-KON-Faktenbasis-Investor-…`) with a
   source; no „zertifiziert“, no unfounded price comparison, pilot not named, TEST data only.
4. **Always an editable version.** Every PDF also ships in an editable format (PPTX for decks, DOCX for memos,
   XLSX for figures/models). Naming `CHC-KON-<Inhalt>-<yymmdd>-v<n>.<ext>`.
5. **Document set decided per document** with Claas (list to follow).
6. **Module approach is the basis** for app names / final app ids (M #60.4) – settled together with the documents.
7. **Website rework needed:** the modules/features shown on coors-software.com (v22) no longer match the current plan
   (e.g. the extra-app list misses modules already started). Investor documents and website must tell the same story.
8. **Everything goes into the repo** (`docs/investor/`), source material in `docs/investor/quellen/`.

## Layout and evidence (Claas, 20.12.)
9. **Quick to read.** Spread complex issues over more pages rather than crowding one page.
10. **Graphics extensively** where they make sense – rather one too many (we throw it out) than one too few; where an
    aspect can be shown in different ways, offer the alternatives.
11. **Supporting documents in the background** (data analyses, financial models, market overviews, data sets): for
    Claas to verify the findings, not for investors.
12. **Source dossier.** Every analysis based on specific texts gets a separate PDF with the original texts (at least the
    main passages used), not just links. In the title area of each cited text: **what it was used for** and a
    **one-sentence summary** of the finding or how it was used.

## Tone and promises (Claas, 20.12.)
13. **Rational, no emotional appeals.** No „help us“ / „let's talk“ closings or pleading wording; the facts carry the
    message. A rational „where you could help“ page is fine.
14. **Underpromise and overdeliver.** Plans and dates are built on what we *know* we can deliver; anything uncertain is
    marked as a working assumption, an option or „to be checked“, never as a commitment. Example: the launch plan
    assumes Kontor alone on 31.03.2027 (working assumption, may change after the talk with Jens); extra apps are an
    upside, not part of the promise.
    **When in doubt, underpromise:** even a clear underpromise is better than any risk of falling short (Claas).

## Data-safety message (Claas, 20.12.)
15. **Lead with the owner's own worry, not with data-protection law.** Customers rarely ask what happens to their data;
    owners do worry about leaks and breaches („wenn es großen Konzernen passiert, kann es jedem passieren“).
    Message: no manufacturer server holding the data of thousands of businesses → nothing to steal at scale →
    „ruhig schlafen“. **Never name real companies or incidents.** Shape: one sentence naming the worry, the rest
    relief (no alarmism, consistent with the calm/leniency rule). Never „kann nicht gehackt werden“ / „100 % sicher“:
    the device itself (screen lock) and an unencrypted backup in the user's own cloud remain the user's risk, so the
    backup password becomes part of the promise („Ein Passwort für die Sicherung – und Sie können ruhig schlafen“).
    Facts: DB protected by Android device encryption (minSdk 31), not by Kontor; backup encrypted only with password.
    Website: emotional wording fine. Investor/partner documents: rational version (no central data pool = small
    attack surface, less breach liability for the business owner).
