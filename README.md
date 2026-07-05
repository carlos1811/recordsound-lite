# RecordSound

Android app to **record and play audio** with a simple and modern interface.

## Features

- Records audio from the microphone.
- Lets you choose recording settings:
  - format (`M4A` or `3GP`)
  - sample rate (`16 kHz`, `22.05 kHz`, `44.1 kHz`, `48 kHz`)
- Shows during recording:
  - elapsed time
  - file size (`B`, `KB`, `MB`)
- Plays recordings with controls:
  - `Play`, `Pause`, `Stop`
  - seek/progress bar
  - delete file
- Hides the currently recording file from the playback list until recording is finished.

## Tech Stack

- Java (Android)
- AndroidX
- Material Components
- RecyclerView
- MediaRecorder (recording)
- Media3 ExoPlayer (playback)

## Requirements

- Android Studio (recent version recommended)
- JDK bundled with Android Studio (JBR)
- `minSdk 24`
- `targetSdk 34`

## How to Run

1. Clone the repository:

   ```bash
   git clone https://github.com/carlos1811/recordsound.git
   ```

2. Open the project folder in Android Studio.
3. Wait for Gradle sync to complete.
4. Connect an Android device (or use an emulator).
5. Run the app from Android Studio.

## Permissions

- `RECORD_AUDIO`: required to capture audio.

The app stores recordings in app-private storage:

`Android/data/com.example.recordsound/files/Music/AudioRecordings`

## Main Structure

- `MainActivity`: tab container.
- `RecordFragment`: audio recording screen.
- `PlaybackFragment`: recordings list and playback screen.
- `SettingsFragment`: recording format/sample-rate settings.
- `RecordingSettings`: settings persistence.
- `RecordingSessionManager`: shared recording session state.

## Current Status

Project builds successfully in debug mode (`assembleDebug`).
