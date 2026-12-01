# TapShade

An Android app that runs an action when you triple tap your earbuds.

The earbuds are set to call the voice assistant, and TapShade answers that request in the assistant's place. It then does whatever you picked: pull down notifications, take a screenshot or a photo, start a timer, or show a menu.

## What a tap can do

| Action | What happens | Needs |
| --- | --- | --- |
| **Notifications** (default) | Pulls down the notification shade | Accessibility recommended |
| **Screenshot** | Captures the screen | Accessibility |
| **Camera** | First tap opens the camera, the next takes a photo. Self-timer: off, 3 s or 10 s | Camera permission |
| **Timer** | Starts a 1, 3, 5, 10 or 25 minute countdown in your clock app | A clock app that accepts timer requests |
| **Ask me** | Shows the other actions so you can choose each time | Whatever the chosen action needs |

While the TapShade camera is open, a tap is always the shutter. Photos are saved to `DCIM/TapShade`.

The app's main screen also has a **Try** button for the chosen action and a list of recent taps with their results.

### When the phone is locked

With the screen off or locked, a tap does nothing unless **Read aloud when locked** is on.

### Extras

Both are off by default.

- **Read aloud when locked:** a tap reads your current notifications through Bluetooth audio, and another tap stops it. It reads the 5 newest, shortens long messages and replaces web addresses with "link". It skips ongoing, media, secret and group summary notifications, and stays silent if no Bluetooth audio is connected. Needs notification access.
- **Quick repeat (experimental):** Android ignores the earbuds for about 5 seconds after an assistant tap. This tries to end that wait early by briefly starting a voice session. It is skipped while music is playing. Needs the Nearby devices (Bluetooth) permission on Android 12 and later.

## Requirements

**Phone:** Android 11 (API 30) or later, and earbuds that can call the voice assistant. The in-app instructions are written for soundcore earbuds and include shortcuts for Xiaomi phones.

**Build machine:** Linux with `bash` and `zip`, plus:

- JDK 17
- Android SDK with `platforms;android-33`, `build-tools` (tested with 34.0.0) and `platform-tools` (for `adb`)

The project uses no Gradle and no third-party libraries.

## Setup

### 1. Get the toolchain

`build.sh` finds the tools through `JAVA_HOME` and `ANDROID_HOME`. You can keep them anywhere. The commands below assume the git-ignored `.toolchain/` folder:

```
.toolchain/
├── jdk/   # JDK 17
└── sdk/   # Android SDK
```

To create it on a new machine:

1. Unpack a [JDK 17](https://adoptium.net/temurin/releases/?version=17) into `.toolchain/jdk`.
2. Download the [Android command-line tools](https://developer.android.com/studio#command-line-tools-only) and unpack them outside the project.
3. From the project root, install the SDK packages and accept the licences when asked. Replace `/path/to/cmdline-tools` with the folder from step 2.

```bash
export JAVA_HOME="$PWD/.toolchain/jdk"
/path/to/cmdline-tools/bin/sdkmanager --sdk_root="$PWD/.toolchain/sdk" \
  "platforms;android-33" "build-tools;34.0.0" "platform-tools"
```

### 2. Build

From the project root:

```bash
export JAVA_HOME="$PWD/.toolchain/jdk"
export ANDROID_HOME="$PWD/.toolchain/sdk"
./build.sh
```

The script runs the tests, then builds and signs `build/TapShade.apk`. It deletes `build/` at the start of every run.

### 3. Install on the phone

Turn on **USB debugging** in the phone's developer options (Xiaomi phones also have an **Install via USB** switch), connect it, then run:

```bash
"$ANDROID_HOME/platform-tools/adb" install -r build/TapShade.apk
```

### 4. Finish setup on the phone

Open TapShade and work through the **Setup** card:

1. **Earbuds:** in the soundcore app, set **Triple Press** to **Voice Assistant**.
2. **Answers the earbuds:** tap **Choose**, pick TapShade, then **Always**. If another app is already chosen, tap **Clear**, clear its defaults and come back.
3. **Accessibility:** turn on TapShade. Screenshots require it, and it helps the shade open. If Android says the setting is restricted, open TapShade's App info page and allow restricted settings from its menu.
4. **Autostart** (Xiaomi): allow it, so the system does not close TapShade.
5. **Battery:** set to **No restrictions**.

Then choose an action and triple tap.

## Signing key

The first build creates `debug.keystore` in the project root if it is missing. **Back it up.** Android only accepts an update signed with the same key, so with a new key you must uninstall the app first, which erases its settings. The file is git-ignored, so cloning the repository does not copy it.

## Troubleshooting

Check **Recent taps** in the app first. It keeps the last 8 results.

| Problem | Try |
| --- | --- |
| A tap opens another assistant | Redo **Answers the earbuds** in the Setup card |
| Nothing new appears in Recent taps | Check the Triple Press setting, that the earbuds are connected, and the Autostart and Battery steps |
| "turn on accessibility for screenshots" | Turn TapShade on in Accessibility settings. Check again if your phone has switched it off |
| A second tap is ignored | Wait about 5 seconds, or try **Quick repeat** |
| "phone locked, did nothing" | Unlock the phone, or turn on **Read aloud when locked** |
| `adb install` reports a signature mismatch | Restore the original `debug.keystore`, or uninstall TapShade and install again |

## Tests

`build.sh` runs them automatically. They cover the text that is read aloud and need only a JDK:

```bash
out=$(mktemp -d)
"$JAVA_HOME/bin/javac" -d "$out" app/src/main/java/app/tapshade/SpeechText.java test/app/tapshade/*.java
"$JAVA_HOME/bin/java" -ea -cp "$out" app.tapshade.SpeechTextTest
```

## Project layout

```
app/src/main/
├── AndroidManifest.xml
├── java/app/tapshade/
│   ├── TapActivity.java       # Entry point for each earbud tap
│   ├── Action.java            # The list of actions
│   ├── Actions.java           # Runs the chosen action
│   ├── MainActivity.java      # Settings and setup screen
│   ├── MenuActivity.java      # "Ask me" action sheet
│   ├── CameraActivity.java    # Camera with earbud shutter
│   ├── Shade.java             # Opens the notification shade
│   ├── ShadeService.java      # Accessibility service
│   ├── ReaderService.java     # Reads notifications aloud
│   ├── SpeechText.java        # Turns notifications into sentences
│   ├── QuickRepeat.java       # Experimental faster repeat taps
│   ├── Prefs.java             # Saved settings
│   ├── History.java           # Recent taps
│   └── Ui.java                # Screen-building helpers
└── res/                       # Icons, colours, strings, styles
test/app/tapshade/             # Tests
build.sh                       # Test, build and sign
```

## Privacy

TapShade does not request internet permission. The accessibility service cannot read window content and is used only to open the shade and take screenshots. Notification text is read aloud only when you enable that option, and the app does not save it.
