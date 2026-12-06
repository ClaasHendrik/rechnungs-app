# Decisions log: Kontor for Windows (desktop session)

> Append-only, same style as `docs/decisions-log.md`: date, decision, who decided, flags. The main log only
> carries a pointer to this file. Branch: `claude/desktop-app-windows` (from `claude/eager-ride-0wcwep`).

## 06.12.2026 · Start of the desktop session; four basics for W1 (Claas)

Claas answered four clarifying questions, each with the recommended option:

- **D-W1 · PDFs come from the tablet.** The tablet adds the PDFs of every finalised document to the "Für den
  PC" file. The PC shows, prints, mails and exports exactly those, so reprints stay identical (GoBD) and
  there is no second renderer. Drafts cannot be printed on the PC. Needs tablet work (request R1 in the
  technical spec).
- **D-W2 · Logic reuse by compiling Android-free files from `app/src` as-is** (no move, no edit). Ports for
  anything that depends on Room or `RechnungApp`. A real shared module (Room 2.7 KMP) is a later,
  coordinated step. Flag: a change in `app/` can break the desktop build. That is intended as an early
  warning.
- **D-W3 · Builds on a GitHub Actions Windows runner**: unsigned portable ZIP with a bundled Java runtime.
  Claas signs and distributes. The workflow file lives in `.github/workflows/`, outside `desktop/**`, as an
  agreed exception. Installer and Store come later.
- **D-W4 · "Kopie" stamp on paper reprints of finalised invoices only.** E-mail, save-as and the
  tax-advisor ZIP use the unchanged original, because a stamp would break PDF/A-3 and ZUGFeRD. To be
  confirmed with the tax advisor (§ 14c UStG).

Proposed in the technical spec, not yet confirmed (part of the "Go"):

- **D-W5 · W1 is read-only**; Stände are kept as the original `.rabk` (encrypted with the backup password,
  re-entered on every open); schema 22–24 supported; version counter for Windows builds starts at 0.1.0.

Status: technical spec draft v1 (`docs/desktop/technical-spec.md`) written. **Waiting for "Go". No code yet.**
