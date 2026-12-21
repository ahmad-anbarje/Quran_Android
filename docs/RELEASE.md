# Releasing a new version

Building the release bundle (step 2) first checks the app's Quran data against `../Quran_Data`: a copy edited here
stops the build, and the sources' updates and new things are printed in the build output. To see them earlier, or
to take one before releasing: `node tools/check-updates.js` in Quran_Data, or the button on readqurantoday.com/admin/data/.

## 1. Set the version

In `app/build.gradle.kts`, change only this line near the top:

```kotlin
val appVersion = "1.0.4"
```

- Always go up: `1.0.4` → `1.0.5` → … → `1.0.10` → `1.1.0` → `2.0.0`.
- Three numbers, each 0–99.
- Play's hidden version code follows it automatically: `1.2.3` → `10203`.

Then click **Sync Now** in the yellow bar.

## 2. Build the signed bundle

**Android Studio (clicks):**

1. **View → Tool Windows → Build Variants** → set **:app** to **release** (only once).
2. **Build → Generate App Bundles or APKs → Generate Bundles**
   (older versions: **Build → Build Bundle(s) / APK(s) → Build Bundle(s)**).
3. When it finishes, click **locate** in the popup at the bottom right.

The file is `app/build/outputs/bundle/release/app-release.aab`.

No password prompt: the upload key is read from `keystore.properties` (see *Upload key* below).
Set Build Variants back to **debug** before running the app from Android Studio again.

**Terminal (same result):**

```bash
./gradlew bundleRelease
```

## 3. Upload to Play Console

1. **Test and release → Testing → Internal testing → Create new release.**
2. Upload `app-release.aab`. It should show the new version, e.g. **10005 (1.0.5)**.
3. Release notes, one block per language:
   ```
   <ar>
   …
   </ar>
   <en-US>
   …
   </en-US>
   ```
4. **Next** → **Save and publish**. The release build is shrunk with R8, and the bundle carries its own mapping file, so Play needs no separate deobfuscation upload.
5. Update the app on your phone from Play and check it.
6. When it's good, add the same build to **Closed testing** (or **Production**):
   **Create new release → Add from library → pick the version**, then
   **Publishing overview → Send changes for review**.

### Or upload from the terminal

With the Play publishing key in place (below), after `./gradlew bundleRelease`:

```bash
python tools/play_upload.py --track internal --notes docs/release-notes.txt
```

It uploads the bundle with the notes in `docs/release-notes.txt` and leaves the release as a draft on the track,
to be checked and sent from Play Console. `--publish` sends it straight away. Needs `pip install google-api-python-client google-auth`.

### Or from GitHub, with no computer

**Actions → Release to Google Play → Run workflow** builds the signed bundle on GitHub and uploads it with
`tools/play_upload.py`. It takes the version and the notes from the repo, so steps 1 and the notes come first, pushed
to `main`. By default it goes to the internal track as a draft; tick **publish** to send it straight away.
The Quran data checks are skipped there, since `Quran_Data` isn't beside the app.

It needs four secrets in **Settings → Secrets and variables → Actions** (each pasted as text):

- `UPLOAD_KEYSTORE_BASE64`: the upload key's `.jks` file in base64 (PowerShell:
  `[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\Users\ahmad\AndroidKeys\readqurantoday-upload.jks")) | Set-Clipboard`).
- `UPLOAD_STORE_PASSWORD`: its store password.
- `UPLOAD_KEY_PASSWORD`: its key password (leave it out if it's the same as the store password).
- `PLAY_SERVICE_ACCOUNT_JSON`: the whole text of `play-publisher.json`.

The run stops if the bundle isn't signed with the upload key below.

## Play from the terminal

The same key gives three more tools, each a plain command (`pip install google-api-python-client google-auth`):

- `python tools/play_vitals.py [--days 28]`: crash and ANR rates by day, against Play's limits, and the most frequent errors. Play shows nothing until enough people use the app.
- `python tools/play_reviews.py`: the last 7 days' reviews (all Play gives), with any translation to English and the reply.
  `--reply REVIEW_ID "text"` answers one.
- `python tools/play_listing.py pull|push`: the store listing (name, short and full description) per language, in
  `metadata/android/<language>/` as fastlane keeps it. `pull` writes Play's text there; `push` sends the languages
  that differ, after checking Play's length limits. Change the listing in those files and push, never in Play Console,
  or the next push undoes it.

The key's Play Console rights for this: the three release permissions, view app information, manage store presence and
reply to reviews. Vitals also need the Play Developer Reporting API on in Cloud project `read-quran-today-518410`.

## Testing on the phone before a release

Debug builds install as a separate app, `com.readqurantoday.quran.dev`, next to the Play version,
so the Play install is never touched. Run them from Android Studio with Build Variants on **debug**.

## Checking other screen sizes

With the phone connected (USB or wireless debugging) and a debug build made:

```bash
python tools/screens.py
```

It poses the phone as a small phone with the largest font, a foldable, and a tablet upright and on its side,
screenshots each main screen, then puts the phone back. One picture per size lands in `build/screens/`.
In the tablet-on-its-side pictures, the empty band at the top is the phone's camera cutout, not the app.

## Upload key

- Keystore: `C:\Users\ahmad\AndroidKeys\readqurantoday-upload.jks`, with copies in personal cloud storage
- Alias: `upload`
- SHA-256: `74:16:17:19:3C:03:E8:86:19:E4:CD:7A:13:AC:0C:A3:D4:9E:77:2C:69:13:5F:93:45:7F:91:B5:93:AA:E5:55`
- Password: in the saved password file and in the gitignored `keystore.properties` at the project root. Never commit either.

`keystore.properties` (project root, not in git):

```
storeFile=C:/Users/ahmad/AndroidKeys/readqurantoday-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

On a new computer, copy the `.jks` file and recreate `keystore.properties`; without it the release build is unsigned and Play rejects it.

Google keeps the real app signing key (Play App Signing). If the upload key is ever lost, Play support can reset it and the app stays safe.

## Play publishing key

A Google Cloud service account lets `tools/play_upload.py` upload releases. Its key is a `.json` file, as secret as the upload key.

- Kept beside the upload key: `C:\Users\ahmad\AndroidKeys\play-publisher.json`, with a copy in personal cloud storage
- Named in the gitignored `keystore.properties`: `playKey=C:/Users/ahmad/AndroidKeys/play-publisher.json`
- Cloud project `read-quran-today-518410`, account `play-publisher@read-quran-today-518410.iam.gserviceaccount.com`
- Made once: Google Cloud Console → IAM → Service accounts → create one, then Keys → Add key → JSON; in Play Console →
  Users and permissions → Invite new users → the service account's email, with the app's release permissions
