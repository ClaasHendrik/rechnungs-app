package de.chc.rechnung.safety

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.VCard
import de.chc.rechnung.ui.components.PhoneContacts
import de.chc.rechnung.ui.components.rememberPhoneContactPicker
import de.chc.rechnung.ui.screens.CustomerForm
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/**
 * Choosing a contact: from Android 17 on with the system's picker and without a permission, before that as always. The picker and
 * the phone's contacts are stand-ins here; the real picker has to be tried on a phone with Android 17. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class PhoneContactPickerTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val session = Uri.parse("content://com.android.contacts.picker.sessions/sessions/1")
    private val contact = contactUri(7)
    private var picked: VCard.Contact? = null
    private val pages by lazy { StateRestorationTester(compose) }
    private val asked = mutableListOf<String>()
    private var answer: (Any?) -> Any? = { null }
    private var waiting = -1
    private val before = PhoneContacts.systemPicker

    /** Answers like the page Android opens; [answer] = [LATER] leaves it open until [reply]. */
    private val registry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            asked += when (input) { is Intent -> input.action!!; null -> "list"; else -> input.toString() }
            val a = answer(input)
            if (a === LATER) { waiting = requestCode; return }
            if (a is ActivityResult) dispatchResult(requestCode, a.resultCode, a.data) else @Suppress("UNCHECKED_CAST") dispatchResult(requestCode, a as O)
        }
    }

    class Contacts : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, p: Array<out String>?, sel: String?, args: Array<out String>?, sort: String?): Cursor? {
            if (failing) throw SecurityException("TEST")
            if (uri.authority!!.endsWith("sessions") && (sel != null || args != null)) throw UnsupportedOperationException()
            return MatrixCursor(p).apply { rows.forEach { r -> addRow(p!!.map { r[it] }) } }
        }
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, v: ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
    }

    @Before fun setUp() {
        rows = emptyList(); failing = false
        Robolectric.setupContentProvider(Contacts::class.java, "com.android.contacts.picker.sessions")
        Robolectric.setupContentProvider(Contacts::class.java, ContactsContract.AUTHORITY)
    }
    @After fun reset() { PhoneContacts.systemPicker = before }

    private fun row(mime: String, vararg v: Pair<String, Any?>) = mapOf(ContactsContract.Data.MIMETYPE to mime, ContactsContract.Data.DISPLAY_NAME_PRIMARY to "TEST Maria Muster", ContactsContract.Contacts._ID to 7L, *v)
    private fun number(n: String, type: Int) = row(Phone.CONTENT_ITEM_TYPE, Phone.NUMBER to n, Phone.TYPE to type)
    private val mail = row(Email.CONTENT_ITEM_TYPE, Email.ADDRESS to "test@example.org")
    private val home = row(StructuredPostal.CONTENT_ITEM_TYPE, StructuredPostal.STREET to "TEST-Weg 4\nHinterhaus", StructuredPostal.POSTCODE to "12345", StructuredPostal.CITY to "TEST-Dorf", StructuredPostal.COUNTRY to "Deutschland")
    private val full get() = listOf(number("030 000", Phone.TYPE_HOME), number("0151 000", Phone.TYPE_MOBILE), mail, home)
    private val everything = VCard.Contact("TEST Maria Muster", "TEST-Weg 4, Hinterhaus", "12345", "TEST-Dorf", "Deutschland", "test@example.org", "0151 000")

    private fun tap(new: Boolean) {
        PhoneContacts.systemPicker = new
        pages.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }) {
                val pick = rememberPhoneContactPicker { picked = it }; TextButton(onClick = pick) { Text("Kontakt") }
            }
        }
        compose.onNodeWithText("Kontakt").performClick(); compose.waitForIdle()
    }
    private fun ok(uri: Uri?) = ActivityResult(Activity.RESULT_OK, Intent().setData(uri))
    private fun arrived() { compose.waitUntil(10_000) { compose.waitForIdle(); picked != null }; assertNull(ShadowToast.getLatestToast()) }
    private fun said() { compose.waitUntil(10_000) { compose.waitForIdle(); ShadowToast.getLatestToast() != null }
        assertEquals("Der Kontakt konnte nicht gelesen werden. Bitte tragen Sie die Angaben ein.", ShadowToast.getTextOfLatestToast()); assertNull(picked) }

    // ---- Android 17 and newer
    @Test fun newPickerGivesEverythingWithoutAPermission() {
        rows = full; var fields: List<String>? = null
        answer = { fields = (it as Intent).getStringArrayListExtra("android.provider.extra.PICK_CONTACTS_REQUESTED_DATA_FIELDS"); ok(session) }
        tap(new = true); arrived()
        assertEquals(everything, picked); assertEquals(listOf("android.provider.action.PICK_CONTACTS"), asked)
        assertEquals(setOf(Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE), fields!!.toSet())
    }
    @Test fun onlyANumberLeavesTypedInputAlone() {
        rows = listOf(number("030 000", Phone.TYPE_HOME)); answer = { ok(session) }; tap(new = true); arrived()
        val typed = CustomerForm(name = "TEST", street = "TEST-Allee", houseNumber = "9", city = "TEST-Stadt", email = "alt@example.org")
        assertEquals(typed.copy(name = "TEST Maria Muster", phone = "030 000"), typed.fromContact(picked!!))
    }
    /** An entry without a number never replaces one that is there, whatever its kind and place. */
    @Test fun anEmptyMobileEntryReplacesNothing() {
        rows = listOf(number("", Phone.TYPE_HOME), number("030 000", Phone.TYPE_HOME), number(" ", Phone.TYPE_MOBILE), row(Phone.CONTENT_ITEM_TYPE, Phone.NUMBER to null, Phone.TYPE to Phone.TYPE_MOBILE))
        answer = { ok(session) }; tap(new = true); arrived(); assertEquals("030 000", picked!!.phone)
    }
    @Test fun cancelledChangesNothing() {
        answer = { ActivityResult(Activity.RESULT_CANCELED, null) }; tap(new = true); repeat(5) { Thread.sleep(50); compose.waitForIdle() }
        assertNull(picked); assertNull(ShadowToast.getLatestToast())
    }
    @Test fun anEmptyAnswerIsSaid() { answer = { ok(session) }; tap(new = true); said() }
    @Test fun noAddressInTheAnswerIsSaid() { answer = { ok(null) }; tap(new = true); said() }
    @Test fun aRefusedAnswerIsSaid() { failing = true; answer = { ok(session) }; tap(new = true); said() }
    @Test fun withoutThePickerThePhonesListIsOpened() {
        rows = full; answer = { if (it is Intent) throw ActivityNotFoundException() else contact }; tap(new = true); arrived()
        assertEquals(VCard.Contact("TEST Maria Muster"), picked); assertEquals(listOf("android.provider.action.PICK_CONTACTS", "list"), asked)
    }
    @Test fun withoutAnyListItIsSaid() { answer = { throw ActivityNotFoundException() }; tap(new = true); said() }
    /** The page is built anew while Android's picker is open. */
    @Test fun turnedWhileChoosing() {
        rows = full; answer = { LATER }; tap(new = true)
        pages.emulateSavedInstanceStateRestore(); compose.runOnUiThread { registry.dispatchResult(waiting, Activity.RESULT_OK, Intent().setData(session)) }
        arrived(); assertEquals(everything, picked)
    }

    // ---- up to Android 16, as before
    @Test fun olderPhoneWithThePermission() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS); rows = full; answer = { contact }; tap(new = false); arrived()
        assertEquals(everything, picked); assertEquals(listOf("list"), asked)
    }
    @Test fun olderPhoneRefusedGivesTheName() {
        rows = full; answer = { if (it == null) contact else false }; tap(new = false); arrived()
        assertEquals(VCard.Contact("TEST Maria Muster"), picked); assertEquals(listOf(Manifest.permission.READ_CONTACTS, "list"), asked)
    }
    @Test fun olderPhoneUnreadIsSaid() { failing = true; answer = { if (it == null) contact else false }; tap(new = false); said() }

    /** The permission ends exactly where the picker begins. */
    @Test fun permissionOnlyUpToAndroid16() {
        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertEquals("36", Regex("READ_CONTACTS\"\\s+android:maxSdkVersion=\"(\\d+)\"").find(manifest)?.groupValues?.get(1))
    }

    private companion object {
        val LATER = Any()
        var rows = listOf<Map<String, Any?>>()
        var failing = false
        fun contactUri(id: Long): Uri = android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
    }
}
