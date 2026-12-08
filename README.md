# Liquid Glass Icons

An Android app that turns every icon on your phone into a liquid glass tile.

The app reads your installed apps, renders each one through a glass shader written
in plain Canvas code, and lets you save the results as 512 x 512 PNGs. There is no
server, no font, no image assets shipped for the icons: every tile is drawn on the
device when you open the app.

![icon](docs/icon-512.png)

Author: [@whoisfadi](https://github.com/whoisfadi)

## What it does

- Shows all launchable apps in a grid, already glassed
- Four looks: **Clear**, **Frosted**, **Tinted**, **Aurora**
- Three shapes: **Squircle**, **Circle**, **Rounded**
- Tap an icon to preview it, then save or share a 512 px PNG
- Export all icons at once to `Pictures/LiquidGlass`
- Paint the aurora backdrop as your wallpaper with one tap
- Your style choice is remembered between launches

## How the glass is drawn

`IconRenderer` does the work in five passes:

1. A soft shadow tinted with the icon's dominant colour
2. A blurred, zoomed copy of the icon for the colour bleed
3. The sharp icon mark floating in the middle
4. Milk gradient, specular highlight, hotspot, bottom lift and an inner edge ring
5. A bright rim on the superellipse outline

Shapes come from a superellipse (|x|^4.2 + |y|^4.2 = 1) sampled into a path, which
is why the corner curve matches modern app icons instead of a plain rounded rect.

## Build

You need JDK 17 and Gradle 8.7 or newer. The Android SDK is downloaded by Gradle.

```
gradle assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. CI builds it on every push and
publishes the APK as a workflow artifact; pushing a `v*` tag attaches it to a
GitHub release.

## Install

Download the APK from the latest release or workflow artifact, then open it on the
phone. Android will ask you to allow installs from that source.

## Layout

```
app/src/main/java/com/whoisfadi/liquidglass/
  MainActivity.java     grid, chips, search, export, wallpaper
  IconAdapter.java      RecyclerView adapter with a render cache
  IconRenderer.java     the glass shader
  AuroraPainter.java    backdrop and wallpaper painter
  AppRepository.java    installed app list
  ExportHelper.java     MediaStore writer and share provider
tools/icon-gen.js       renders the launcher icon PNGs
```

## Notes

- Icon pack support for Nova, Lawnchair and friends needs a signed pack with a
  drawable for every app. This app is a studio: it renders and exports icons, and
  the images are ready to be used with launchers that accept custom icons.
- `minSdk` is 24, `targetSdk` is 34.

## License

MIT, see [LICENSE](LICENSE).
