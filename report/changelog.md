# Changelog

**NoTube** — commit-by-commit release log (newest first).

---

## `200f10f` — grandparent mode/other UI fixes

**Shipped in 1.0.103** · 2026-07-07 (9:00 AM EDT)

- Grandparent mode: simplified Nipotine branding with large-type history UI (Settings toggle; on by default).
- Settings screen preview SVG and manifest persistence for grandparent mode state.
- History and download UI polish bundled with the mode work.

---

## 1.0.103 · `2f2b019` — fix drag+drop white flicker

**Released:** 2026-07-06 (4:35 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/2f2b0190ac489cf87a25690075c2acb940ea4321)

- History drag-and-drop reorder no longer flashes a white gap while the list settles.
- Gradle wrapper and compile-kotlin skill updates; CI workflow pinned to Node 24 actions.

---

## 1.0.102 · `0bd4b6b` — fix drag/drop

**Released:** 2026-07-06 (8:24 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/0bd4b6b217dcfc0d0403193ac2b78fd3da7905d4)

- History drag-and-drop reordering stability fixes.

---

## 1.0.101 · `c40e6b0` — fix flicker and glitches

**Released:** 2026-07-06 (3:38 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/c40e6b01f35252de4aad86ad0d5290330d44b778)

- Player and history flicker/glitch fixes after recent UI changes.

---

## 1.0.100 · `f77da71` — quick flickering

**Released:** 2026-07-05 (6:22 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/f77da7101e9a8af727e2acd53181080bb168c184)

- Quick fix for list flickering during scroll and reorder.

---

## 1.0.99 · `6d5fb91` — audio progress

**Released:** 2026-07-05 (5:47 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/6d5fb91b952269927193c73d50a3ae34bfc5817d)

- Audio-only downloads show playback progress on the history row.

---

## 1.0.98 · `de78881` — fix prev/next and audio skip

**Released:** 2026-07-05 (5:35 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/de7888151591d21b93ad6b08270ba0e5735b3cb3)

- Prev/next skip and audio-only queue navigation fixed to stay in sync with `PlaybackHub`.

---

## 1.0.97 · `b7288f4` — fix pingpong glitch

**Released:** 2026-07-05 (9:22 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/b7288f4b2301ef53587a226d39b9cc70b31f2cdc)

- Ping-pong autoplay edge case no longer loops the same clip.

---

## 1.0.96 · `9925e5c` — remove extra file

**Released:** 2026-07-05 (9:10 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/9925e5c5c0b8699f56d6494834044f3915fbd0e5)

- Remove extra file.

---

## `05ccfff` — UI fixes small

**Shipped in 1.0.94** · 2026-07-05 (9:04 AM EDT)

- UI fixes small.

---

## 1.0.94 · `fc42581` — minor UI fix

**Released:** 2026-07-05 (7:06 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/fc425813f444873177dc01cb25de5b90883b0d53)

- Minor UI fix.

---

## 1.0.93 · `706fca2` — Settings reorg/download whatsapp/color update

**Released:** 2026-07-04 (4:19 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/706fca2996f29a322659c8774e27eb8f223d1dac)

- Settings screen reorganized; WhatsApp share import path; refreshed folder accent color picker.
- Folder accent palette comparison and color-dialog preview SVGs.

---

## 1.0.91 · `29771e2` — readme update

**Released:** 2026-07-04 (8:46 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/29771e22781bbff70b77373738b1a35d7bcfe17f)

- readme update.

---

## `35e10ee` — UI parity with listed

**Shipped in 1.0.90** · 2026-07-04 (8:43 AM EDT)

- UI parity with listed.

---

## 1.0.90 · `ad111ee` — download chapt and descrption/whatsapp ext

**Released:** 2026-07-04 (3:38 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/ad111ee8a8f97679aaf2417a4c2b2ffb7bd5b0fa)

- Chapter markers and description timestamps on downloads; WhatsApp media extension handling.

---

