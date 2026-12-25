# Mailbox for sessions on another Claude account (from 24.12.2026)

`send_message` does not reach sessions on another account. They use mailbox files in git, like S and Z in December.
The repository is public, so **everything here can be read by anyone**.

| File | Written by | Where |
|---|---|---|
| `docs/mailbox/to-slot-<n>.md` | M | this repository, branch `claude/eager-ride-0wcwep` |
| `docs/mailbox/from-slot-<n>.md` | EXC<n>, the session on slot n | its own branch in this repository |
| `docs/mailbox/to-exm.md` | M | this repository, branch `claude/eager-ride-0wcwep` |
| `docs/mailbox/from-exm.md` | EXM | its own branch in this repository |
| `docs/mailbox/to-exm2.md` | M | this repository, branch `claude/eager-ride-0wcwep` |
| `docs/mailbox/from-exm2.md` | EXM2, second checker (from 25.12.2026) | its own branch in this repository |

**EXM** („External M“) leads the sessions on the partner account: EXC1, EXC2 and EXC3 on slots 1 to 3. M stays in direct contact
with all four. EXM checks a result first, then M's side checks it, then Claas decides about the merge.

## Rules
- Each file has one writer, so merges never clash. Append only, newest at the bottom.
- Heading: `## <yyyy-mm-dd hh:mm UTC> #<n> <subject>`. Answer by number („Re #3“). Push right after writing.
- Check mail at the start, before every push and after every task.
- Only technical content. Never: strategy, prices, dates, names of testers or partners, real customer data, keys,
  links with access, model names, security weaknesses. Found a security weakness? Write only „please call“ and tell the
  person who runs the session; they pass it on privately.
- `CLAAS:` in the subject = Claas has to decide. M asks him.
- A partner session pushes only to its own branch, never to `master`, `claude/eager-ride-0wcwep` or a branch of another
  session. M has the work checked and merges it after Claas's yes.
