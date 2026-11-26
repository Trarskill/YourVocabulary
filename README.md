# YourVocabulary

Android application for learning new words and improving your vocabulary.

---

### Tech Stack

- **Language:** Java (Android SDK), Python 3 (Admin Data Seeder)
- **UI & Architecture:** AndroidX Fragments, Material Design Components, RecyclerView, Single-Activity Navigation
- **Backend & Cloud:** Firebase Authentication (Google Sign-In & Anonymous), Cloud Firestore
---

### Project Architecture

```bash
YourVocabulary/
├── app/
│   ├── google-services.json                 # Firebase client configuration
│   └── src/main/
│       ├── assets/
│       │   └── words.txt                    # Offline fallback dictionary
│       ├── java/stu/cn/ua/yourvocabulary/
│       │   ├── MainActivity.java            # Host activity, navigation & welcome auth dialog
│       │   ├── Word.java                    # Parcelable & Firestore word data model
│       │   ├── fragments/
│       │   │   ├── NavigationRouter.java    # Fragment navigation interface
│       │   │   ├── SettingsFragment.java    # Language, question count & timer setup
│       │   │   ├── TestTypeFragment.java    # Test mode selection (Choice / Input)
│       │   │   ├── TestFragment.java        # Quiz engine, countdown timer & stats sync
│       │   │   └── ProfileFragment.java     # Google Auth & per-word user statistics
│       │   └── service/
│       │       └── DictionaryLoader.java    # Cloud Firestore loader with offline fallback
│       └── res/layout/                      # Fragment, dialog & RecyclerView item layouts
└── scripts/                                 # Server-side data seeding (optional)
    ├── upload_words.py                      # Python script to populate Firestore
    └── words.json                           # Initial EN/DE vocabulary dataset
```