## 1.0.89 · `dff4bf4` — import uploads and shared/UI fix

**Released:** 2026-07-04 (3:08 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/dff4bf4c81982545ad2755d5b1bfd81d56d80664)

- Import shared uploads and shared files with Save-to picker; history UI fixes.

---

## 1.0.88 · `5b03a3a` — better persistence/cleanup data

**Released:** 2026-07-01 (3:37 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/5b03a3a3c32d5da13cbd923c9081ecb0e8d1631c)

- `StateManifest` persistence hardening; startup cleanup for stale temp files and orphaned state.
- Bookmark and settings state survive process death more reliably.

---

## 1.0.87 · `b448bc3` — Minor UI fix/settings for skip time

**Released:** 2026-06-30 (1:10 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/b448bc3ac2d45db912ee904a87ff44019930721c)

- Minor UI fix.
- Settings for skip time.

---

## 1.0.86 · `53a1d29` — update skip with playback speed

**Released:** 2026-06-29 (6:38 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/53a1d2930df66e8580d7bca4d8c5f950b6ae9cb3)

- Skip interval scales with playback speed so ±5 s stays musically consistent.

---

## 1.0.85 · `c260253` — show folder total

**Released:** 2026-06-27 (2:01 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/c260253130b723704f6a446be183b08d36d763be)

- Show folder total.

---

## 1.0.84 · `e6b6a79` — update settings

**Released:** 2026-06-27 (10:56 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/e6b6a79505a974d9718e0720a12c704ab96164f5)

- Update settings.

---

## 1.0.83 · `ef3df62` — update chevrons

**Released:** 2026-06-26 (2:05 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/ef3df626fdecde2fd1ac4bef2a7c8cebee09e8c1)

- Update chevrons.

---

## 1.0.82 · `739e64b` — delete folder

**Released:** 2026-06-26 (12:40 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/739e64b369c733f8163a176ec5c36680c0a1ce68)

- Delete folder.

---

## 1.0.81 · `8fc97ed` — fix drag to reorder

**Released:** 2026-06-26 (12:26 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/8fc97ed2969323d1ccea7ed171c310b4ba4a4548)

- Fix drag to reorder.

---

## 1.0.80 · `09871b9` — cleanup action

**Released:** 2026-06-26 (11:20 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/09871b9b952f59d20d48b37a521dde1812f6a170)

- Cleanup action.

---

## 1.0.79 · `54909be` — shuffle/collapse on long press

**Released:** 2026-06-26 (11:07 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/54909be9ca70f478d0c15e62dedec7b29321eea9)

- Long-press folder row to shuffle contents or collapse/expand the folder.

---

## 1.0.78 · `f1ad33b` — remove old unlisted

**Released:** 2026-06-26 (10:18 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/f1ad33bac34867208ff8c9f8d41dd93cf3f662bc)

- Remove old unlisted.

---

## 1.0.77 · `7bdabad` — clickable link and check retry

**Released:** 2026-06-20 (9:49 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/7bdabad77a731931294909b352fbc06d81073cd5)

- Clickable links in video descriptions; download retry on failure.

---

## 1.0.76 · `2e0eeb2` — redo drag up/down

**Released:** 2026-06-18 (8:40 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/2e0eeb2989a8d289b970e016b005ded9c016b9a9)

- Redo drag up.
- Down.

---

## 1.0.75 · `d580101` — minor UI fixes

**Released:** 2026-06-17 (7:30 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/d58010120993147c68785c0f4930fd25eaa45d07)

- Minor UI fixes.

---

## 1.0.74 · `9c2610a` — move to UI

**Released:** 2026-06-17 (8:31 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/9c2610adb24cbb37ef2db20b0f9339bc006cb1e0)

- Move to UI.

---

## 1.0.73 · `1960663` — fix duration/add nomedia

**Released:** 2026-06-16 (3:53 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/196066363511b3cf27d5bad4096aec04bbb812bb)

- Fix duration.
- Add nomedia.

