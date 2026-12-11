# Google Play publishing notes

Everything needed to fill in the Play Console for **The Great Quran / القرآن العظيم** (`com.readqurantoday.quran`).

## Store art

Made by `python tools/render_store_art.py` into `store/`:

- `icon-512.png` — app icon (512×512)
- `feature-graphic-1024x500.png` — feature graphic

Screenshots: take at least 2 phone screenshots on the device (menu, reader, player, dark mode, downloads).

### Taking screenshots

The set lives in `store/screenshots/ar/` and `store/screenshots/en/`, 2–8 per language, numbered in upload order. Play takes exactly 9:16 (or 16:9), each side 320–3840 px, so a tall phone (1440×3120) is shot at 1080×1920 instead:

```bash
adb shell wm size 1080x1920
adb shell wm density 420
```

Then, with the `.dev` build installed:

```bash
adb shell screencap -p /sdcard/s.png
adb pull /sdcard/s.png
```

Put the phone back afterwards; a restart does not undo either:

```bash
adb shell wm size reset
adb shell wm density reset
```

Play takes PNG only without transparency, and `screencap` writes it with an alpha channel: save each one again as 24-bit before uploading.

Tips: a tap opens the menus but they close themselves a moment later, so open them and capture straight away. A recitation started mid-page puts the lit word, with its phonetic label, in the middle of the shot.

### Promo video (optional)

Play takes a YouTube link, not a file: **Grow users → Store presence → Main store listing → Video**. It plays above the screenshots, from the feature graphic.

- Upload to YouTube as **Public** or **Unlisted**, never Private.
- **Monetisation off** (no ads), not age-restricted, embedding allowed.
- Paste the plain watch link, e.g. `https://www.youtube.com/watch?v=…`, not a Shorts or playlist link.
- 30 seconds to 2 minutes; the first seconds matter most, so open on the recited word lighting up.
- Landscape (16:9) fills the player best. A portrait phone recording works, but plays boxed with bars on the sides.
- One video serves every language. Captions in both Arabic and English, or a separate video per custom store listing.

## Store listing

Play search reads the name, the short description and the full description, in that order of weight. The name alone ("The Great Quran") is words thousands of apps share, so each field also carries what people type: «القرآن الكريم», Holy Quran, mushaf, Tajweed, tafsir, translation, word by word. Said once each, in sentences; repeated keywords are against Play's policy.

**App name (≤ 30 chars)**

- en: The Great Quran: Word by Word
- ar: القرآن العظيم: مصحف المدينة

**Short description (≤ 80 chars)**

- en: Madinah Mushaf with word-by-word recitation, Tajweed, tafsir and translations.
- ar: القرآن الكريم بمصحف المدينة: تلاوة تُضيء كل كلمة، مع التجويد والتفسير والترجمات

**Full description**

en:

> The Great Quran is the Holy Quran (Al-Quran Al-Kareem) in the Madinah Mushaf, exactly as printed, page by page, in clear sharp type on any screen.
>
> - Pinch to zoom up to three times, and the text stays sharp at every size
> - Tajweed mushaf: every rule in its colour, and a card naming the rules of any word
> - Tafsir al-Muyassar and 120+ translations of the Quran, following the recitation ayah by ayah
> - Word by word: each word's meaning under its pronunciation
> - A daily reading goal, khatma progress and reading statistics, and the surahs memorised (hifz)
> - Each word lights up as it is recited, with its pronunciation in Latin letters above it
> - Hear any word on its own to learn how it is said
> - Hold any word to start the recitation from it
> - Repeat an ayah, a page or a surah to memorise, and set the recitation speed
> - Five recitations: Maher al-Muaiqly (two), Mishari al-Afasy, Yasser Ad-Dussary, Saad al-Ghamdi
> - Download for offline listening, or save the recitation to your phone
> - Keeps playing with the screen off, with controls on the lock screen and in quick settings
> - Search the Quran by word, surah or page
> - Save pages and continue where you left off
> - Light, dark or follow the phone, with your own colours and text weight
> - Turn pages by sliding or with a paper page-turn
> - Arabic and English interface

ar:

> «القرآن العظيم» هو القرآن الكريم بمصحف المدينة المنورة كما هو مطبوع، صفحةً صفحة، بخط واضح على كل الشاشات.
>
> - كبّر الصفحة بإصبعين حتى ثلاثة أضعاف، ويبقى الخط واضحًا حادًّا في كل حجم
> - مصحف التجويد الملوّن: كل حكم بلونه، وبطاقة تسمّي أحكام أي كلمة
> - التفسير الميسّر وأكثر من ١٢٠ ترجمة لمعاني القرآن، تتبع التلاوة آيةً آية
> - كلمة بكلمة: معنى كل كلمة تحت نطقها
> - ورد يومي للقراءة، ومتابعة الختمة وإحصاءات القراءة، والسور المحفوظة
> - تُضاء كل كلمة لحظة تلاوتها، ويظهر نطقها بالحروف اللاتينية فوقها
> - استمع إلى أي كلمة وحدها لتتعلّم نطقها
> - اضغط مطوّلًا على أي كلمة لتبدأ التلاوة منها
> - تكرار الآية أو الصفحة أو السورة للحفظ، مع التحكّم في سرعة التلاوة
> - خمس تلاوات: ماهر المعيقلي (تلاوتان)، مشاري العفاسي، ياسر الدوسري، سعد الغامدي
> - التنزيل للاستماع دون إنترنت، أو حفظ التلاوة في الهاتف
> - تستمر التلاوة والشاشة مغلقة، مع أزرار التحكّم في شاشة القفل ولوحة الإعدادات السريعة
> - البحث في القرآن بالكلمة أو السورة أو الصفحة
> - حفظ الصفحات والمتابعة من حيث توقفت
> - مظهر فاتح وداكن وحسب النظام، مع تخصيص الألوان وسماكة الخط
> - تقليب الصفحات بالسحب أو بحركة تقليب الورق
> - واجهة عربية وإنجليزية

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
