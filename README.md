<div align="center">
  <img src="assets/beatwave-hero-banner.jpg" width="100%" alt="BeatWave — Just Listen. Open-source Android music player with Liquid Glass UI">

  <br />

  <h1>BeatWave</h1>
  <p><strong>Just listen.</strong> An open-source Android music player crafted with Liquid Glass surfaces, kinetic Fisheye Lyrics, and community-driven releases.</p>
  <p><sub>Based on the FOSS app <a href="https://github.com/cosmictaserdev-creator/Convx">Convx</a> (<code>cosmictaserdev-creator/Convx</code>).</sub></p>

  <p>
    <a href="https://github.com/vortexapps67/BeatWave/releases/latest">
      <img src="https://img.shields.io/badge/Download-Latest%20Release-5268D8?style=for-the-badge&logo=android&logoColor=white" alt="Download BeatWave Latest Release">
    </a>
    <a href="https://github.com/vortexapps67/BeatWave/stargazers">
      <img src="https://img.shields.io/github/stars/vortexapps67/BeatWave?style=for-the-badge&logo=github&color=11131a" alt="BeatWave stars on GitHub">
    </a>
    <a href="https://github.com/vortexapps67/BeatWave/forks">
      <img src="https://img.shields.io/github/forks/vortexapps67/BeatWave?style=for-the-badge&logo=github&color=11131a" alt="BeatWave forks on GitHub">
    </a>
    <a href="https://github.com/vortexapps67/BeatWave/releases">
      <img src="https://img.shields.io/github/downloads/vortexapps67/BeatWave/total?style=for-the-badge&label=downloads&logo=github&color=11131a" alt="Total BeatWave release downloads">
    </a>
  </p>

  <p>
    <a href="https://beatwave.de5.net">
      <img src="https://img.shields.io/badge/Website-beatwave.de5.net-0ea5e9?style=for-the-badge&logo=googlechrome&logoColor=white" alt="BeatWave Website">
    </a>
    <a href="https://instagram.com/vortex.apps">
      <img src="https://img.shields.io/badge/Instagram-%40vortex.apps-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="VortexApps on Instagram">
    </a>
    <a href="upi://pay?pa=akshanshsinha67%40axl&pn=VortexApps&cu=INR">
      <img src="https://img.shields.io/badge/Donate-UPI-6B4EFF?style=for-the-badge" alt="Donate via UPI">
    </a>
  </p>
  <p><strong>UPI ID:</strong> <code>akshanshsinha67@axl</code></p>

  <p>
    <a href="#features">Features</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#download">Download</a> ·
    <a href="#project-structure">Architecture</a> ·
    <a href="#build-locally">Build</a> ·
    <a href=".github/CONTRIBUTING.md">Contributing</a> ·
    <a href="https://github.com/vortexapps67/BeatWave/issues">Issues</a>
  </p>

  <p>
    <img src="https://img.shields.io/github/license/vortexapps67/BeatWave?style=flat-square&color=38bdf8" alt="GPL-3.0 license">
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0 and later">
    <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Multiplatform">
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  </p>
</div>

---

> [!NOTE]
> BeatWave ships with a built-in **GitHub Releases Update Banner** — whenever a new APK drops, you get a clean card right on your Home screen.

## At a Glance

| | Highlight | What you get |
| :---: | --- | --- |
| **01** | **Fisheye Lyrics** | Real-time AGSL convex lens warp, **45.sp** kinetic word-by-word spotlight, offline Hinglish toggle, atmosphere particles, and multi-line story Share Cards. |
| **02** | **Liquid Glass UI** | Frosted, refractive glass sheets, floating navigation, Cupertino-style controls, and **19 vivid app icons**. |
| **03** | **Smooth Playback** | Fast InnerTube streaming with smart local caching, prefetching, Automix, and **7 crossfade curve styles**. |
| **04** | **BeatWave Wrapped** | Animated Spotify-style recap cards with one-tap **Share image** PNG export stamped with the BeatWave logo. |
| **05** | **Community & Admin** | Supabase-powered feedback & feature voting board, public admin replies, live pinned announcements, and maintenance notices. |

---

## Screenshots

