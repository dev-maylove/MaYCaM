[app]
title = MP Cam
package.name = mpcam
package.domain = com.mport
source.dir = .
source.include_exts = py,kv,png,jpg,atlas,txt
version = 0.1.0
requirements = python3,kivy==2.3.0,plyer
orientation = portrait
fullscreen = 0

# Android settings
android.api = 35
android.minapi = 23
android.ndk = 27c
android.permissions = CAMERA,RECORD_AUDIO,READ_MEDIA_IMAGES,READ_MEDIA_VIDEO
android.accept_sdk_license = True
android.archs = arm64-v8a, armeabi-v7a
android.allow_backup = False

# Camera and audio access are requested by the camera provider at runtime.
p4a.bootstrap = sdl2

[buildozer]
log_level = 2
warn_on_root = 1
