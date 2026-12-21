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
