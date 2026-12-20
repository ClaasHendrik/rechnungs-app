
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
