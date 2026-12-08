# Build status

The project sources and Gradle configuration have been created.
The current phone's Termux environment has JDK 21 and Gradle 9.9.3, but no Android SDK Platform 36 or Build Tools 36.0.0, so a local APK build cannot run yet.

A GitHub Actions workflow is included to install Android SDK 36 and build a debug APK after this folder is pushed to a GitHub repository. No APK has been built, signed, or installed in this step.