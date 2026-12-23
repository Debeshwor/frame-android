# Frame Android v0.1.0

Unofficial Android-native live wallpaper app inspired by Frame Rust.
This is not a direct conversion of the Windows app: Frame Rust uses Win32
desktop embedding, DX12, WebView2, WASAPI and a Windows libmpv DLL, none of
which run on Android.

## Included in v0.1.0

- Built-in Liquid Aqua animated wallpaper with touch ripple
- Video wallpaper (formats supported by Android MediaPlayer on the phone)
- Image and animated GIF/WebP wallpaper
- Web URL wallpaper
- Single-file HTML wallpaper
- Optional video sound
- 30 FPS default, optional 60 FPS for liquid/web
- Pauses when the wallpaper is not visible

## Not included yet

- Wallpaper Engine `.pkg` scenes / Steam Workshop
- Live2D Cubism models
- Windows `.exe` app wallpapers (not possible on Android)

## Build

Run `./build.sh`. It uses the local JDK 17 and Android SDK 34 in
`~/workspace`, signs with `frame-android.keystore`, and writes
`build/Frame-Android-v0.1.0.apk`.

Package: `app.frameandroid`, min SDK 28, target SDK 34.
