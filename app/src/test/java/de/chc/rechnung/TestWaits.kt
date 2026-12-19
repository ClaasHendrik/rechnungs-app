package de.chc.rechnung

/**
 * 760 (M #42): one test-only wait for "the UI shows X" in every Compose test. Each test class runs in a fresh JVM
 * (forkEvery = 1), so its first screen is drawn cold; with two test JVMs and the build sharing four cores this took
 * longer than the old 10–30 s waits now and then (R081, Guide744, Style* timeouts). A passing test does not wait
 * longer – waitUntil returns as soon as the condition holds; only a real hang fails later. Waits that are expected to
 * fail (runCatching { … } checks for something that may be absent) keep their own short timeouts.
 */
const val UI_WAIT_MS = 90_000L
