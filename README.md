# Note Learner

Learn to read piano notes. Plug your piano in over MIDI (USB or Bluetooth), the app shows a note on the staff, you play it, it tells you if you got it right.

> [!TIP]
> Note Learner is made using agentic engineering and vibe coded pull requests are welcome here!

Latest APK: [GitHub releases](https://github.com/Eve-146T/Midi-Note-Learner/releases/latest).

## Features

- USB and Bluetooth MIDI input
- Pick the note range to practice with two sliders
- Optional sharps / flats
- Optional note names and response time
- Stats on how fast you are learning

## Build

```sh
./gradlew assembleDebug
```

Needs JDK 17+ and Android SDK 36. Release builds read `keystore.properties` or the `KEYSTORE_*` env vars and fall back to the debug key.

## License

Note Learner is free software, licensed under the [GNU General Public License v3.0](LICENSE).
