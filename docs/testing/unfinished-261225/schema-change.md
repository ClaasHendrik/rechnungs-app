# Unfinished input and a schema change (half a page, nothing built)

**Today.** The kept file holds whole objects of the app: the receipt, project, time entry or offer as it was loaded, and the
positions. Java gives each class a number made from its fields. One new column changes the number, and the object can't be read
any more. So after every update with a new column, changes to stored records are not offered (they stay on the disk, and nobody
is told); new input is offered with a sentence that something is missing.

**Way 1: a fixed number in every stored class.** Small, but it moves the risk into the data:
- A field that is missing in the file comes back as null, 0 or false, not with the default written in the class. A text that can't
  be null is null all the same and fails later, somewhere else. A new „billable“ with the default yes would come back as no.
- The loaded record is written back when saving. The empty new column would then overwrite what the update had put there.
- A renamed column is lost without a word.
- Files that exist already carry the old number; it would have to be taken over exactly, per class.

**Way 2 (my recommendation): don't keep the record, only what the user entered.** The file holds simple values (text, number, date,
yes/no) under names, for positions too, together with the record's number and the time it was made. Going on loads the record fresh
from the database and puts the entered values on top.
- A new column has the right value, because it comes from the database.
- A name the app no longer knows is left out and said; a name missing in the file means: not touched by the user.
- It needs the knowledge of what the user has changed, the same as A4. So it belongs into the plan for A4 and is no step of its own.
- What can go wrong: the record was changed elsewhere meanwhile. A4 has to answer that anyway.

**Either way:** one file of every released version stays in the tests and must open in the next one, as with 771 now.

**Until then** the rule of today is the safe one: a stored record is only continued when everything is there. The next update with
a new column makes kept changes to stored records disappear from view once. Whether the user should be told („Eine ältere,
nicht gespeicherte Änderung konnte nach dem Update nicht übernommen werden.“) is a question for M.
