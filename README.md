# Lightweight Android Video & Audio Player

A high-performance, battery-efficient Android multimedia player built using modern AndroidX Media3 (ExoPlayer) and clean architectural patterns. Designed for a minimal resource footprint, instant media synchronization, and strict lifecycle control.

## Purpose
This project provides a fast, distraction-free local media playback experience on Android devices. It eliminates heavy background services, bloated dependencies, and fake file references, ensuring a reliable tool for playing device-stored video assets without taxing system resources.

## Core Features
- **Dynamic Storage Synchronization**: Automatically scans device storage via `ContentResolver` on every launch, verifying file descriptors live to completely filter out deleted or ghost files.
- **Hardware-Accelerated Playback**: Powered by ExoPlayer and `PlayerView` for smooth video rendering with minimal CPU and battery consumption.
- **Smart Lifecycle Management**: Cleans up and releases all player instances and media sessions instantly when the app is swiped away from recent tasks (`onTaskRemoved`), ensuring no unwanted background persistence.
- **Adaptive Time Formatting**: Dynamically switches between `hh:mm:ss` for extended content and `mm:ss` for shorter clips.
- **In-App Instant Search**: Features a reactive popup search dialog inside the player interface to instantly filter and jump between playlist items.
- **System-Adaptive Design**: Built with Material3 DayNight themes and integrated with the native AndroidX Splash Screen API for a polished launch transition.

## Tech Stack
- **Language**: Java
- **Framework & Libraries**: AndroidX Media3 (ExoPlayer, Session, UI), AndroidX Core Splashscreen, RecyclerView, Guava Android
- **Minimum SDK**: 30 (Android 11+)
- **Target SDK**: 36

## Building & Installation
1. Clone the repository to your local machine.
2. Open the project directory in Android Studio.
3. Click **Sync Project with Gradle Files** to download and resolve dependencies.
4. Connect an Android device or emulator and click **Run** to build the application.
