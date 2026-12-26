# ContentPilot Android project

## ZIP Manager import workflow
- Tap **ZIP Manager → Add ZIP**.
- Choose a Gemini ZIP.
- Confirm extraction.
- The app extracts every entry into its private persistent app storage under `saved_extracted_zips/`.
- It checks ZIP paths to prevent path traversal and limits extraction to 3,000 entries / 500 MB.
- Only after extraction succeeds, the app asks Android's document provider to delete the original ZIP.
- Some providers (for example cloud drives or providers that do not grant delete permission) may refuse deletion. The app reports this clearly; in that case the original ZIP remains and must be deleted manually if desired.
- Imported extracted folders appear under **Saved extracted folders**. You can view recognized metadata, browse extracted files, or permanently delete a saved extracted folder.
- The app's private extracted library is removed if the app is uninstalled. Back up important files before uninstalling.
- The separate **ZIP Files Reader** action reads metadata without extracting or deleting the source ZIP.

## Other features
- Upload opens YouTube Studio or its website.
- Generate opens Gemini or its website.
- Skill File downloads the bundled `skill.v4.zip` to Downloads/ContentPilot and reports whether that downloaded copy exists.

## Build APK without Android Studio
1. Create a GitHub repository.
2. Upload the contents of this project folder, including `.github/workflows/build-apk.yml`.
3. In GitHub, open **Actions → Build ContentPilot APK → Run workflow**.
4. Download the `ContentPilot-debug-apk` artifact after the workflow succeeds.
5. Extract the artifact ZIP and install `app-debug.apk`.

The project is a debug build for testing, not a Play Store release.


## Saved ZIP browsing update
Opening a saved ZIP now shows every detected video file (`.mp4`, `.mov`, `.webm`, `.mkv`) with a **Download video** button. Each video card also provides separate **Copy** controls for its title, description and hashtags when those metadata files are present. If no video file exists, metadata-only folders are shown with copy buttons. Downloaded videos are copied into `Downloads/ContentPilot/Videos/`.
