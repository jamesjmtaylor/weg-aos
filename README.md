# Worldwide Equipment Guide

This Android app is an offline copy of the WEG export: 2,510 land, 1,225 air and
470 sea records, with 12,188 photos. Search by model, role or origin, open a record
to browse its photos and collapsible specification sections, or use Cards for a timed or untimed study set.
The app requires no internet permission.

Build with `./gradlew :app:assembleDebug` from the repository root. The APK is
`app/build/outputs/apk/debug/app-debug.apk` and runs on Android 13 or later.
The packaged photos make the debug APK about 450 MB.

Gradle's `prepareCatalog` task reads every record in the checked-in
`WEG_Data_20261216-191458Z` directory. `app/support-catalog.txt` supplies reviewed
display names, roles and short descriptions for 41 entries; every other record uses
the export title, type and notes. The export supplies origins, introduction dates,
proliferation, every specification section (including Fire Control, Protection and
Communications), domains, edition date and photos. Only the generated catalog and
referenced images are
packaged, not the source indexes or raw records.

Run `./gradlew :app:testDebugUnitTest` for search and deck tests. With a test
emulator connected, `./gradlew :app:connectedDebugAndroidTest` also checks the
packaged data, image decoding, navigation and flashcard flow.

For Compose previews, select the **debug** build variant and open
`app/src/debug/java/com/jamesjmtaylor/weg2015/ScreenPreviews.kt` in Android Studio's
**Split** or **Design** view. Browse previews cover each collection, a tablet grid,
a search match, an empty search, and an open record. The previews use sample
records and collection icons in place of photos.

## Google Play listing images

Install Pillow with `python3 -m pip install -r scripts/requirements-play-store.txt`.
To build the debug app, run it, and capture genuine app screens on phone, tablet and
foldable emulators:

```sh
python3 scripts/play_store_assets.py capture --foldable-avd YOUR_FOLDABLE_AVD_ID
```

The script creates the `medium_phone` and `medium_tablet` AVDs when the installed
Android CLI supports those profiles. Create a foldable AVD in Android Studio Device
Manager if needed, then pass its AVD ID with `--foldable-avd`. It captures the Land,
Air, Cards setup and active study screens, then generates a 512x512 icon, 1024x500
feature graphic and optimized JPEG screenshots under `build/play-store-assets/en-US/`.
Phone and tablet screenshots are in `phoneScreenshots/` and `tenInchScreenshots/`;
foldable captures are kept separately in `foldableScreenshots/`. This script only
generates assets; upload and publishing are separate steps.

To process screenshots you have already captured, use `generate` with
`--phone-screenshots-dir`, `--tablet-screenshots-dir` and/or
`--foldable-screenshots-dir`. Each supplied directory must contain 2-8 real app
screenshots.
