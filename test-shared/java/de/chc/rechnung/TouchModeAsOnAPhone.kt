package de.chc.rechnung

import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowViewRootImpl
import org.robolectric.shadows.ShadowWindowManagerGlobal

/**
 * A window asks the window service whether the phone is used by touch. With Android 14 Robolectric's service always
 * says no, although views, and tests that ask, are told yes. Android then takes its keyboard path: a new window puts
 * the focus into its first field, which a phone with Android 9 or newer does not do in touch mode.
 *
 * Here the window gets the same answer as everything else. A test for keyboard use still calls
 * `InstrumentationRegistry.getInstrumentation().setInTouchMode(false)`.
 *
 * Switched on for all unit tests by test-shared/resources/de/chc/robolectric.properties.
 */
@Implements(className = "android.view.ViewRootImpl", isInAndroidSdk = false)
class TouchModeAsOnAPhone : ShadowViewRootImpl() {
    @Implementation(minSdk = 34) // on Android 10 Robolectric gives the right answer itself; 11 to 13 are not used in our tests
    fun isInTouchMode(): Boolean = ShadowWindowManagerGlobal.getInTouchMode()
}
