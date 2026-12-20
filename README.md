# DuoMotion

[![Android CI](https://github.com/Pathrinarayanan/IosDuoEffect/actions/workflows/android.yml/badge.svg)](https://github.com/Pathrinarayanan/IosDuoEffect/actions/workflows/android.yml)

Folding-glass UI effect for Android Compose. Tilt the phone and the screen opens like frosted glass over a fixed interface.

`minSdk` 24. Fold needs **API 33+** (programmable shaders); below that it is a no-op.

## Install

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.github.Pathrinarayanan.duomotion:duomotion-compose:Tag")
}
```

Replace `Tag` with a git tag (for example `0.1.0`).  
`duomotion-compose` already pulls in `duomotion-core`.

| Artifact | What it is |
|---|---|
| `duomotion-compose` | `Modifier.duoFold()` — start here |
| `duomotion-core` | Sensors + motion pipeline (pulled in automatically) |

## Usage

```kotlin
Box(modifier = Modifier.duoFold()) {
    HomeScreen()
}
```

Custom look:

```kotlin
Box(
    modifier = Modifier.duoFold(
        config = DuoConfig(
            fold = DuoFoldConfig(
                eyeDistanceMillimetres = 480f,
                blurSpread = 0.1f,
                darkening = 0.013f,
                maxBlurRadiusPx = 22f,
                voidColorRgb = 0xE6E4DF, // match your background on light UIs
            ),
        ),
    ),
) {
    HomeScreen()
}
```

Drive the angle yourself (slider, animation, emulator):

```kotlin
Modifier.duoFold(tiltDegrees = opening * 45f)
```

Check support:

```kotlin
if (isDuoFoldSupported) { /* API 33+ */ }
```

Content must be Compose-drawn (`Text`, `Image`, `Canvas`, …). `AndroidView` / video surfaces are not captured.

## Config

`DuoConfig` groups:

| Group | Knobs |
|---|---|
| `fold` | eye distance, blur, darkening, hinge, void color, max tilt |
| `sensor` | source, sampling, tilt range, neutral pose, prediction |
| `smoothing` | 1€ filter, spring, idle pause |
| `accessibility` | respect system “remove animations” |

Defaults are fine for most screens. Start with `fold.voidColorRgb` on light UIs so the gap past the fold does not look like a black hole.

## Demo

`:app` is a music player sample using the fold.

```
./gradlew :app:installDebug
```

Drive modes: **sensor** / **manual** / **auto** (auto works on emulators).

Optional cover: put `app/src/main/res/drawable/album_cover.jpg` (or `.png` / `.webp`).

## Modules

One repo, two published library modules + a demo app that is **not** published:

```
duomotion-core      → JitPack
duomotion-compose   → JitPack
app                 → demo only
```


## License

[MIT](LICENSE) © Pathri Narayanan
