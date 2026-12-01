Zone Hunt - Android (Java) project

Build a debug APK in Google Colab (no PC needed) - see the steps given in chat.

Or on a PC with Android Studio:
1. New Project > Empty Views Activity, Java, minimum SDK 24, package com.zonehunt.
2. Replace the root and app Gradle files, the manifest, and the Java files with the ones here.
3. Press Run with an Android phone connected (USB debugging on).

Rules check on a PC (no phone needed):
   javac -d out app/src/main/java/com/zonehunt/MatchEngine.java tools/EngineCheck.java
   java -cp out com.zonehunt.EngineCheck