<div align="center">
  <img src="assets/screenshot-home.jpg" width="320" alt="BeatWave Home screen showing Liquid Glass navigation bar, seasonal Santa cap logo, Jump Back In hero card, and quick-play grid">
  <br />
  <sub>Home Screen — Liquid Glass floating navigation, Jump Back In hero card, and quick-play grid</sub>
</div>

---

## Features

### Fisheye Lyrics & Share Cards
- **AGSL Convex Fisheye Lens:** Wide-angle barrel distortion with dead-center vertical lock, depth-of-field blur, and rim-only dispersion on API 33+ (with a smooth 3D curve fallback on older Android versions).
- **Kinetic Word-by-Word Spotlight:** Bold **45.sp** typography with customizable lens tint and highlight styles — *Alternating*, *Cutout Pill*, *Underline*, *Glow*, or *Minimal*.
- **Devanagari / Gurmukhi → Hinglish:** Zero-dependency offline transliteration toggle for instant sing-alongs in Roman script.
- **Multi-Line Share Cards:** Long-press any line or tap **Share** to pick 1–5 lines and export a sharp story card with blurred album art, baked Fisheye effects, and the BeatWave watermark.
- **Atmosphere Particles:** Toggle between **Snowflakes**, **Floating Stars**, **Warm Embers**, or **Off** right inside Lyrics Settings.

### Playback & Transitions
- Fast streaming via BeatWave's InnerTube client with local caching and upcoming-queue prefetching.
- **7 Crossfade Curve Styles**, Automix, and DJ-style transitions across manual and queue switches.
- Background playback with lock-screen, notification, and Android Auto controls.
- Equalizer, playback speed control, sleep timer, offline downloads, and local library management.

### BeatWave Wrapped
- Animated story-style listening recap inspired by modern year-in-review experiences.
- One-tap **Share image** button on every card that exports a crisp PNG with the BeatWave logo.

### Customization & Craft
- **19 Full-Color App Icons** with vivid diagonal gradients plus a crisp, square-padded monochrome default icon.
- Frosted Liquid Glass surfaces across sheets, menus, and floating bars.
- Adaptive layouts tuned for phones and wider screens.
- Toggleable Christmas Santa cap easter egg on Home & About logos (auto-hides January 20).

### Community & Admin Panel (Supabase)
- **Feature Voting Board:** Submit suggestions or bug reports, upvote top ideas (tap again to unvote), and read public admin reply notes.
- **Admin Panel (Settings):** Password-protected dashboard to filter, update status, reply publicly, delete reports, reset votes, manage/pin/delete announcements, and toggle a live maintenance notice.
- **Live Home Banners:** Soft dismissible pinned announcements banner, maintenance/outage status strip, and GitHub Releases update banner.

### Library & Integrations
- Local storage and network shares (**SMB** & **WebDAV**).
- Spotify playlist import.
- Discord Rich Presence, Last.fm scrobbling, music recognition, and **Listen Together**.

---

## Download

