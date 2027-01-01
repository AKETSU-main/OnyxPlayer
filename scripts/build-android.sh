#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_DIR="$ROOT_DIR/third_party/tdlib/example/android"
NDK_VERSION="23.2.8568313"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$ANDROID_DIR/SDK}}"
OPENSSL_DIR="$ANDROID_DIR/third-party/openssl"
TDLIB_OUTPUT="$ANDROID_DIR/tdlib"
read -r -a ABIS <<< "${TDLIB_ANDROID_ABIS:-arm64-v8a x86_64}"
ABI_LIST="${ABIS[*]}"
SDK_TEMP=""

cleanup_sdk_temp() {
    if [[ -n "$SDK_TEMP" && -d "$SDK_TEMP" ]]; then
        rm -r -- "$SDK_TEMP"
    fi
}
trap cleanup_sdk_temp EXIT

if [[ "$(java -version 2>&1 | head -n 1)" != *'"17'* ||
      "$(javac -version 2>&1)" != javac\ 17* ]]; then
    echo "JDK 17 is required. Set JAVA_HOME to a JDK 17 installation." >&2
    exit 1
fi

for tool in cmake ninja git curl unzip; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "Missing required build tool: $tool" >&2
        exit 1
    fi
done

if [[ ${#ABIS[@]} -eq 0 ]]; then
    echo "TDLIB_ANDROID_ABIS must contain at least one Android ABI." >&2
    exit 1
fi

git -C "$ROOT_DIR" submodule update --init --recursive
cd "$ANDROID_DIR"
./check-environment.sh

if [[ ! -x "$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" ]]; then
    case "$(uname -s)" in
        Linux) SDK_TOOLS_PLATFORM="linux" ;;
        Darwin) SDK_TOOLS_PLATFORM="mac" ;;
        *)
            echo "Android command-line tools are supported on Linux or macOS (use WSL on Windows)." >&2
            exit 1
            ;;
    esac
    SDK_TOOLS_ARCHIVE="commandlinetools-${SDK_TOOLS_PLATFORM}-13114758_latest.zip"
    SDK_TEMP="$(mktemp -d)"
    mkdir -p "$SDK_ROOT/cmdline-tools/latest"
    if ! curl -fL --retry 3 \
        "https://dl.google.com/android/repository/$SDK_TOOLS_ARCHIVE" \
        -o "$SDK_TEMP/$SDK_TOOLS_ARCHIVE"; then
        echo "Unable to download Android command-line tools. Check access to dl.google.com and rerun this script." >&2
        exit 1
    fi
    unzip -q "$SDK_TEMP/$SDK_TOOLS_ARCHIVE" -d "$SDK_TEMP"
    mv "$SDK_TEMP/cmdline-tools/"* "$SDK_ROOT/cmdline-tools/latest/"
    rm -r -- "$SDK_TEMP"
    SDK_TEMP=""
fi

SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
if [[ -x "$SDKMANAGER" ]]; then
    set +o pipefail
    yes | "$SDKMANAGER" --licenses >/dev/null
    set -o pipefail
    "$SDKMANAGER" --install \
        "platforms;android-34" "build-tools;34.0.0" \
        "platforms;android-35" "build-tools;35.0.0" \
        "cmake;3.22.1" "ndk;$NDK_VERSION" >/dev/null
else
    echo "Android SDK manager is missing: $SDKMANAGER" >&2
    exit 1
fi

if [[ ! -f "$SDK_ROOT/platforms/android-34/android.jar" ||
      ! -f "$SDK_ROOT/platforms/android-35/android.jar" ||
      ! -d "$SDK_ROOT/build-tools/35.0.0" ||
      ! -x "$SDK_ROOT/cmake/3.22.1/bin/cmake" ||
      ! -f "$SDK_ROOT/ndk/$NDK_VERSION/source.properties" ]]; then
    echo "Android SDK at '$SDK_ROOT' must include platforms 34/35, build-tools 35.0.0, CMake 3.22.1, and NDK $NDK_VERSION." >&2
    echo "Use an SDK with cmdline-tools/latest installed, or install the listed components manually." >&2
    exit 1
fi

missing_openssl=false
for abi in "${ABIS[@]}"; do
    if [[ ! -f "$OPENSSL_DIR/$abi/lib/libcrypto.a" ]]; then
        missing_openssl=true
    fi
done

if [[ "$missing_openssl" == true ]]; then
    if [[ -e "$OPENSSL_DIR" ]]; then
        echo "OpenSSL output exists but is incomplete: $OPENSSL_DIR" >&2
        echo "Remove that generated directory manually and rerun this script." >&2
        exit 1
    fi
    ./build-openssl.sh "$SDK_ROOT" "$NDK_VERSION" "$OPENSSL_DIR"
fi

missing_tdlib=false
for abi in "${ABIS[@]}"; do
    if [[ ! -f "$TDLIB_OUTPUT/libs/$abi/libtdjsonjava.so" ]]; then
        missing_tdlib=true
    fi
done

if [[ "$missing_tdlib" == true ]]; then
    if [[ -e "$TDLIB_OUTPUT" ]]; then
        echo "TDLib output exists but does not contain all requested ABIs: $TDLIB_OUTPUT" >&2
        echo "Remove that generated directory manually and rerun this script." >&2
        exit 1
    fi
    ./build-tdlib.sh "$SDK_ROOT" "$NDK_VERSION" "$OPENSSL_DIR" c++_static JSONJava 26 "$ABI_LIST"
fi

export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_HOME="$SDK_ROOT"
bash "$ROOT_DIR/gradlew" -p "$ROOT_DIR" assembleDebug

APK="$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk"
for abi in "${ABIS[@]}"; do
    if ! unzip -Z1 "$APK" | grep -Fx "lib/$abi/libtdjsonjava.so" >/dev/null; then
        echo "The APK is missing TDLib for ABI $abi." >&2
        exit 1
    fi
done

echo "APK ready: $APK"
