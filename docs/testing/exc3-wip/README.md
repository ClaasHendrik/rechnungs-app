# WIP of slot 3: not finished, not part of the build
The patches belong on top of "One tap, one reminder letter" in this order (`git apply`). Each becomes a commit of its own once its tests are green, and its patch then goes. Most have never run as a whole.
`SumsToTheCentTest.kt.txt` belongs to `app/src/test/java/de/chc/rechnung/safety/`, `ManyEInvoicesTest.kt.txt` to `app/src/test/java/de/chc/rechnung/einvoice/`.

`17-dialog-again.patch` is not to be built as it is. Taken back because, while a save is on its way: (1) a dialog opened again in which another amount is typed closes with the first save, and the typed payment is gone without a word; (2) of two open dialogs only one learns of the end, the other stays grey. Both cases are in `SaveOnTheWayCheck.kt.txt` (written by slot 1) and must pass before it comes back.

`18-bank-csv-camt.patch` belongs on top of `37d6dd6e` (slot 2's newest bank code), not on the patches above. All 95 bank tests of Kontor and 12 of Belege are green with it (Belege before the last change). It waits for the larger version and for the facts on INFO and FUTR.

`19-note-kept.patch` belongs on top of `c7a88c6a`, independent of 18. Its 4 tests are red without and green with it. It waits for the larger version.
