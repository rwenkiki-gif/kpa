# KPA Service Android — v1.2.0 (KPA BRAIN)

## New: KPA BRAIN learning foundation
- Private on-device learning memory stored in Android SharedPreferences.
- User can correct an answer; the exact question/correction is saved and reused on the same question.
- Logs business activity summaries and status changes to help build a future learning history.
- Shows how many corrections and activity records have been learned/logged.
- Keeps business data and learning memory separate.
- Does not change source code, APK files, prices, payments, customer records, or workflow rules on its own.

## Existing features
- Dashboard and service orders.
- Customer, technician, stock and payment management.
- Offline-first local storage.
- Voice appointment service.

## Important limits and safe learning design
This version is a learning-memory foundation, not yet a full online generative AI. It does not autonomously browse the internet or train a neural model. Real online AI requires a secure backend/API service and a server-side secret; never embed a private AI API key in the Android APK. The next integration should send only user-approved, minimal context to that backend, explain when an answer came from the internet, and allow the owner to review/approve proposed changes.

The app must never silently rewrite its own code or alter financial/customer records based on a guess. It can learn corrections and propose changes; consequential actions require confirmation. Keep backups before future migrations.

## Build APK with GitHub Actions
1. Upload the contents of this ZIP to the root of the GitHub repository (replace the previous source after keeping a backup/branch).
2. Open Actions → Build KPA APK → Run workflow.
3. Download artifact `KPA-service-APK` after the workflow succeeds.
4. Extract and install `app-debug.apk` on Android.

Build has not been run in this environment because Gradle is unavailable here. Verify the GitHub Actions build and test on the target phone before using it for live company records.
