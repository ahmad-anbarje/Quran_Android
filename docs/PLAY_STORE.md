# Google Play publishing notes

Everything needed to fill in the Play Console for **The Great Quran / القرآن العظيم** (`com.readqurantoday.quran`).

## Store art

Made by `python tools/render_store_art.py` into `store/`:

- `icon-512.png` — app icon (512×512)
- `feature-graphic-1024x500.png` — feature graphic
- `trailer-cover-1280x720.png` — the promo video's cover on YouTube, which Play's website shows behind the app's name; set with `../Quran_Ad/publish/cover.py`

Screenshots: take at least 2 phone screenshots on the device (menu, reader, player, dark mode, downloads).

### Taking screenshots

The set lives in `store/screenshots/<language>/`, 2–8 per language, numbered in the order Play shows them, exactly 1080×1920 PNG or JPEG without transparency. `python tools/play_screenshots.py push` puts them on Play. Every language has its own words over the picture; the screens under them are English in all but Arabic.

They are made in `../Quran_Ad`: each is a line of words over a real screen (`src/store/Shot.tsx`, words in `src/store/words.ts`, `node store.mjs`). `phone.py` there takes the screens from the phone; the bars hide by themselves after a few seconds, so shots of the bars come right after a tap.

### Promo video

In place since 27 Dec 2026, made in `../Quran_Ad` (`AdWide`): its link is `video.txt` in each `metadata/android/<language>/`, pushed with the texts.

Play takes a YouTube link, not a file: **Grow users → Store presence → Main store listing → Video**. It plays above the screenshots, from the feature graphic.

- Upload to YouTube as **Public** or **Unlisted**, never Private.
- **Monetisation off** (no ads), not age-restricted, embedding allowed.
- Paste the plain watch link, e.g. `https://www.youtube.com/watch?v=…`, not a Shorts or playlist link.
- 30 seconds to 2 minutes; the first seconds matter most, so open on the recited word lighting up.
- Landscape (16:9) fills the player best. A portrait phone recording works, but plays boxed with bars on the sides.
- One video serves every language. Captions in both Arabic and English, or a separate video per custom store listing.

## Store listing

Play search reads the name, the short description and the full description, in that order of weight. The name alone ("The Great Quran") is words thousands of apps share, so each field also carries what people type: «القرآن الكريم», Holy Quran, mushaf, Tajweed, tafsir, translation, word by word. Said once each, in sentences; repeated keywords are against Play's policy.

The listing itself (name, short and full description, per language) lives in `metadata/android/<language>/` and goes to Play with `python tools/play_listing.py push` (docs/RELEASE.md). Play's tags: Books & reference, Education, Religious text.

**Category:** Books & Reference  **Contact email:** readqurantoday@outlook.com  **Website:** https://readqurantoday.com

**Privacy policy URL:** https://readqurantoday.com/privacy/

## App content answers

**Ads:** No ads.

**Sign-in details** (formerly App access): **Yes**, restricted, since Quran ID is an SSO sign-in. Reviewers can't create accounts, so give a dedicated test Quran ID account (made on quran.com, used for nothing else), named "Quran ID test account (optional sync)", with: "Everything in the app works without an account. Signing in is optional and only syncs saved pages and the last page read. To test it: open Settings, tap "Sign in with Quran ID", and sign in on the Quran.com page that opens with the email and password above. Then save a page with the bookmark button; it appears in the account's bookmarks on quran.com." Keep its password current, or reviews of later updates fail.

**Target audience:** 13+ (not designed for children, so the Families policy does not apply). Religious text, suitable for everyone.

**Content rating questionnaire:** Category *Reference, News, or Educational*. Answer **No** to violence, sexual content, language, drugs, gambling, user-to-user interaction, location sharing, and purchases. Expected result: Everyone / PEGI 3.

**Government app / financial / health features:** No.

### Data safety

Data collected: **Yes**. Shared with third parties: **No** (see Quran ID below). Encrypted in transit: **Yes** (HTTPS). Accounts: *My app does not allow users to create an account*; users **can** log in with accounts made outside the app → *Other*: "Optional Quran ID account, created by the user on quran.com (Quran Foundation)". Users can request deletion: **Yes**, link `https://readqurantoday.com/privacy/` (reports by email; Quran ID data in the reader's Quran.com account). None of the types below is processed ephemerally.

Collected in two optional cases only, a report and a Quran ID sign-in; purpose **App functionality**, and **Account management** for Quran ID:

| Data type (Play name) | Collected | Required? | Purpose |
|---|---|---|---|
| Personal info → Email address | Yes | Optional | Reply to the report |
| App activity → Other user-generated content (the message) | Yes | Optional (only if user sends) | App functionality |
| Photos and videos → Photos (screenshots added to a report, deleted after 90 days) | Yes | Optional (only if user adds them) | App functionality |
| App info and performance → Diagnostics (app version, device model, Android version, theme, reciter, screen size, last page) | Yes | Optional (only if user sends) | App functionality |
| Personal info → Name | Yes | Optional (only if user signs in with Quran ID) | Account management |
| Personal info → User IDs (the Quran ID account identifier) | Yes | Optional (only if user signs in) | Account management |
| App activity → Other actions (saved pages, last page read) | Yes | Optional (only if user signs in) | App functionality |
| Device or other IDs | No | | |
| Location, contacts, files, videos, financial, health | No | | |

The IP address is kept with a report only to block spam and is not used to find location, so declare **No** for location.

Reading position, bookmarks, settings and downloads stay on the device and are not "collected", unless the reader signs in with Quran ID: then saved pages and the last page go to their own Quran Foundation account. That transfer is started by the reader signing in and is what they ask for, so under Play's user-initiated exemption it is not declared as **sharing**; the name and account ID come back from Quran Foundation to show who is signed in. The privacy policy (readqurantoday.com/privacy) says all of this.

### Foreground service declaration

Type **Media playback** (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`).

> The app plays Quran recitation audio chosen by the user. Playback continues when the screen is off or the user leaves the app, with a media notification to pause, skip, or stop. Without the foreground service, audio would stop when the app goes to the background.

Video: https://readqurantoday.com/review/android-background-playback.mp4 (16 s: play in the reader, go home while it plays, pause and resume from the notification). It lives in the website's `public/review/`; keep it there, since Play checks it again.

### Permissions

- `INTERNET` — stream and download recitations, send reports, and sync with Quran ID when signed in
- `POST_NOTIFICATIONS` — declared but never asked for: the player's lock-screen and quick-settings controls come from its media session, which needs no permission, and download progress is shown by Android's own downloads
- `WRITE_EXTERNAL_STORAGE` (maxSdk 28) — save audio to Download on Android 9 and older

## Content rights checklist

Before publishing confirm, and be ready to show if Play asks:

- [ ] **KFGQPC Madinah Mushaf fonts** (King Fahd Glorious Quran Printing Complex) — free for distribution unmodified; keep their credit in the app.
- [ ] **Reciter audio** — permission or licence from each audio source used on the CDN.
- [ ] **Tanzil Quran text** — CC BY 3.0, used unmodified, credited in *Settings → Credits*.
- [ ] Cairo font (OFL 1.1), AndroidX / Media3 / ColorPicker (Apache 2.0) — credited in the app.

## Releasing

Build and upload steps, versioning and the upload key: see [RELEASE.md](RELEASE.md).
