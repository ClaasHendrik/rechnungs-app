#!/bin/bash
# Run from the root of the repository: bash docs/testing/exc2-checks/one-payment/run.sh
# The pages show the real current day, so the day is set from outside (faketime: apt-get install faketime).
set -e
T=app/src/test/java/de/chc/rechnung/safety/OnePaymentStaysTheSameTest.kt; I=$(mktemp --suffix=.gradle)
trap 'rm -f "$T" "$I"' EXIT
cp docs/testing/exc2-checks/OnePaymentStaysTheSameTest.kt "$T"
cat > "$I" <<'G'
gradle.projectsEvaluated { allprojects { tasks.withType(Test).configureEach { outputs.upToDateWhen { false }; include "**/OnePaymentStaysTheSameTest.class"
  environment "LD_PRELOAD", "/usr/lib/x86_64-linux-gnu/faketime/libfaketimeMT.so.1"; environment "FAKETIME", "@2027-01-15 10:00:00"; environment "DONT_FAKE_MONOTONIC", "1" } } }
G
./gradlew -I "$I" --console=plain --max-workers=4 :app:testGeneralDebugUnitTest
