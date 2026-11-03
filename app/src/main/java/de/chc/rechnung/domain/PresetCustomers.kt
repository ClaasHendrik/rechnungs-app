package de.chc.rechnung.domain

import de.chc.rechnung.BuildConfig
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer

/**
 * Customer list preloaded in the build for the first user (BuildConfig.PRESET
 * = "loechner"; empty in the marketable version). Read once from
 * assets/preset/kunden.csv (customer number; name; street; house no.; PLZ;
 * town; note). Numbers already present on the device are skipped, so nothing
 * typed in by hand is overwritten. Uncertain entries get a note "Bitte prüfen: …".
 */
object PresetCustomers {
    private const val FLAG = "presetCustomersLoaded_v1"

    suspend fun ensure(app: RechnungApp) {
        if (BuildConfig.PRESET != "loechner") return
        if (app.settingsRepository.markOnce(FLAG)) return
        val text = runCatching { app.assets.open("preset/kunden.csv").bufferedReader(Charsets.UTF_8).readText() }.getOrNull() ?: return
        val dao = app.database.customerDao()
        val existing = dao.allNumbers().toSet()
        for (c in parse(text)) {
            if (c.customerNumber in existing) continue
            dao.upsert(c)
        }
    }

    fun parse(csv: String): List<Customer> = csv.removePrefix("﻿").lines().drop(1).mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val f = line.split(';').map { it.trim() }
        if (f.size < 6 || f[0].isEmpty() || f[1].isEmpty()) return@mapNotNull null
        val hint = f.getOrNull(6).orEmpty()
        Customer(
            customerNumber = f[0], name = f[1], street = f[2], houseNumber = f[3], postalCode = f[4], city = f[5],
            notes = if (hint.isEmpty()) "" else "Bitte prüfen: $hint"
        )
    }
}
