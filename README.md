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
python3 scripts/play_store_assets.py capture
```

The script creates the `medium_phone`, `medium_tablet`, and `fold` AVDs when the installed
Android CLI supports those profiles. It captures the Land, Air, Cards setup and active
study screens on phones and tablets. On foldables it captures the Land screen unfolded
at 1:1 and 4:3, then folded on the outer display in portrait at 10:16. It generates a
512x512 icon, 1024x500 feature graphic and optimized JPEG screenshots under
`build/play-store-assets/en-US/`. Phone and tablet screenshots are in
`phoneScreenshots/` and `tenInchScreenshots/`; the three foldable screenshots are named
`f01.jpg` through `f03.jpg` in `foldableScreenshots/`. Upload and publishing are separate.

To process screenshots you have already captured, use `generate` with
`--phone-screenshots-dir`, `--tablet-screenshots-dir` and/or
`--foldable-screenshots-dir`. Phone and tablet directories must contain 2-8 real app
screenshots. The foldable directory must contain exactly three: an unfolded 1:1
screen, an unfolded 4:3 screen, and the outer folded screen in portrait at 10:16.
Each foldable source must be 960-3,840 px on both sides; generated JPEGs are
optimized to stay within 8 MB and named `f01.jpg` through `f03.jpg`.
