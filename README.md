# MP Cam — Python Edition

Android camera-app prototype built with Python, Kivy, Plyer and Buildozer.

## Included in this prototype
- Premium dark Kivy interface.
- Photo capture through Android's camera app via Plyer.
- Video capture through Android's camera app via Plyer.
- Gallery launch intent.
- Last captured file status.
- Buildozer configuration.
- GitHub Actions workflow that builds a debug APK artifact.

## Important scope / limitations
This is a Python proof-of-concept, not yet a full manual camera implementation.
Photo and video capture are delegated to Android's camera application/provider.
It does **not** yet implement an embedded live camera preview, in-app shutter/ISO/focus
controls, RAW/DNG, HEIF, 4K selection, bitrate controls, stabilization controls,
or a built-in media browser/editor. Those features need a dedicated Android Camera2
bridge (for example through Pyjnius and a custom Java/Kotlin service) and device testing.

Plyer camera provider behavior can vary by Android version and device. The output file
path and callback behavior should be verified on target hardware.

## Build APK with GitHub Actions
1. Create a GitHub repository named `MP-Cam-Python`.
2. Upload all files from this project to the repository root.
3. Push to `main` or `master`, or manually run the workflow from Actions.
4. Wait for `MP Cam Python Android Build`.
5. Download artifact `MP-Cam-Python-debug`.

The workflow creates a debug APK; no signing key is needed.

## Build locally
Use Linux or WSL with Java 17 and Buildozer installed:
```bash
python -m pip install --upgrade pip
python -m pip install "Cython<3" buildozer
buildozer android debug
```

First build downloads Android SDK/NDK and can take a long time.

## Project layout
```text
.
├── main.py
├── buildozer.spec
├── README.md
└── .github/
    └── workflows/
        └── android-python-build.yml
```


## Workflow checkout fix

The workflow explicitly checks out `refs/heads/main` with full history. This addresses the supplied run log, where `actions/checkout` failed before the build by attempting to fetch a 64-character value as a remote ref (`fatal: couldn't find remote ref ...`). The workflow also updates the GitHub Actions used for checkout, Python setup, and artifact upload.
