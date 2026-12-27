# The keyboard no longer covers the end of a form (772)

For the owners to read. On `claude/exm` as `205703dd`, on top of the second package. TEST data only.
**Before:** from Android 15 on, the keyboard covered the lower part of every form in Kontor, Belege, Zeiten and Scanner. In the receipt form „Beleg speichern“ could not be reached.
**Now:** every page ends where the keyboard begins. The field being typed in stays in sight, and the page scrolls to its last button. Repaired once, for all six apps. Nothing stored changes, and with the keyboard closed nothing looks different.

| Tried | Result |
|---|---|
| Receipt form; Kontor's customer, invoice, offer and order form on phone, phone at 200 % and tablet | field and last button above the keyboard, nothing typed gets lost |
| Kontor's bar at the bottom | stands directly on the keyboard, no second gap |
| Android 8, 9, 10 and 14, with the window frame of each version | no second gap (9 and 10 had one at first, found by the second check, repaired) |
| All tests of the five small apps with their look walks | 1,916, 0 failed |
| Kontor: tests around package 2, some guide and look walks, the old Android versions | 54, 0 failed; no complete run, M does that once for 772 |

**Not tested:** a real phone; Android 11 to 13. **Please try once on a phone with Android 15 or newer:** a window with a field in it, such as „Zahlung erfassen“, with very large type. Such windows are separate from the page and are not part of this repair.

Each picture: before and after; the grey area stands for the keyboard.
<img src="keyboard-261227/phone100_before_after.png" width="900">
<img src="keyboard-261227/phone200_before_after.png" width="900">
<img src="keyboard-261227/tablet100_before_after.png" width="1000">