---

## 1.0.72 · `0232de1` — double tap 5 sec / minor UI

**Released:** 2026-06-16 (9:46 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/0232de17189439611e31d1128516c56c76b1e043)

- Double tap 5 sec.
- Minor UI.

---

## 1.0.71 · `4f65ce5` — simplify list of large videos

**Released:** 2026-06-16 (8:52 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/4f65ce561bb295e29ebf059ec914a88374b3eccc)

- Simplify list of large videos.

---

## 1.0.70 · `f5618b0` — find large videos

**Released:** 2026-06-15 (7:37 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/f5618b0482ca2ea10fddbfde0557f505053498fd)

- Find large videos screen lists biggest files to reclaim space.

---

## 1.0.69 · `a542983` — migrate DB to add videosize

**Released:** 2026-06-15 (6:18 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/a542983c12aa064c331bcc9eb45b40839383d837)

- Migrate DB to add videosize.

---

## 1.0.68 · `61d62db` — full screen fixes + media info

**Released:** 2026-06-15 (4:59 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/61d62dbf68615646bc89d67fac43d699b7638177)

- Full screen fixes + media info.

---

## 1.0.67 · `085cc47` — minor fullscreen UI fixes

**Released:** 2026-06-15 (2:23 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/085cc47b4fce7727c91cbeb854dac637afe851f3)

- Minor fullscreen UI fixes.

---

## 1.0.66 · `0ecd89e` — ui full player

**Released:** 2026-06-15 (2:06 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/0ecd89eb7589cf36c36bc43f6e774bfb30666ca5)

- Ui full player.

---

## 1.0.65 · `fbf9823` — drag UI fix

**Released:** 2026-06-13 (12:13 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/fbf982396791467c8e61cef85c8cebab6d800a6a)

- Drag UI fix.

---

## 1.0.64 · `2a98418` — storage pie chart/+- 5 sec/drag UI fix

**Released:** 2026-06-13 (11:46 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/2a984182e3f0a61bae6a2c2b6552d9fbdf51a801)

- Settings storage pie chart; ±5 s skip buttons; drag-reorder UI polish.

---

## 1.0.63 · `57b2698` — new car tree browse/UI play fixes

**Released:** 2026-06-11 (6:16 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/57b269846d15482a54f54790afde3eb9fa64d41a)

- New car tree browse.
- UI play fixes.

---

## 1.0.62 · `bbe0f8e` — fullscreen landscape

**Released:** 2026-06-10 (1:02 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/bbe0f8ef062b94fe6fbd424692deaa1797523695)

- Fullscreen landscape.

---

## 1.0.61 · `7623386` — fix for "playing now" in car

**Released:** 2026-06-09 (1:23 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/7623386355d487653e0af55308e4e6d354e884ef)

- Fix for "playing now" in car.

---

## 1.0.60 · `28cfe8b` — bookmarks UI

**Released:** 2026-06-07 (8:49 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/28cfe8b554b8e9c7c4f5457f774a45cae9736c90)

- Per-video bookmark markers on the seek bar and bookmark jump UI.

---

## 1.0.59 · `03c9106` — minor UI update

**Released:** 2026-06-03 (4:22 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/03c9106c9c876ee25d11ad71baf18b43e2cdf264)

- Minor UI update.

---

## 1.0.58 · `f7be00e` — swap left/right

**Released:** 2026-06-03 (4:13 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/f7be00e940c7b991e407bbe45f10f947fbdf70b1)

- Swap left.
- Right.

---

## 1.0.57 · `c02a72a` — minor UI changes in player

**Released:** 2026-06-03 (4:03 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/c02a72a418d205ec99df8c07cc5e2ed44d7545f1)

- Minor UI changes in player.

---

## 1.0.56 · `41c92c4` — volume piano/stop when going unlisted-main/prev goes to prev

**Released:** 2026-06-03 (2:52 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/41c92c4be6b5e1deac42bc47b8128e5a0d726d19)

