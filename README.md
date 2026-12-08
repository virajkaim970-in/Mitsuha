# Mitsuha — standalone Android project

**Package:** `com.mitsuha.island`  
**Version:** 1.1  
**Minimum Android:** 8.0 (API 26)  
**Project independence:** Mitsuha is a separate app. It does not import, depend on, or share code with Hikari.

## What this revision improves

- Uses Android Gradle Plugin 9.5.0 with Gradle 9.6.1 compatibility and AGP's built-in Kotlin support.
- Adds a user-started foreground service so Android is less likely to stop the floating island while another app is open.
- Declares the Android 14+ `specialUse` foreground-service type and its required permission/subtype.
- Checks notification-listener and overlay permissions before attempting to start the island.
- Fixes density handling in the settings screen and applies appearance changes to an already-running island.
- Adds controls for width, height, corner radius, background opacity, border thickness and accent colour.
- Improves drag handling so tapping expands/collapses while dragging moves the island.
- Shows available media artwork, title, artist and playback state.
- Registers media-session callbacks and cleans them up when the service stops.
- Adds a persistent notification with a Stop action and a shortcut back to Mitsuha.
- Uses a package-scoped, non-exported dynamic receiver for internal refresh events.

## Build requirements

- JDK 17
- Gradle 9.6.1 (select this version in AndroidIDE if it asks)
- Android Gradle Plugin 9.5.0
- Android SDK Platform 36 and Build Tools installed

Open the `Mitsuha` project folder in AndroidIDE. Let it sync dependencies, then choose **Build > Assemble Debug**. If AndroidIDE offers a Gradle version selector, use **9.6.1**. The included `gradle-wrapper.properties` records the compatible distribution version; AndroidIDE can use its configured Gradle installation. Do not downgrade this project to an older AGP 8.x configuration.

## First-run setup

1. Install and open Mitsuha.
2. Tap **Enable music detection** and enable Mitsuha in Android's Notification access settings.
3. Return to Mitsuha.
4. Tap **Allow display over other apps** and allow it.
5. Tap **Start Mitsuha Island**.
6. Start music in Spotify or JioSaavn. Tap the island to expand it; drag its header to reposition it.
7. Use Island Studio to adjust its size, shape, opacity, border and accent colour. Changes are applied live.

## Important platform notes

- Music control uses Android's active media sessions. Spotify/JioSaavn must publish an active session for Mitsuha to show metadata and send transport commands. Exact behaviour can vary by app version, device and playback state.
- Mitsuha does not request Spotify/JioSaavn passwords, download songs, or bypass subscription restrictions.
- The foreground-service notification is required by modern Android to keep a user-started overlay service running reliably. Android may show the app in its active-apps area.
- Android blocks overlays on some secure/system screens. Mitsuha cannot override those protections.
- If notification access is disabled or revoked, return to Mitsuha and enable it again.

## Verification status

The project files, manifest XML, package declarations and Gradle configuration were reviewed and updated. This workspace does not contain an Android SDK or a connected Samsung tablet, so an APK build and on-device runtime test could not be performed here. Treat this as a source-level repair, not a claim that every device-specific issue has been eliminated. If AndroidIDE reports a build error, share the complete first error block and it can be corrected against the actual toolchain output.
