# Onyx Player

Private Android music player for the audio tracks on your own Telegram profile. The app uses the official TDLib client directly on the device; it does not use a bot token, backend server, or scan your chats.

## Features in this first version

- Telegram sign-in with API ID/hash, phone verification code, and optional two-step password.
- Reads music only from the signed-in account's profile with TDLib `getUserProfileAudios`; it does not query chats, Saved Messages, or global audio search.
- Material 3 dark interface, search, sorting, favorites, and local playlists.
- Background playback through Android Media3, with shuffle support.
- Tracks are downloaded only when requested. TDLib stores files in the app cache and runs storage optimization with a 512 MiB size target and a 30-day cache age.
- API credentials and the Telegram database encryption key are encrypted with Android Keystore. Telegram databases remain in app-private storage.

## Build and install

TDLib's C++/JNI binaries are not committed. Build them and the APK on Linux/macOS, or in WSL on Windows. You need JDK 17, Bash, PHP, Perl, `gperf`, CMake, Ninja, and the usual C++ build tools.

From the repository root, run:

```bash
./scripts/build-android.sh
```

The script initializes the official TDLib submodule, installs Android command-line tools and SDK/NDK packages on first run, builds OpenSSL and TDLib, builds the debug APK, and verifies the native libraries are packaged. By default it builds `arm64-v8a` for modern phones and `x86_64` for emulators. Set `TDLIB_ANDROID_ABIS` to change the target ABIs, for example `TDLIB_ANDROID_ABIS=arm64-v8a ./scripts/build-android.sh`. You can set `ANDROID_SDK_ROOT` to use an existing SDK; it must include Android command-line tools, platforms 34 and 35, build-tools 35.0.0, CMake 3.22.1, and NDK 23.2.8568313.

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`. Install that file on the device. The first launch still requires your Telegram API ID/hash and account sign-in; enter credentials only in the app.

Use Android Studio's bundled JDK 17 (or another JDK 17 installation) with the included Gradle wrapper.

The Android build is stopped if the `arm64-v8a` TDLib library is missing, preventing an APK that would fail at runtime on phones.
