package de.chc.rechnung.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import de.chc.rechnung.domain.VCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Aus Telefonkontakten übernehmen": opens the phone's contact picker and hands back name, phone, e-mail and address of the
 * chosen contact. Nothing is read in the background and nothing leaves the phone.
 *
 * Android 17 and newer (772): Android's own picker gives exactly the chosen contact, no permission is needed or asked for.
 * Up to Android 16 there is no such picker: the contacts permission is asked only at that moment; without it only the name
 * can be taken over. A contact that can't be read is said, the form stays as it is.
 */
@Composable
fun rememberPhoneContactPicker(onPicked: (VCard.Contact) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun unread() = Toast.makeText(context, PhoneContacts.UNREAD, Toast.LENGTH_LONG).show()
    fun take(read: () -> VCard.Contact?) {
        scope.launch {
            val contact = withContext(Dispatchers.IO) { runCatching(read).getOrNull() }
            if (contact != null) onPicked(contact) else unread()
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
        if (uri != null) take { PhoneContacts.read(context, uri) }
    }
    fun openList() = try { pick.launch(null) } catch (e: ActivityNotFoundException) { unread() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        openList() // with or without permission — without it only the name is available
    }
    val systemPick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) take { result.data?.data?.let { PhoneContacts.readPicked(context, it) } }
    }
    return {
        if (PhoneContacts.systemPicker) {
            // No picker on this phone after all: its contact list still gives the name.
            try { systemPick.launch(PhoneContacts.pickIntent()) } catch (e: ActivityNotFoundException) { openList() }
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) openList()
        else permission.launch(Manifest.permission.READ_CONTACTS)
    }
}

object PhoneContacts {
    const val UNREAD = "Der Kontakt konnte nicht gelesen werden. Bitte tragen Sie die Angaben ein."

    /** Android 17 (API 37) brought the picker. Must match maxSdkVersion of READ_CONTACTS in the manifest. Changed only by tests. */
    internal var systemPicker = Build.VERSION.SDK_INT >= 37

    // android.provider.ContactsPickerSessionContract, written out because it needs compileSdk 37.
    internal const val ACTION_PICK_CONTACTS = "android.provider.action.PICK_CONTACTS"
    internal const val EXTRA_DATA_FIELDS = "android.provider.extra.PICK_CONTACTS_REQUESTED_DATA_FIELDS"

    /** One contact with whatever it has of phone, e-mail and address. */
    internal fun pickIntent() = Intent(ACTION_PICK_CONTACTS)
        .putStringArrayListExtra(EXTRA_DATA_FIELDS, arrayListOf(Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE))

    private val COLUMNS = arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA2,
        StructuredPostal.STREET, StructuredPostal.POSTCODE, StructuredPostal.CITY, StructuredPostal.COUNTRY)

    /** The answer of Android's own picker: only the chosen contact's data. It refuses any selection of its own. */
    fun readPicked(context: Context, session: Uri): VCard.Contact? =
        context.contentResolver.query(session, COLUMNS + ContactsContract.Data.DISPLAY_NAME_PRIMARY, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            val name = c.getString(COLUMNS.size).orEmpty()
            c.moveToPosition(-1)
            details(c, name)
        }

    fun read(context: Context, contactUri: Uri): VCard.Contact? {
        val resolver = context.contentResolver
        var id: Long? = null
        var name = ""
        resolver.query(contactUri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) { id = c.getLong(0); name = c.getString(1).orEmpty() }
        }
        val contactId = id ?: return null
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return VCard.Contact(name = name)
        return resolver.query(ContactsContract.Data.CONTENT_URI, COLUMNS, "${ContactsContract.Data.CONTACT_ID} = ?", arrayOf(contactId.toString()), null)
            ?.use { details(it, name) } ?: VCard.Contact(name = name)
    }

    /** All rows of one contact, in the order of [COLUMNS]: a mobile number before others, otherwise the first of each kind. */
    private fun details(c: Cursor, name: String): VCard.Contact {
        var phone = ""; var email = ""; var street = ""; var postal = ""; var city = ""; var country = ""
        while (c.moveToNext()) {
            when (c.getString(0)) {
                Phone.CONTENT_ITEM_TYPE -> c.getString(1)?.takeIf { it.isNotBlank() }?.let { if (phone.isEmpty() || c.getInt(2) == Phone.TYPE_MOBILE) phone = it }
                Email.CONTENT_ITEM_TYPE -> if (email.isEmpty()) email = c.getString(1).orEmpty()
                StructuredPostal.CONTENT_ITEM_TYPE -> if (street.isEmpty() && city.isEmpty()) {
                    street = c.getString(3).orEmpty(); postal = c.getString(4).orEmpty()
                    city = c.getString(5).orEmpty(); country = c.getString(6).orEmpty()
                }
            }
        }
        return VCard.Contact(name = name, street = street.replace("\n", ", "), postalCode = postal, city = city, country = country, email = email, phone = phone)
    }
}
