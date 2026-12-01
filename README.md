# Zone Hunt — Android GPS Game Prototype

**Current status: Android prototype, not a release-ready multiplayer/AR game.**

## What currently works in the native Android build
- Landscape Android interface and settings
- Camera preview screen
- GPS-based player position after an acceptable location fix (the match clock waits for GPS)
- Local offline match rules with simulated bots
- Match timer, hiding phase, zone shrinking, outside-zone grace/damage, health and winner logic
- HUD ammo/weapon pickup controls (prototype buttons, not world-anchored loot)
- Debug APK build through GitHub Actions

## Not implemented yet
- Online multiplayer backend, lobby codes, real Quickplay matchmaking, or server-side player synchronization
- Spatial AR anchoring, camera-based detection, or real-world target recognition
- Map-based zone placement or hazard certification
- Physical loot spawning / AR interactions
- Production anti-cheat, account/authentication, privacy controls, moderation, and release QA

## Build
The repository's GitHub Actions workflow builds a debug APK and validates the APK package metadata and signature. Download the artifact from the latest successful workflow run and **extract the APK from the downloaded ZIP** before installing.

## Safety
Zone Hunt is a walking game prototype. Do not play near roads, railways, water, crowds, restricted/private property, or unsafe terrain. Stay aware of your surroundings, walk only, and stop if the area is unsafe. GPS and the prototype do not certify an area safe. The camera is preview-only and is not used to recognize or aim at real people.

## Current technical baseline
- Android application ID: `com.zonehunt`
- Minimum Android SDK: 24
- Compile SDK: 35
- Java: 17
- Version: 0.2 (debug)
