# Build the app with your own signing key and a new app id

No real key or password is in this repo. Create your own and keep them outside the repo (never commit `*.jks`, `*.keystore` or password files).

## 1. Tools
JDK 21, Android SDK (platform 35, build-tools with `apksigner` and `aapt2`), Gradle 8.7. Set `JAVA_HOME`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`, and put the JDK `bin`, Gradle `bin` and `platform-tools` on `PATH`.
On a small machine (2 GB RAM) keep the Gradle heap small and use `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`.

## 2. Generate a keystore and a random password
```bash
umask 077
PW="$(python3 -c 'import secrets;print(secrets.token_urlsafe(24))')"
printf '%s' "$PW" > my-release.jks.password.txt        # keep this file private, outside the repo
keytool -genkeypair -keystore my-release.jks -storepass "$PW" -keypass "$PW" \
  -alias reclone -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=My Quran App, O=Private"
keytool -list -v -keystore my-release.jks -storepass "$PW" | grep -E "Alias|SHA256"   # note the fingerprint
```
The alias must be `reclone` (build.gradle.kts reads that alias). The key password equals the store password (`RECLONE_KS_PASS`).

## 3. Build with environment overrides
These variables are read by `app/build.gradle.kts` and the manifest:

| Variable | Meaning | Default when unset |
|---|---|---|
| `RECLONE_KS` | path to your keystore | debug key |
| `RECLONE_KS_PASS` | store and key password | none |
| `RECLONE_ID_SUFFIX` | applicationId suffix of the `online` flavor | `.apiaudioreclone` |
| `RECLONE_APP_LABEL` | launcher name | `Quran Memorization Online` |

The final id is `com.example.quranoffline` + suffix. A different suffix and a different key make Android install it as a separate app with its own data, next to any other build.

```bash
export RECLONE_KS=$PWD/my-release.jks
export RECLONE_KS_PASS="$(cat my-release.jks.password.txt)"
export RECLONE_ID_SUFFIX=".apiaudioreclone.mine"
export RECLONE_APP_LABEL="Quran Memorization Online (mine)"
gradle --no-daemon -Pkotlin.compiler.execution.strategy=in-process :app:assembleOnlineRelease \
  -x lintVitalOnlineRelease -x lintVitalAnalyzeOnlineRelease -x lintVitalReportOnlineRelease
```
Output: `app/build/outputs/apk/online/release/app-online-release.apk`.

## 4. Verify
```bash
BT=$ANDROID_HOME/build-tools/<version>
$BT/apksigner verify --print-certs app/build/outputs/apk/online/release/app-online-release.apk | grep SHA-256   # must equal the fingerprint from step 2
$BT/aapt2 dump badging app/build/outputs/apk/online/release/app-online-release.apk | grep -E "^package|application-label:"   # id and launcher name
```
Check that the package name ends with your suffix and the label is yours.

## 5. Notes
- Keep a private backup of the keystore and its password. Lose either and you cannot update the app in place.
- The FileProvider authority is `${applicationId}.exports`, so it follows the new id. The code holds no API keys tied to the package name or certificate.
- Do not commit the keystore or password. `git ls-files | grep -iE "jks|keystore|password"` should print nothing.
