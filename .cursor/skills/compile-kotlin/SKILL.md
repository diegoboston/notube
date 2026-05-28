---
name: compile-kotlin
description: >-
  Compile all Kotlin sources in this Android app after editing .kt files.
  Use when changing Kotlin code, fixing compile errors, or before finishing
  any task that touches app/src/main/java or app/src/test/java.
---

# Compile Kotlin

After **every** change to Kotlin (`.kt`) files, verify the project still compiles **and unit tests pass** before marking the task done.

## When to run

Run compile when you:

- Edit, add, or delete any `.kt` file under `app/`
- Change Gradle deps/plugins that affect Kotlin compilation
- Fix a reported compile error

Do **not** skip this step because a change "looks trivial."

## How to verify (compile + unit tests)

Preferred — use the project script (runs compile, then unit tests):

```bash
bash .cursor/skills/compile-kotlin/scripts/compile-kotlin.sh
```

Or manually:

```bash
source ~/tmp/android-build/env.sh
cd /home/diego/code/d-a/demo
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

The env script sets `JAVA_HOME`, `ANDROID_HOME`, `GRADLE_USER_HOME`, and `TMPDIR` under `~/tmp/android-build`. Without it Gradle fails to load native libraries.

## If compile or tests fail

1. Read the compiler or test failure (file + line / assertion message).
2. Fix the Kotlin source or test — do not weaken types, skip tests, or comment out code to silence errors.
3. Re-run the verify script until **both** `:app:compileDebugKotlin` and `:app:testDebugUnitTest` report `BUILD SUCCESSFUL`.
4. Only then report the task complete.

## First-time / missing toolchain

If `~/tmp/android-build/env.sh` is missing, install userspace JDK 17, Android SDK (platform-tools, platforms;android-34, build-tools;34.0.0), and Gradle 8.10.2 under `~/tmp/android-build`, then bootstrap the wrapper:

```bash
source ~/tmp/android-build/env.sh   # after creating env.sh
cd /home/diego/code/d-a/demo
gradle wrapper --gradle-version 8.10.2 --distribution-type bin
```

See README "Building locally" for details.

## Notes

- `:app:compileDebugKotlin` is the fast compile check (no APK packaging); `:app:testDebugUnitTest` runs JVM unit tests under `app/src/test/`.
- Instrumented tests (`connectedDebugAndroidTest`) are **not** part of this skill — they need a device/emulator.
- Deprecation warnings are OK; errors and test failures are not.
- KSP runs as part of compile (Room annotations).
