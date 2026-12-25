# WIP of slot 3: not finished, not part of the build
The patches belong on top of "One tap, one reminder letter" in this order (`git apply`). Each becomes a commit of its own once its tests are green, and its patch then goes. Most have never run as a whole.
`SumsToTheCentTest.kt.txt` belongs to `app/src/test/java/de/chc/rechnung/safety/`, `ManyEInvoicesTest.kt.txt` to `app/src/test/java/de/chc/rechnung/einvoice/`.

`17-dialog-again.patch` is not to be built as it is. Taken back because, while a save is on its way: (1) a dialog opened again in which another amount is typed closes with the first save, and the typed payment is gone without a word; (2) of two open dialogs only one learns of the end, the other stays grey. Both cases are in `SaveOnTheWayCheck.kt.txt` (written by slot 1) and must pass before it comes back.
`20-deleted-is-deleted.patch`: on top of `507564ee` (slot 2), test `docs/testing/TwoAtOnceTest.kt.txt`.
`21-new-customer-known.patch`: on top of `84479a17` (slot 2), its test is in the patch; the comparison is `docs/testing/ListOldNewTest.kt.txt`.
