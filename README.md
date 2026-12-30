# Shawali Optical

Android application built with Kotlin, Jetpack Compose, Firebase Authentication and Cloud Firestore.

## Current modules
- Staff email/password sign-in
- Dashboard and navigation
- Customer records
- Sales records
- Eye examination records with right/left SPH, CYL and AXIS fields
- Employee record screen (manager UI gate)
- Attendance with three branch selections:
  - Jalal Street, beside Ahed Al-Shawa
  - University College Street, opposite Al-Balawi
  - Al-Nass Roundabout, 5 metres south
- Spectacle-to-contact-lens vertex-distance estimate for both eyes
- Eye-care educational reference

## Firebase setup required before real data
1. In Firebase Console, open Authentication and enable Email/Password.
2. Create or open the Firestore database.
3. Install Firebase CLI and authenticate as a trusted project administrator.
4. From the repository root, deploy the checked-in rules with: `firebase deploy --only firestore:rules`.
5. Create staff accounts in Firebase Authentication.
6. Provision a matching `users/{uid}` document for each account using a trusted administrator process. Each document must contain `role`: either `manager` or `employee`. The app intentionally cannot create or modify these role documents, preventing users from granting themselves manager access.

Example user profile document:
```json
{
  "role": "manager"
}
```

Create the first manager profile only through Firebase Console or another trusted administrator environment after creating that manager's Authentication account. Do not give employees access to edit the `users` collection.

## Important limitations
- Attendance stores the selected branch but GPS/geofence verification is intentionally disabled.
- Employee records do not create Firebase Authentication accounts. Accounts must be created by an administrator.
- The spectacle-to-contact-lens tool performs a vertex-distance estimate only. It is not a contact-lens prescription or fitting decision; professional assessment is required.
- This repository currently builds an Android APK. An iOS app has not been built from this native Android project.
- The current GitHub Actions APK is a debug build. A signed release build and end-to-end Firebase verification are still required before production use.
- Do not enter real patient or employee data until Firebase rules are deployed and role profiles are provisioned and tested.

## Build
Open the project in Android Studio with JDK 17 and Android SDK 35, or use the GitHub Actions workflows to validate and build the debug APK.
