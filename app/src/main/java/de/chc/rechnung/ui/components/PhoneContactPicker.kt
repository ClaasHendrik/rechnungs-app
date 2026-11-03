package de.chc.rechnung.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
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
 * "Aus Telefonkontakten übernehmen": opens the phone's contact picker and hands
 * back name, phone, e-mail and address of the chosen contact. The contacts
 * permission is asked only at that moment; without it only the name can be
 * taken over. Nothing is read in the background and nothing leaves the phone.
 */
@Composable
fun rememberPhoneContactPicker(onPicked: (VCard.Contact) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val contact = withContext(Dispatchers.IO) { runCatching { PhoneContacts.read(context, uri) }.getOrNull() }
            if (contact != null) onPicked(contact)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        pick.launch(null) // with or without permission — without it only the name is available
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) pick.launch(null)
        else permission.launch(Manifest.permission.READ_CONTACTS)
    }
}

object PhoneContacts {
    fun read(context: Context, contactUri: Uri): VCard.Contact? {
        val resolver = context.contentResolver
        var id: Long? = null
        var name = ""
        resolver.query(contactUri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) { id = c.getLong(0); name = c.getString(1).orEmpty() }
        }
        val contactId = id ?: return null
        var phone = ""; var email = ""; var street = ""; var postal = ""; var city = ""; var country = ""
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA2,
                    ContactsContract.CommonDataKinds.StructuredPostal.STREET, ContactsContract.CommonDataKinds.StructuredPostal.POSTCODE,
                    ContactsContract.CommonDataKinds.StructuredPostal.CITY, ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY),
                "${ContactsContract.Data.CONTACT_ID} = ?", arrayOf(contactId.toString()), null
            )?.use { c ->
                while (c.moveToNext()) {
                    when (c.getString(0)) {
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            val isMobile = c.getInt(2) == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                            if (phone.isEmpty() || isMobile) phone = c.getString(1).orEmpty()
                        }
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> if (email.isEmpty()) email = c.getString(1).orEmpty()
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> if (street.isEmpty() && city.isEmpty()) {
                            street = c.getString(3).orEmpty(); postal = c.getString(4).orEmpty()
                            city = c.getString(5).orEmpty(); country = c.getString(6).orEmpty()
                        }
                    }
                }
            }
        }
        return VCard.Contact(name = name, street = street.replace("\n", ", "), postalCode = postal, city = city, country = country, email = email, phone = phone)
    }
}
