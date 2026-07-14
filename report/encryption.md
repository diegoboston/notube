# Grandparent photo encryption — design report

**NoTube / Nipotine** · plan document · 2026-07-14

---

## Goal

Keep personal grandparent-mode photos out of plain sight for someone browsing the GitHub repo, while still shipping them in release APKs built by CI and usable on device (splash, settings picker, launcher icons).

**Photos in scope**

| File | Used for |
|------|----------|
| `app/src/main/res/drawable-nodpi/nipotine_photo.jpg` | Nipotine launcher icon, cold-start splash, settings icon preview |
| `app/src/main/res/drawable-nodpi/beach_photo.jpg` | Beach launcher icon, cold-start splash, settings icon preview |

**References in code**

- Launcher: `ic_launcher_nipotine_foreground.xml`, `ic_launcher_beach_foreground.xml` → `@drawable/*_photo`
- Splash: `MainActivity.kt` → `GrandparentSplashScreen(splashImageRes = R.drawable.*_photo)`
- Settings: `SettingsScreen.kt` icon picker thumbnails

---

## Threat model

| Actor | Can see photos after encryption? |
|-------|----------------------------------|
| Casual GitHub browser | **No** — only encrypted blobs (and optional generic placeholders) |
| Contributor with decryption key | **Yes** — local build and CI |
| Anyone who installs the APK | **Yes** — JPEGs are bundled resources; APK unzip always wins |
| Motivated reverse engineer | **Yes** — key in CI/local config is recoverable with effort |

This is **repo privacy**, not app-level secrecy. That matches the intent: don’t flash family photos in the public file tree.

---

## Constraint: launcher icons need build-time drawables

Android adaptive launcher icons are declared in XML and compiled into the APK as static `@drawable/...` resources. Runtime-only decryption (load from `assets/` into a `Bitmap`) works for Compose splash and settings previews, but **not** for `@mipmap/ic_launcher_*` without changing launcher behaviour.

Therefore any solution that keeps today’s photo-based launcher icons must **decrypt before** `merge*Resources` — i.e. at build time.

---

## Recommended approach: encrypted blobs + Gradle decrypt

Store AES-encrypted copies in the repo; decrypt into gitignored JPEG paths before the Android Gradle Plugin merges resources.

### Repo layout (after implementation)

```text
app/
├── src/main/
│   ├── assets/encrypted/          # committed
│   │   ├── nipotine_photo.enc
│   │   └── beach_photo.enc
│   └── res/drawable-nodpi/        # gitignored *.jpg
│       ├── nipotine_photo.jpg     # generated locally / on CI
│       └── beach_photo.jpg
tools/
├── placeholders/                  # committed — generic, non-personal
│   ├── nipotine_photo.jpg
│   └── beach_photo.jpg
└── encrypt-grandparent-assets.sh  # one-time / rotate helper
```

### Encryption format

Use a simple, standard scheme so Gradle can decrypt without extra native deps:

- **Algorithm:** AES-256-GCM (authenticated; detects tampering)
- **Key:** 32 random bytes, stored as base64
- **On disk (`.enc`):** `nonce (12 bytes) || ciphertext || tag (16 bytes)` — or a small header if preferred
- **Tooling:** `encrypt-grandparent-assets.sh` (OpenSSL or a tiny Kotlin/Java CLI) + Gradle `decryptGrandparentAssets` task mirroring the same layout

### Gradle integration

1. Register `decryptGrandparentAssets`:
   - Read key from, in order:
     - `GRANDPARENT_ASSET_KEY` env var (CI)
     - `grandparentAsset.key` in `local.properties` (local dev)
   - If key present → decrypt each `.enc` → `drawable-nodpi/*.jpg`
   - If key absent → copy `tools/placeholders/*.jpg` → `drawable-nodpi/` (CI on fork PRs, optional local builds)
2. Hook `preBuild` (or `preDebugBuild` / `preReleaseBuild`) to depend on decrypt so unit tests and both variants see drawables.
3. Add to `.gitignore`:

   ```gitignore
   app/src/main/res/drawable-nodpi/nipotine_photo.jpg
   app/src/main/res/drawable-nodpi/beach_photo.jpg
   ```

4. Fail loudly if neither key nor placeholders exist (misconfigured clone).

### One-time setup (maintainer)

```bash
# Generate key once
openssl rand -base64 32   # → store as GitHub secret + local.properties

# Encrypt current photos (script to be added)
./tools/encrypt-grandparent-assets.sh \
  app/src/main/res/drawable-nodpi/nipotine_photo.jpg \
  app/src/main/assets/encrypted/nipotine_photo.enc

./tools/encrypt-grandparent-assets.sh \
  app/src/main/res/drawable-nodpi/beach_photo.jpg \
  app/src/main/assets/encrypted/beach_photo.enc

# Commit .enc files; remove plain JPGs from git history if already tracked
git rm --cached app/src/main/res/drawable-nodpi/*.jpg
```

