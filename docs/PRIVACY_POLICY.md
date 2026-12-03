# iCall 27 — Privacy Policy & Data Handling

**Effective Date:** December 2026  
**Storage Architecture:** Local-First On-Device Room + DataStore

## 1. Local-First Data Storage
By default, all personal phone data created or imported by iCall 27 stays **100% local on your device**:
- Contacts, Favorites, 30-day Recently Deleted trash, and duplicate merge history are stored in a private SQLite database (`Room`).
- Call history, call notes, blocked rules, and spam logs are stored strictly on-device.
- Preferences and quick replies are stored in Jetpack `DataStore`.

## 2. Online Features Are Off by Default (Explicit Opt-In)
Every network-connected AI or lookup capability in **Settings > Privacy & Security** defaults to `OFF`:
- **Online AI Caller & Script Intelligence (`aiOnlineOptIn`)**: Off by default. When enabled by you, redacted query prompts (never your full address book) are sent via Firebase AI Logic (protected by Firebase App Check) to generate call scripts, summarize your entered notes, or assess caller risk.
- **Online Reverse Spam Lookup (`reverseLookupOptIn`)**: Off by default. Uses on-device heuristics unless you opt in.
- **On-Call AI Transcription (`onCallTranscriptionOptIn`)**: Off by default. Intended only when explicit local consent is provided to callers.

## 3. On-Device Security Controls
- **Android KeyStore AES-GCM Encryption (`encryptSensitiveNotes`)**: Contact notes and post-call notes can be encrypted at rest with a hardware-backed AES-256-GCM key (`AndroidKeyStore`).
- **Biometric & Device Lock (`biometricLockEnabled`)**: Optionally locks Recents and Contacts behind `BiometricPrompt` (fingerprint, face, or device credential).
- **Redacted Local Diagnostics**: Crash logs are stored locally under app-private storage (`filesDir/logs`) and are never uploaded automatically; you control whether to view, clear, or share them.
- **Full Data Erasure**: **Settings > Privacy & Security > Clear All Local Data** wipes all local Room tables and DataStore preferences immediately.

## 4. Export & Backup Portability
You retain full ownership of your data:
- Export or import contacts in standard **vCard 3.0 (`.vcf`)**.
- Export call logs as **CSV** or **JSON**.
- Export or restore preferences, favorites, and block rules as **JSON**.

## 5. Call Recording & Legal Notice
Android restricts third-party call audio capture across OS versions and regions. iCall 27 displays an explicit consent notice (`callRecordingConsent`) and does not secretly record calls in the background. Always comply with local laws before recording or transcribing any conversation.
