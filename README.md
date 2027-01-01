# Onyx Player

Private Android music player for the audio tracks on your own Telegram profile. The app uses the official TDLib client directly on the device; it does not use a bot token, backend server, or scan your chats.

## Features in this first version

- Telegram sign-in with API ID/hash, phone verification code, and optional two-step password.
- Reads the account's profile music with TDLib `getUserProfileAudios`.
- Material 3 dark interface, search, sorting, favorites, and local playlists.
- Background playback through Android Media3, with shuffle support.
- Tracks are downloaded only when requested. TDLib stores files in the app cache and runs storage optimization with a 512 MiB size target and a 30-day cache age.
- API credentials and the Telegram database encryption key are encrypted with Android Keystore. Telegram databases remain in app-private storage.

## Build TDLib for Android

The TDLib C++/JNI binaries are not committed to this repository. Build them for the device/emulator ABIs before installing the app.

1. Initialize the official source submodule:

   ```powershell
   git submodule update --init --recursive
   ```

2. On Windows, use WSL with the JDK, PHP, Perl, `gperf`, CMake, Ninja, and C++ build tools required by TDLib. In WSL, from `third_party/tdlib/example/android`, run the official Android build scripts:

   ```bash
   ./fetch-sdk.sh
   ./build-openssl.sh
   ./build-tdlib.sh '' '' '' '' JSONJava 26 'arm64-v8a x86_64'
   ```

   Adjust the ABI list for the target device. The generated `libtdjsonjava.so` files are placed under `third_party/tdlib/example/android/tdlib/libs`.

3. Open the repository in Android Studio and build/install the `app` configuration, or run `gradlew.bat assembleDebug`.

Use Android Studio's bundled JDK 17 (or another JDK 17 installation) with the included Gradle wrapper.

The first run asks for an API ID and API hash from [my.telegram.org](https://my.telegram.org), then signs in to your Telegram account. Enter those values only in the app; do not commit them to source control.
