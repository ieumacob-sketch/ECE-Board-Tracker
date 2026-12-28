# ECE Board Exam Tracker (Android)

A free, offline-first Android score tracker for ESAT, MATH, GEAS, and ELEX.

## Features
- Record correct answers and total questions per practice test
- Automatic percentage calculations
- Per-subject averages and weakest/strongest subject insight
- Score history with optional notes
- Data saved locally on the phone using SharedPreferences

## Build a free APK using GitHub Actions
1. Create a free GitHub account (if you do not have one).
2. Create a new repository, for example `ece-board-tracker`.
3. Upload the contents of this project folder to the repository (not the ZIP file itself).
4. Open the repository's **Actions** tab and allow GitHub Actions if prompted.
5. Choose **Build Android APK** and tap **Run workflow**, or push to the `main` branch.
6. When the workflow finishes, open its run, scroll to **Artifacts**, and download `ECE-Board-Tracker-APK`.
7. Extract the downloaded ZIP on your phone and tap `app-debug.apk` to install.
8. If Android asks, allow your browser/file manager to install unknown apps for this installation.

## Notes
- This starter project is free and does not use paid services.
- The APK has not been compiled or tested on a physical Android device in this workspace.
- Scores are stored locally on the phone. Uninstalling or clearing app data removes them; export/backup can be added in a later version.