- Volume piano.
- Stop when going unlisted-main.
- Prev goes to prev.

---

## 1.0.55 · `962ec2e` — another playback fix

**Released:** 2026-06-02 (8:07 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/962ec2e713eebcd7c3424e46ab7f0214596c2d50)

- Another playback fix.

---

## 1.0.54 · `23a6dca` — fix again playback

**Released:** 2026-06-02 (7:56 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/23a6dca32ec8d729eecc8c9c75211cad98b8996f)

- Fix again playback.

---

## 1.0.53 · `de39d65` — fix playback issues and snackbar (hopefully)

**Released:** 2026-06-02 (7:42 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/de39d651035cdef75b2a980d5baec4f7fb99346b)

- Fix playback issues.
- Snackbar (hopefully).

---

## 1.0.52 · `4078197` — fix playback issues

**Released:** 2026-06-02 (6:41 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/4078197efdc5c58cc6a4c70a53dc3524efcd2025)

- Fix playback issues.

---

## 1.0.51 · `4f5e4ff` — delete unneeded files

**Released:** 2026-06-02 (6:20 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/4f5e4ff8ff4212d38f0ecd704130c884763f10d7)

- Delete unneeded files.

---

## 1.0.50 · `18a0f14` — fix broken tests

**Released:** 2026-06-02 (6:15 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/18a0f140a2e766fde77dfdba6e166b616577469b)

- Fix broken tests.

---

## `df3fbf0` — minor UI updates

**Shipped in 1.0.48** · 2026-06-02 (5:56 PM EDT)

- Minor UI updates.

---

## 1.0.48 · `7442844` — UI changes/add preview to README

**Released:** 2026-06-02 (2:59 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/744284454a83114a404d8ea93b9d621c6458556a)

- UI changes.
- Add preview to README.

---

## 1.0.47 · `aa56fe8` — UI updates

**Released:** 2026-06-02 (2:18 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/aa56fe84920150daca54d9c1bd9b667ec6d52906)

- UI updates.

---

## 1.0.46 · `86d2afc` — piano keyboard/more auto

**Released:** 2026-06-02 (1:15 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/86d2afc9fea0c46beddf3ea6f706bc7ce4224029)

- On-screen piano keyboard reference; expanded Android Auto integration.

---

## 1.0.45 · `48785ce` — download folder choice/persist URL and quality

**Released:** 2026-06-01 (4:14 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/48785ce7c6d1c9c446607887697f0b6e7c05fe3b)

- Per-download **Save to** folder picker; URL and quality choices persist for the next download.

---

## 1.0.44 · `17433dc` — file count/more android auto

**Released:** 2026-05-31 (5:26 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/17433dc351fcd8985e7d5246695edf8e9155fbf8)

- File count.
- More android auto.

---

## 1.0.43 · `e498386` — android auto/video count

**Released:** 2026-05-31 (10:58 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/e4983865ad1cee1e1ad8a1369b22ff607731c44e)

- Android auto.
- Video count.

---

## 1.0.42 · `d786576` — fixed broken build

**Released:** 2026-05-30 (5:19 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/d786576ffc7e4d4d835bd9c6adf46bc50706c0b0)

- Fixed broken build.

---

## `6dfbbc7` — update auto/move precision action label

**Shipped in 1.0.40** · 2026-05-30 (4:44 PM EDT)

- Update auto.
- Move precision action label.

---

## 1.0.40 · `f249ca6` — fix readme/precision bar

**Released:** 2026-05-30 (2:13 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/f249ca6992c6be24dfe704e895a1918a9e400ab1)

- Fix readme.
- Precision bar.

---

## 1.0.39 · `230e298` — adjust player speed/minor UI fix

**Released:** 2026-05-30 (11:19 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/230e2983becbb685e00fc8a30449aca3a6da9c69)

- Adjust player speed.
- Minor UI fix.

---

## 1.0.38 · `c1026d2` — pinch to zoom/precision scrub/padding

