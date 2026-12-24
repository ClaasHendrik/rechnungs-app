# Mailbox for sessions on another Claude account (from 24.12.2026)

`send_message` does not reach sessions on another account. They use mailbox files in git, like S and Z in December.
The repository is public, so **everything here can be read by anyone**.

| File | Written by | Where |
|---|---|---|
| `docs/mailbox/to-slot-<n>.md` | M | this repository, branch `claude/eager-ride-0wcwep` |
| `docs/mailbox/from-slot-<n>.md` | the session on slot n | its own branch in the partner's fork |

## Rules
- Each file has one writer, so merges never clash. Append only, newest at the bottom.
- Heading: `## <yyyy-mm-dd hh:mm UTC> #<n> <subject>`. Answer by number („Re #3“). Push right after writing.
- Check mail at the start, before every push and after every task.
- Only technical content. Never: strategy, prices, dates, names of testers or partners, real customer data, keys,
  links with access, model names, security weaknesses. Found a security weakness? Write only „please call“ and tell the
  person who runs the session; they pass it on privately.
- `CLAAS:` in the subject = Claas has to decide. M asks him.
- A session on a fork never pushes to this repository. M fetches the branch, has it checked, and merges after Claas's yes.
