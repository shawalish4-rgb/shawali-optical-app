# Shawali Optical — Android starter

Native Android (Kotlin + Jetpack Compose) starter using the Firebase Android app configuration supplied for package `com.shawali.optical`.

## Open in Android Studio
1. Extract this ZIP.
2. Open the `shawali_android` folder in Android Studio.
3. Allow Gradle sync and install Android SDK 35 if prompted.
4. Run on an Android device/emulator.

## Firebase steps still required
- Firebase Console → Authentication → Sign-in method → enable Email/Password.
- Firebase Console → Firestore Database → Create database.
- Before storing customer prescriptions or employee information, configure restrictive Firestore security rules and role-based access. Do not use open rules.

This is a starter UI and Firebase-connected sign-in scaffold, not a production-ready deployed system. Sales, exam, staff and attendance forms and Firestore data models still need implementation and security review. Do not enter real patient/employee data yet.
