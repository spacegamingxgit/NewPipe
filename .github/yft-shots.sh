#!/bin/sh
# Installs the built APK on the emulator and saves screenshots of the main screens
adb root; adb wait-for-device
APK=$(ls apk/*.apk | head -1)
adb install -g "$APK"
PKG=app.youfreetube.next
[ "${APK##*/}" = "YouFreeTube-update.apk" ] && PKG=app.youfreetube
shot() { sleep "$2"; adb exec-out screencap -p > "shots/$1.png"; }
mkdir -p shots
adb shell am start -n $PKG/org.schabi.newpipe.MainActivity; shot 1-home 25
adb shell am start -n $PKG/org.schabi.newpipe.youfreetube.MusicActivity; shot 2-music 6
adb shell am start -n $PKG/org.schabi.newpipe.youfreetube.ToolsActivity; shot 3-tools 6
adb logcat -d -b crash > shots/crash.txt