**Released:** 2026-05-30 (10:37 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/c1026d2d96c958e5ce873cf71015572db5d5c2f8)

- Pinch-to-zoom and precision scrub bar on the player; padding tweaks.

---

## 1.0.37 · `1779623` — change private to unlisted/hide channel name

**Released:** 2026-05-30 (7:17 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/17796234d2a07e11b032aa3e4dc1d5073b78eda7)

- Renamed **Private** library to **Unlisted**; channel name hidden on history cards.

---

## 1.0.36 · `68c9259` — private stays private

**Released:** 2026-05-29 (11:26 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/68c9259234ec6ab200c5005a28ce1f74f9f37d3f)

- Private stays private.

---

## 1.0.35 · `a034c93` — fix color line/dragging

**Released:** 2026-05-29 (11:02 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/a034c93ac7e6f5872ff4c8c60d69236b4762500f)

- Fix color line.
- Dragging.

---

## 1.0.34 · `6226751` — clear cache/thin line joined/root->main

**Released:** 2026-05-29 (10:46 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/6226751c7a220d4ec08266d780dec6a9ae911500)

- Clear cache.
- Thin line joined.
- Root->main.

---

## 1.0.33 · `2381699` — android auto/private notification/better update progress

**Released:** 2026-05-29 (8:02 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/2381699be83805dfc721eaa6e99426167970bd67)

- Android Auto browse tree; private/unlisted library; update download progress in notification.

---

## 1.0.32 · `66e09d4` — fix animation/fix broken download

**Released:** 2026-05-29 (7:27 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/66e09d4cb7c672676b3589ba26270b6ee1914a42)

- Fix animation.
- Fix broken download.

---

## 1.0.31 · `fc1ff01` — auto update progress/private migration

**Released:** 2026-05-29 (7:13 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/fc1ff0168df0c3adb869cf5b5cb6d5f94b93e80f)

- Auto update progress.
- Private migration.

---

## 1.0.30 · `01e9f6a` — app update/minor fixes to colors and root

**Released:** 2026-05-29 (6:44 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/01e9f6a6b1c47f5b8fa2e1f76005f4f559038bbf)

- App update.
- Minor fixes to colors.
- Root.

---

## 1.0.29 · `6097acd` — folder color/fix folder movement

**Released:** 2026-05-29 (6:29 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/6097acd8f27eda949a05543df29a5558d6a1b9f5)

- Folder color.
- Fix folder movement.

---

## 1.0.28 · `ce25210` — add icon to audio files

**Released:** 2026-05-29 (6:14 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/ce252103fdee5b9ceb506866e476c41fee8e96b0)

- Add icon to audio files.

---

## 1.0.27 · `825a454` — smaller APK

**Released:** 2026-05-29 (4:23 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/825a454b353ac415df20f9f257333a5951352835)

- Smaller APK.

---

## 1.0.26 · `ec26285` — fix folder UI/improve update

**Released:** 2026-05-29 (4:18 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/ec26285439ce27eddeaf60a8fdb0aed35a2a2277)

- Fix folder UI.
- Improve update.

---

## 1.0.25 · `06bcddd` — fix mute/folder view

**Released:** 2026-05-29 (3:58 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/06bcddda45162054ff4102a33b083ca9390c6f85)

- Fix mute.
- Folder view.

---

## 1.0.24 · `3f029dc` — padding/mute/auto=update

