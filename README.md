# FaceForge Phone Agent and Bridge

Android client and Windows bridge source. The bridge reuses the FaceForge Fast runtime when this repository is included as `components/phone-agent` in FaceForge Fast; it does not install a second copy of the FaceForge dependencies.

## Integrated Setup

In FaceForge Fast, run `install-phone-agent.bat`. The bridge shares the FaceForge Fast Python environment and reads the app root from `FACEFORGE_ROOT` or discovers it from the component location. The bridge listens on port 8777. On the phone, enter the laptop's current Wi-Fi IPv4 address and port 8777; both devices must be on a trusted network.

Build prerequisites for the Android APK are JDK 17 and Android SDK 36. The Gradle wrapper pins Gradle 9.1.0 and its distribution checksum. Build output is `mobile/app/build/outputs/apk/debug/app-debug.apk` and is ignored by Git.

## Optional AI Upscaler

AI Upscaler remains a separate app and is not bundled. Set `FACEFORGE_UPSCALER_ROOT` to its checkout before running the bridge to enable upscale jobs. Without it, FaceForge swap jobs can still use this phone client and bridge; upscale endpoints report that the optional runtime is unavailable.

Models, private face data, signing keys, user files, environments, and generated output are not included. Keep the bridge on a trusted private network; it is not an authenticated public service.