Add to GitHub **Settings → Secrets and variables → Actions**:

| Secret | Value |
|--------|--------|
| `GRANDPARENT_ASSET_KEY` | Same base64 key as `local.properties` |

Add to gitignored `local.properties`:

```properties
grandparentAsset.key=<base64-key>
```

---

## CI build flow

Current workflow: `.github/workflows/android.yml` — checkout → JDK 17 → Android SDK → unit tests → `assembleRelease` → artifact + GitHub Release.

**Change:** decrypt (or placeholder fallback) runs before any Gradle task that merges resources.

```yaml
- name: Decrypt grandparent photos
  env:
    GRANDPARENT_ASSET_KEY: ${{ secrets.GRANDPARENT_ASSET_KEY }}
  run: ./gradlew :app:decryptGrandparentAssets --no-daemon

- name: Unit tests
  run: ./gradlew :app:testDebugUnitTest --stacktrace --no-daemon

- name: Build release APK (arm64-v8a, ~73 MB)
  run: ./gradlew :app:assembleRelease -Pabi=arm64-v8a --stacktrace --no-daemon
```

Alternatively, fold decrypt into `preBuild` and skip a dedicated workflow step — behaviour is the same as long as the secret is exported before `./gradlew`.

### CI outcomes by trigger

| Trigger | Secret available? | APK photos |
|---------|-------------------|------------|
| Push to `main` / `master` | Yes | Real Nipotine / beach |
| PR from branch in same repo | Yes | Real |
| PR from fork | No | Placeholders (CI stays green) |
| Local dev with key | Yes (local.properties) | Real |
| Local dev without key | No | Placeholders |

Release publishing (`softprops/action-gh-release`) is unchanged; only `main` pushes create releases, and those always have the secret.

---

## Local development

```bash
# After clone — add key to local.properties, then:
./gradlew :app:assembleDebug
# or use compile-kotlin.sh as usual; decrypt runs via preBuild
```

Contributors without the key can still compile and run with placeholder images. Document this in README under a short “Grandparent assets” subsection when implemented.

---

## Alternatives considered

| Option | Hides from GitHub? | Keeps photo launchers? | Notes |
|--------|-------------------|------------------------|-------|
| **Build-time decrypt (recommended)** | Yes | Yes | Small Gradle + secret plumbing |
| Gitignore only, no encryption | Yes | Yes | CI must inject JPGs from secrets; no encrypted blobs in repo |
| Runtime decrypt from `assets/` | Yes | No (without build step) | Launcher XML still needs static drawables |
| git-crypt / git-secret | Yes | Yes | GPG/key mgmt; awkward for Android-only assets |
| XOR / base64 obfuscation | Weak | Yes | Stops scrolling only; trivial to reverse |
| Git LFS on public repo | No | Yes | LFS objects are still downloadable |

---

## Implementation checklist

- [ ] Add `tools/encrypt-grandparent-assets.sh` and matching decrypt in Gradle
- [ ] Encrypt both photos; commit `app/src/main/assets/encrypted/*.enc`
- [ ] Add committed placeholders under `tools/placeholders/`
- [ ] Gitignore generated `drawable-nodpi/*.jpg`; remove plain JPGs from git if tracked
- [ ] Wire `preBuild` → `decryptGrandparentAssets`
- [ ] Add `GRANDPARENT_ASSET_KEY` to GitHub Actions secrets
- [ ] Update `.github/workflows/android.yml` (or rely on preBuild + env)
- [ ] README: one paragraph on key setup for maintainers
- [ ] Optional: fail release build on `main` if key missing (no silent placeholder ship)

**Estimated scope:** ~80–120 lines (Gradle task, small script, gitignore, workflow, README).

---

## What this does not solve

- **APK inspection** — installed app still contains decodable JPEGs.
- **Key in CI** — anyone with repo admin access can read the GitHub secret or extract photos from a release APK.
- **Git history** — if plain JPGs were ever pushed, rotate or purge history (`git filter-repo`) before relying on encryption alone.

---

## Summary

Use **AES-256-GCM encrypted `.enc` files in the repo**, decrypt to gitignored `drawable-nodpi/*.jpg` at build time, key from **GitHub Actions secret** on CI and **`local.properties` locally**, with **generic placeholders** when the key is absent (fork PRs). No app UI changes required; CI release APKs behave exactly as today once the secret is configured.
