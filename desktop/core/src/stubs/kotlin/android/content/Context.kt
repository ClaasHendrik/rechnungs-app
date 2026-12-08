package android.content

import android.content.res.AssetManager

/** Compile-only stub (D-W13): shared PostalDirectory.init(Context) exists on the desktop but is never called –
 *  the desktop loads the PLZ data with PostalDirectory.initFrom (see de.chc.kontor.desktop.logic.Plz). */
abstract class Context { abstract val assets: AssetManager }
