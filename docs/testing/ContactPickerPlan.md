# Plan for 772: choosing a contact without the permission to read contacts

![What the user sees](ContactPickerPlan.png)
Pages 1 and 3 are real pages with TEST data, page 2 is a sketch: Android decides how it looks.

**Proposal: version B.** Android 17 and newer: Android's own picker, no permission. Up to Android 16: as today. No page of Kontor changes.

## Today
- Only Kontor reads contacts, only in `PhoneContactPicker.kt`, used in two places: customer form („Aus Telefonkontakten übernehmen“) and quick dialog („Aus Telefonkontakten“). The five extra apps do not have the permission.
- The user taps, Android asks for the permission once, the phone's contact list opens, one contact is read. Refused: only the name is taken over.
- With the permission Kontor *could* read all contacts. It reads only the chosen one.

## What Google requires
- From 27.01.2027 apps **that target Android 17** may ask for this permission only if the picker is not enough for them. Kontor targets Android 16, so on that day nothing stops working and no update is blocked by it. It applies as soon as we target 17.
- Google's own page could not be opened from here (network rules); the date is from its deadline table as shown by the search, and several articles agree. Older articles still say 28.10.2026. **Please have the date and the text confirmed in the Play Console.**

## What works where
| | Name | Phone | E-mail | Address | Question for permission |
|---|---|---|---|---|---|
| Today, permission given | yes | yes | yes | yes | once |
| Today, refused | yes | no | no | no | once |
| **Android 17+, new picker** | yes | yes | yes | yes | **never** |
| Up to 16, without permission, whole contact | yes | no | no | no | never |
| Up to 16, without permission, choosing a number | yes, to be tried | yes | no | no | never |

The new picker exists only on Android 17 and newer; Google does not bring it to older phones.

## Versions
- **A: remove the permission everywhere.** Clean in the store listing. But every phone up to Android 16 gets only the name (or name and one number), and the user types the address. That is a step back for people who have it today.
- **B: keep it only up to Android 16** (`android:maxSdkVersion="36"`, meant by Android for exactly this case). Nobody loses anything, on Android 17 the question disappears. The store listing still names the permission for older phones. **Open:** whether Google asks for a declaration for such an entry once we target 17; to be seen in the Play Console then. If yes, A is one line away.
- Not recommended: one after the other (number, then e-mail, then address) on old phones. Three lists for one contact.

## What changes for the user with B
- Android 17+: no question any more; a contact without number, e-mail and address does not appear in the list.
- Several numbers or addresses: as today, the mobile number first, otherwise the first one; the user sees it in the form before saving.
- Cancelled: the form stays as it was.
- **New for everyone:** if a contact cannot be read, today nothing happens and nobody says why. Proposal for the text: „Der Kontakt konnte nicht gelesen werden. Bitte tragen Sie die Angaben ein.“

## Work, after the yes
1. `PhoneContactPicker.kt`: choose the way by Android version; read the picker's answer. One line in the manifest. No new library, no change of the target version.
2. Tests: all fields; only a number; several numbers; street with line breaks; cancelled; no answer; no picker on the phone; phone turned while choosing; typed input stays when the contact has no value for a field.
3. Texts: README (the sentence on the permission), specification. The privacy page is right as it is: only the chosen contact is read.
4. **What only a real phone can show:** the picker itself. The test device here has no Android 17. One phone with 17 and one with 16 or older should try it before it goes out.

## Target 16 on a phone with Android 17 (looked up)
- `ACTION_PICK_CONTACTS`: the reference names no condition on the app's target version, only „Android 17 or higher“ for the phone. **Not said in so many words**, so this is the first thing to try on a real phone.
- For the older `ACTION_PICK` it is said: an app with a lower target gets the new picker with `EXTRA_USE_SYSTEM_CONTACTS_PICKER`.
- `compileSdk` can stay at 36: the action and the extras are plain texts, written into our code as such.
- If the phone does not answer: no crash; the phone's own contact list opens and gives the name. Without any list: the message for the unread contact.
- Once we target 17, Google wants a declaration from every app that asks for the permission; whether an entry only up to Android 16 is exempt is not said.

## Sources
- [Intent, extra for the older way](https://developer.android.com/reference/android/content/Intent#EXTRA_USE_SYSTEM_CONTACTS_PICKER)
- [Contact picker, Android 17](https://developer.android.com/about/versions/17/features/contact-picker)
- [ContactsPickerSessionContract](https://developer.android.com/reference/android/provider/ContactsPickerSessionContract)
- [Choosing a contact on older versions](https://developer.android.com/guide/components/intents-common#Contacts)
- [maxSdkVersion](https://developer.android.com/guide/topics/manifest/uses-permission-element)
- [Google's announcement of the rule](https://developer.android.com/blog/posts/boosting-user-privacy-and-business-protection-with-updated-play-policies)
- [Google Play deadlines](https://support.google.com/googleplay/android-developer/table/12921780) (seen only through the search)