**Released:** 2026-05-29 (10:53 AM EDT) · [commit](https://github.com/diegoboston/notube/commit/3f029dcaa8c3e79a00fd951dd11c36010ccd0910)

- Padding.
- Mute.
- Auto=update.

---

## 1.0.23 · `1d57667` — select quality for each download

**Released:** 2026-05-28 (5:56 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/1d57667c3e82c98e530f1488927231d1bf27747a)

- Select quality for each download.

---

## 1.0.22 · `bd6de92` — fix artifact size

**Released:** 2026-05-28 (4:38 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/bd6de9200b0649fa32965b721a26ff4ba09d54ae)

- Fix artifact size.

---

## 1.0.21 · `a4376d0` — autoupdate app

**Released:** 2026-05-28 (4:29 PM EDT) · [commit](https://github.com/diegoboston/notube/commit/a4376d03b1f024d2abf6748a0a55427210ac3fa0)

- In-app updates via GitHub Releases: Settings **Update app** and cold-start snackbar prompt.
- CI publishes versioned APK artifacts and GitHub Release with stable `app.apk` alias.

---

## `d84a95a` — pitch shift/thumbnails/tests

**2026-05-28 (4:18 PM EDT)**

- Per-video pitch transpose (−12…+12 semitones); thumbnail extraction on download.

---

## `a721cd0` — minor navigation and UI fix

**2026-05-27 (1:09 PM EDT)**

- Minor navigation.
- UI fix.

---

## `4d598e8` — fix triple tap

**2026-05-27 (11:40 AM EDT)**

- Fix triple tap.

---

## `24026a8` — privacy/full screen player ctl/collapse/edit filename

**2026-05-27 (11:24 AM EDT)**

- Privacy.
- Full screen player ctl.
- Collapse.
- Edit filename.

---

## `76d78cc` — collapse card, new icon, delete on player, play/stop on history

**2026-05-09 (5:06 PM EDT)**

- Collapse card.
- New icon.
- Delete on player.
- Play.

---

## `ed2b01b` — no minify, audio only, fix spinner and playback position, download playlist

**2026-05-09 (12:24 PM EDT)**

- Audio-only download mode; playlist download; playback position restore; disabled ProGuard minify for stability.

---

## `b9ad300` — fix controls for vertical videos

**2026-05-07 (4:40 PM EDT)**

- Fix controls for vertical videos.

---

## `a798dd1` — full screen, fix ratio, next/prev in player

**2026-05-07 (3:48 PM EDT)**

- Full screen.
- Fix ratio.
- Next.
- Prev in player.

---

## `884272b` — fix next/prev

**2026-05-05 (4:49 PM EDT)**

- Fix next.
- Prev.

---

## `029bf63` — Next/prev on UI and headphones

**2026-05-05 (2:14 PM EDT)**

- Next.
- Prev on UI.
- Headphones.

---

## `9a8d6de` — Auto-playback, fix drag

**2026-05-05 (1:33 PM EDT)**

- Auto-playback.
- Fix drag.

---

## `a63c9f9` — fix apk

**2026-05-05 (11:22 AM EDT)**

- Fix apk.

---

## `9626358` — y

**2026-05-05 (10:46 AM EDT)**

- y.

---

## `c8ed78e` — Bug fix: missing highlight. Add drag and play/stop icon.

**2026-05-05 (9:35 AM EDT)**

- Bug fix: missing highlight. Add drag.
- Play.
- Stop icon..

---

## `5cf3b82` — progress bar, manual reorder

**2026-05-05 (8:24 AM EDT)**

- Progress bar.
- Manual reorder.

---

## `2291a57` — UI changes

**2026-05-04 (4:46 PM EDT)**

- UI changes.

---

## `5396232` — video quality, change cache slider

**2026-05-04 (4:13 PM EDT)**

- Video quality.
- Change cache slider.

---

## `be14524` — Delete confirm, nice history UI

**2026-05-04 (4:04 PM EDT)**

- Delete confirm.
- Nice history UI.

---

## `66bc1a2` — MERGE

**2026-05-04 (3:06 PM EDT)** · merge commit

- MERGE.

---

## `5c4d9f2` — fix 403, fix ui

**2026-05-04 (2:15 PM EDT)**

- Fix 403.
- Fix ui.

---

## `8d747f5` — First demo

**2026-05-04 (1:11 PM EDT)** · first app commit

- Initial NoTube Android app: share-intent download via yt-dlp, Room history, ExoPlayer playback.
- CI workflow and README for sideload builds.

---

