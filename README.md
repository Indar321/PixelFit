# PixelFit - setup, step by step

1. Install Android Studio (free): https://developer.android.com/studio
2. Unzip this folder. In Android Studio choose File > Open and select the PixelFit folder.
3. Wait for "Gradle sync" to finish (first time takes several minutes and needs internet).
4. Put the app on your phone, either way:
   - USB: on the phone open Settings > About phone, tap Build number 7 times, then Developer options > turn on USB debugging. Connect the cable and press the green Run button.
   - APK file: Build > Build Bundle(s) / APK(s) > Build APK(s). Click "locate", copy app-debug.apk to your phone and install it.
5. Open the app and allow the music permission.

## Using it
- Exercises tab: tap an exercise for steps, tips, diet tip and the pixel animation.
- Pick music (Off, Random, one of your playlists, or Spotify), then press START. END saves the start and end time.
- Music tab: make playlists from songs on your phone. Paste a Spotify playlist link to use the Spotify option.
- History tab: every workout with start, end and total time.

## Notes
- Spotify: the app opens your playlist link in the Spotify app. Controlling Spotify inside this app needs Spotify's SDK and a free developer key. That is the next step if you want it.
- Local music can stop if Android closes the app in the background. A background service is a later upgrade.
- If Android Studio shows red errors, copy the error text and send it to Claude.

## Get the APK without Android Studio (GitHub, free)
1. Make a free account at https://github.com and create a new repository (+ > New repository).
2. Click "uploading an existing file". On a computer, unzip PixelFit.zip and drag everything inside the PixelFit folder (including the .github folder) into the page. Click Commit changes.
3. Open the Actions tab. The "Build APK" job starts by itself and takes about 5-8 minutes.
4. When it shows a green tick, open the run, scroll to Artifacts and download PixelFit-apk. Unzip it to get app-debug.apk, copy it to your phone and install it (allow "install unknown apps" when asked).
5. If the job shows a red cross, open it, copy the red error lines and send them to Claude.
