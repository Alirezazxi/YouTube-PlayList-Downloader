# YouTube PlayList Downloader (Universal Android Edition — Powered by yt-dlp & FFmpeg)

Universal Android application (`minSdk 24` / Android 7.0+ through `targetSdk 35` / Android 15) built with **Kotlin + Jetpack Compose + Material 3**, embedding **`yt-dlp`** (`io.github.junkfood02.youtubedl-android`) and **`FFmpeg`** for downloading YouTube videos up to **8K (4320p)** and entire playlists, styled in the **SOFTWARE-ME Academic Identity**.

## Key Features
- **Up to 8K (4320p) & Audio Extraction**: Supports `8K (4320p)`, `4K (2160p)`, `2K (1440p)`, `1080p`, `720p`, `480p`, `360p`, `MP3`, and `M4A`. Automatically merges high-resolution adaptive video and audio streams via bundled **FFmpeg** into `MP4` or `MKV`.
- **Single Video & Full Playlist Support**: Supports `youtube.com/watch?v=...`, `youtu.be/...`, `youtube.com/shorts/...`, `youtube.com/live/...`, and `youtube.com/playlist?list=...`.
- **Sequential Playlist Queue**: Multi-select checklist with `Select All` / `Deselect All`, 1-by-1 sequential execution, per-item `Pause` / `Resume` / `Cancel`, `Retry Failed`, and automatic playlist subfolders.
- **Built-in `yt-dlp` Updater**: Update the embedded `yt-dlp` engine directly from Settings (`Update yt-dlp Engine`).
- **Storage Access Framework (SAF)**: Saves to `Downloads/YouTubeDownloader` by default or any user-chosen folder.
- **Live Bilingual UI**: Instant **FA / EN** switching, **Ivory Light / Midnight Navy Dark** themes, and bundled `Gohar` / `IranNastaliq` / `Classic Serif` fonts in Settings.

## Build & Release via GitHub Codespaces / Actions
1. Upload and unzip `YouTubePlayListDownloader-Android.zip` in your GitHub Codespaces repository:
   ```bash
   unzip -o YouTubePlayListDownloader-Android.zip && rm -f YouTubePlayListDownloader-Android.zip
   git add .
   git commit -m "Add YouTube PlayList Downloader (yt-dlp + 8K) Android app"
   git push origin main
   git tag v1.0.0
   git push origin v1.0.0
   ```
2. GitHub Actions (`.github/workflows/android-release.yml`) runs `gradle testDebugUnitTest`, compiles and signs `YouTubePlayListDownloader-Universal.apk`, and publishes it to **Releases**.
