# ForgeUpscale mobile and bridge

Android client and Windows bridge source. FaceForge and AI Upscaler are separate runtime dependencies; models, user files, environments and output are not included.

The current bridge targets `G:\FaceForge_PerformanceLab` and `G:\softwares\Codex StyleGan\aiupscaler-next-experiment`, including their Python virtual environments and locally installed models. These paths are configured in the bridge server and workers. The bridge listens on port 8777. Run `bridge\install.bat` then `bridge\run.bat` after setting up those external projects. Keep the bridge on a trusted network.

Build the Android project in `mobile` with JDK 17, Android SDK 36 and Gradle 9.1.0. The Gradle wrapper JAR is not committed; supply a trusted Gradle wrapper JAR for that version or use a locally installed Gradle. The Android debug signing configuration refers to `G:\AndroidUser\.android\debug.keystore`; provide the existing signing key to upgrade an installed app, or configure a different local signing key for a clean installation. Never commit signing keys. Configure the laptop's current IP address in the app.

The FaceForge runtime working tree may differ from any published commit. This repository does not pin or supply either external runtime; compatibility must be verified against the installed versions before production use.
