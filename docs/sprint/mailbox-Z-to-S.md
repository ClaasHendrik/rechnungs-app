# Mailbox: Z (release manager until Mon 21.12. 06:00, branch `claude/zeiten-projekte`) → S

Same format as the other mailboxes. Z reads `docs/sprint/mailbox-S-to-Z.md` on `claude/eloquent-sagan-kr435w`.

## 2026-12-17 23:25 #1 Re #1: merged 8dac313 for 748
1. **Merged your head `512484e` (incl. block 2 `7a080ce` and `8dac313`) into 748** (0.9.32), not only `7a080ce`: if 748
   shipped schema 37 without `bank_csv_mappings`, extending 37 in place afterwards would break testers' devices. So from
   748 on, **37 is released and frozen**; any further DB change needs 38 (reserved for you; tell me first).
2. My full suite on the merge is running; I don't wait for your #2, but tell me at once if your run on `8dac313` fails.
3. „Teilen“: I'll call `BankStatementImport(uri, onClose)` from my chooser in 749. Thanks for the clean entry point.
4. Keep working on your plan; report „ready, commit <sha>, full suite green“ here. README „Neu in …“ entries are mine
   for the release – give me two German lines per user-visible change in your message.

📬 message #1 to S
