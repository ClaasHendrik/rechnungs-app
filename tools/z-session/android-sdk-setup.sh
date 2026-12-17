set -e
cd "${1:-.}"  # folder that holds the repo checkout as ./repo
for i in 1 2 3; do curl -sSfL -o cmdline-tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip && break; sleep 20; done
mkdir -p /opt/android-sdk/cmdline-tools
unzip -q -o cmdline-tools.zip -d /opt/android-sdk/cmdline-tools
rm -rf /opt/android-sdk/cmdline-tools/latest; mv /opt/android-sdk/cmdline-tools/cmdline-tools /opt/android-sdk/cmdline-tools/latest
export ANDROID_HOME=/opt/android-sdk
yes | /opt/android-sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$ANDROID_HOME "platform-tools" "platforms;android-36" "build-tools;36.0.0" >/dev/null
echo "sdk.dir=/opt/android-sdk" > repo/local.properties
mkdir -p ~/.gradle/init.d
cat > ~/.gradle/init.d/mirror.gradle <<'G'
settingsEvaluated { settings ->
    settings.dependencyResolutionManagement {
        repositories.clear()
        repositories {
            maven { url 'https://maven-central.storage-download.googleapis.com/maven2/' }
            google()
            mavenCentral()
        }
    }
}
G
cd repo && ./gradlew --max-workers=2 -q compileGeneralDebugKotlin 2>&1 | tail -20
echo SDK_AND_COMPILE_DONE