1. Open [GitHub Releases](https://github.com/vortexapps67/BeatWave/releases/latest).
2. Download the latest **Universal** APK (or `arm32` on 32-bit-only devices).
3. Install on **Android 8.0 (API 26) or newer**.

> [!TIP]
> Only install APKs from the official [vortexapps67/BeatWave](https://github.com/vortexapps67/BeatWave/releases) releases page.

---

## Project Structure

BeatWave is a modular **Kotlin Multiplatform + Android** Gradle project organized by capability:

| Module / Path | Responsibility |
| --- | --- |
| `app/` | Android app, Compose UI screens (Home, Lyrics, Wrapped, Settings, Admin Panel), ViewModels, playback service, persistence, and DI wiring. |
| `core/` | Shared foundational modules: `design-system/`, `hig/`, and `innertube/`. |
| `feature/` | Modular feature layers: `account/`, `canvas/`, `catalog/`, `history/`, `library/`, `listen-together/`, `lyrics/`, `modules/`, `network-storage/`, `playback/`, and `search/`. |
| `artwork/` | Artwork loading, caching, and smooth transitions. |
| `canvas/` | Animated canvas support. |
| `spotify/` | Spotify authentication and playlist import. |
| `integrations/` | Discord, Last.fm, music recognition, and related integrations. |
| `network-storage/` | SMB and WebDAV music source wiring. |
| `spine/` | Add-on module hosting and lifecycle. |
| `listen-together-server/` | Backend server component for Listen Together. |
| `supabase/` | SQL schemas and RPCs for feedback, voting, announcements, and maintenance status (`suggestions.sql`, `community.sql`). |

---

## Build Locally

### Requirements
- **JDK 21**
- **Android Studio** with **Android SDK 37**
- **Android NDK** (for native components)

### Steps

```bash
git clone https://github.com/vortexapps67/BeatWave.git
cd BeatWave
```

To enable Supabase community features and the Admin Panel, copy `.env.example` to `.env` and fill in your credentials.

```bash
# Build a debug APK (no Google Play Services)
./gradlew :app:assembleUniversalFossDebug

# Run unit tests
./gradlew :app:testUniversalFossDebugUnitTest
```

On Windows, use `gradlew.bat` with the same task names. Use `Gms` variants (e.g. `assembleUniversalGmsDebug`) if you want Google Cast support.

---

## Credits

BeatWave builds on the shoulders of great open-source projects:

- **Convx (FOSS base)** by [Cosmic Taser](https://github.com/cosmictaserdev-creator) ([Repository](https://github.com/cosmictaserdev-creator/Convx)) — the open-source FOSS app BeatWave is based on.
- **BeatWave (upstream)** by [Cosmic Taser](https://github.com/cosmictaserdev-creator) ([Repository](https://github.com/cosmictaserdev-creator/BeatWave)) — upstream BeatWave codebase.
- **Vivi Music** by [vivizzz007](https://github.com/vivizzz007) ([Repository](https://github.com/vivizzz007/vivi-music)) — original base app.
- **Mochy Music** by [realidkroo](https://github.com/realidkroo) ([Repository](https://github.com/realidkroo/Mochy-Music)) — player sheet handle, flow lyrics page, and motion inspiration.
- **BitChord** by [kushagrasinghx](https://github.com/kushagrasinghx) ([Repository](https://github.com/kushagrasinghx/BitChord)) — lyrics providers, parsers, and panel foundations.
- **Flamingo** by [Yos-X](https://github.com/shouryadixitisverycool) ([Repository](https://github.com/shouryadixitisverycool/Flamingo)) — lyrics renderer and player chrome values.
- **MeloX-Android** by [lladlam](https://github.com/lladlam) ([Repository](https://github.com/lladlam/MeloX-Android)) — artwork transition timing in `artwork/`.
- **Square** by [Lelonio](https://github.com/Lelonio) ([Repository](https://github.com/Lelonio/Square)) — official music video matching.
- **compose-hig** by [ienground](https://github.com/ienground) ([Repository](https://github.com/ienground/compose-hig)) — portions of `core/hig/`.
- **librespot** by [librespot-org](https://github.com/librespot-org) ([Repository](https://github.com/librespot-org/librespot)) — Spotify Connect core vendored under `spotify/native/vendor/`.

See [NOTICE](NOTICE) for full third-party attribution details.

---

## Links & Support

- **Website:** [beatwave.de5.net](https://beatwave.de5.net)
- **Instagram:** [@vortex.apps](https://instagram.com/vortex.apps)
- **UPI:** `akshanshsinha67@axl` ([Pay via UPI](upi://pay?pa=akshanshsinha67%40axl&pn=VortexApps&cu=INR))

---

## Contributing & Legal

Contributions, bug reports, and ideas are welcome — check out the [Contributing Guide](.github/CONTRIBUTING.md), [Code of Conduct](CODE_OF_CONDUCT.md), and [Security Policy](SECURITY.md).

BeatWave is an independent open-source project and is not affiliated with, endorsed by, or connected to YouTube, Google, or their affiliates. Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).

## Star History

<a href="https://www.star-history.com/?repos=vortexapps67%2FBeatWave&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=vortexapps67/BeatWave&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=vortexapps67/BeatWave&type=date&theme=light&legend=top-left" />
    <img alt="BeatWave star history chart" src="https://api.star-history.com/chart?repos=vortexapps67/BeatWave&type=date&legend=top-left" />
  </picture>
</a>

---

<div align="center">
  <sub>Maintained by <a href="https://github.com/vortexapps67">VortexApps</a></sub>
</div>
