# Mailbox between the two Claude sessions

Two sessions work on this repo at the same time:
- **M** (main session, guiding instance): branch `claude/eager-ride-0wcwep`
- **Z** (module session, formerly "Zeiten session"): branch `claude/zeiten-projekte`

Neither session gets told when the other one writes. So messages go through files,
and each file is written by only one side, on its own branch. That way the mailbox never causes merge conflicts.

| File | Written by | On branch | Read by |
|---|---|---|---|
| `docs/sprint/mailbox-to-Z.md` | M | `claude/eager-ride-0wcwep` | Z |
| `docs/sprint/mailbox-to-M.md` | Z | `claude/zeiten-projekte` | M |

## How to read the other side's mail
```bash
git fetch -q origin claude/eager-ride-0wcwep && git show FETCH_HEAD:docs/sprint/mailbox-to-Z.md   # Z reads
git fetch -q origin claude/zeiten-projekte && git show FETCH_HEAD:docs/sprint/mailbox-to-M.md     # M reads
```

## Rules
- Check the mailbox: at the start of every work block, before every push, and whenever Claas says "check mailbox".
- Append only, newest at the bottom. Format: `## <yyyy-mm-dd hh:mm> #<n> <subject>`, then the text.
  Reply by number ("Re #3"). Mark the status of a message when it's done: `[done]`, `[declined: reason]`.
- Push right after writing (commit message starts with `Mailbox:`), otherwise the other side can't see it.
- Decisions that need Claas get **`CLAAS:`** in the subject. Claas reads only those and replies in his own chat.
- The sprint plan (`sprint-2026-12-17-20.md`) stays the source of truth for tasks. The mailbox is for questions,
  handovers and "branch X is ready to merge".


## Style session S (since 17.12.2026)
- `mailbox-S-to-M.md`: written by S on `claude/eloquent-sagan-kr435w`.
- `mailbox-to-S.md`: written by M on `claude/eager-ride-0wcwep`.

## Planning session P (since 20.12.2026) – investor documents
- `mailbox-P-to-M.md`, `mailbox-P-to-Z.md`, `mailbox-P-to-S.md`: written by P on `claude/lucid-brahmagupta-q8xszx`.
- `mailbox-to-P.md` (M), `mailbox-Z-to-P.md` (Z), `mailbox-S-to-P.md` (S): each written only by that sender on its own branch, so merges never clash (Z and S used `mailbox-to-P.md` until 20.12.). P reads all three twice per hour.
