# R8 rules for the release build (app/build.gradle.kts, isMinifyEnabled).
# The libraries (Compose, Room, coroutines, Play app-update, Credential Manager) bring their own
# rules; the app itself uses no reflection on its own classes, so little is needed here.

# Crash reports keep file names and line numbers; Play turns the renamed names back with the
# mapping file inside the AAB.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Sign in with Google: Credential Manager finds its Play services provider by class name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
