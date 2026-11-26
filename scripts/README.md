## Firebase Setup Guide


### 1. Create a Firebase Project
- Go to the **Firebase Console** and create a new project.
- Add an Android app with the package name.
### 2. Enable Authentication
- Generate your debug SHA-1 fingerprint in Android Studio (./gradlew signingReport) nd add it to **Project Settings** > **General** > **Your apps.**
- Navigate to **Build** > **Authentication** > **Sign-in method.**
- Download google-services.json and place it inside the app/ directory.
### 3. Cloud Firestore
- Navigate to **Build** > **Firestore Database** > **Create database.**
- Open the Rules tab and publish the following security rules:

```bash
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /words/{wordId} {
      allow read: if true;
      allow write: if false;
    }
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}

```
### 4. Seed the Dictionary (Python Admin SDK)
- Go to *\scripts*.
- In Project Settings $\rightarrow$ Service accounts, click Generate new private key and save it as scripts\serviceAccountKey.json.
- Install the Firebase Admin SDK:
```bash
pip install firebase-admin

```
- Run the script in *\scripts*
```bash
python upload_words.py

```