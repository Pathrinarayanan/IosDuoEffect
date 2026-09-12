# DuoMotion

Device-motion driven UI effects for Android. Tilt the phone, and the interface responds
like a physical object rather than a picture being animated.

Two families of effect, one motion pipeline:

- **`Modifier.duoFold()`** — the folding-glass effect. Your UI stays on a fixed plane in
  space while the screen swings open around a hinge edge, going soft and shadowed where the
  glass has pulled away from it.
- **`DuoEffect` / `DuoScene`** — parallax and depth. Layers separate with real perspective
  as the device moves, with an optional specular highlight that tracks the light.

Compose-first, with a View/XML surface alongside it. Kotlin, no third-party dependencies.

---

## Install

Add JitPack to your repositories:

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

Then the module you need:

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.github.Pathrinarayanan.duomotion:duomotion-compose:0.1.0")
}
```

| Artifact | Contents |
|---|---|
| `duomotion-compose` | Compose API. Pulls in `duomotion-core`. Start here. |
| `duomotion-view` | `DuoLayout` and the View/XML API. Pulls in `duomotion-core`. |
| `duomotion-core` | Sensors, filtering, effect model. No UI toolkit dependency. |

`minSdk` 24. The fold effect needs API 33 for programmable shaders and is a no-op below
that; everything else works throughout.

---

## The fold

```kotlin
Box(modifier = Modifier.duoFold()) {
    HomeScreen()
}
```

That is the whole integration. Sensors start when the content becomes visible and stop when
it does not.

Everything inside must be Compose-drawn — `Text`, `Image`, `Canvas` and so on — because the
subtree is rasterised into a layer and handed to the shader as a texture. An `AndroidView`
or a video surface will not be captured.

### How it works

The interface lies on a **fixed plane** in world space. Your eye is stationary on that
plane's normal, `eyeDistanceMillimetres` back from it. The screen is a sheet of frosted
glass hinged along one edge; tilting swings it open, pivoting about the hinge while the
hinge itself stays in the plane.

Every pixel is traced from your eye, through the glass, onto that plane, and sampled there.
Where the glass has lifted away, the sample is scattered over a disk proportional to the gap
and dimmed in proportion to how much it scattered.

The result is that the content does not move with the device. The glass moves over it.

```kotlin
Modifier.duoFold(
    config = DuoConfig(
        fold = DuoFoldConfig(
            eyeDistanceMillimetres = 450f,  // larger flattens the perspective
            blurSpread = 0.12f,             // blur gained per px of glass/plane gap
            darkening = 0.015f,             // light lost per px of blur radius
            maxBlurRadiusPx = 24f,          // keeps the sample density honest at wide angles
            maxDarken = 0.55f,              // a wide fold never crushes to black
            maxTiltDegrees = 45f,
            hinge = DuoFoldHinge.Vertical,  // or Horizontal
            voidColorRgb = 0x000000,        // what shows beyond the folded edge
        ),
    ),
)
```

Two of these matter more than the rest:

**`voidColorRgb`** is what shows where the ray misses the interface entirely. Black suits a
dark UI; on a light one it reads as a hole punched in the screen, so set it near your
background colour.

**`maxBlurRadiusPx`** exists because the sample count per pixel is fixed. An uncapped radius
spreads the same taps ever more thinly and the image dissolves into sampling noise instead
of looking frosted.

To drive the angle yourself — a slider, a scripted opening animation, an emulator with no
rotation sensor — pass it in:

```kotlin
Modifier.duoFold(tiltDegrees = openingProgress * 45f)
```

Check `isDuoFoldSupported` if you want to offer something else below API 33.

---

## Parallax and depth

Wrap anything:

```kotlin
DuoEffect {
    ProductPage()
}
```

Or apply it to a single component:

```kotlin
Image(
    painter = painterResource(R.drawable.hero),
    contentDescription = null,
    modifier = Modifier.duoEffect(),
)
```

For layers that should move in relation to each other, use a scene. Higher depth means a
stronger response, and every layer shares one sensor subscription and one spring, so they
stay in lockstep:

```kotlin
DuoScene {
    DuoLayer(depth = 0f, bleed = true) { Background() }
    DuoLayer(depth = 3f) { ProductImage() }
    DuoLayer(depth = 6f) { Highlight() }
}
```

`bleed` scales a layer up just enough that parallax cannot drag its edges into view. Turn it
on for full-bleed backgrounds — without it, the background visibly detaches from the screen
edge at full tilt, which is the most common way a parallax effect gives itself away.

### Depth models

`DepthModel.Camera` (the default) places layers at `z = (depth - focalDepth) * zSpacing` and
projects them through a real pinhole camera. Because the projection is physically correct,
layers behind the focal plane counter-move rather than merely lagging, which is what reads
as genuine depth instead of things sliding at different speeds.

`DepthModel.Multiplier` takes strength straight from a curve — the UIKit-equivalent model,
where every layer moves the same way by different amounts. Choose it for literal parity with
iOS, or when you want to place the values by hand:

```kotlin
DuoDepthConfig(
    DuoDepthCurve.Table(
        depths = floatArrayOf(0f, 1f, 3f, 6f),
        strengths = floatArrayOf(0.2f, 0.5f, 1f, 1.8f),
    ),
)
```

### Specular highlight

```kotlin
Box(modifier = Modifier.duoEffect().duoShine(shape = CardShape))
```

Drawn with gradients rather than shaders, so it works on every supported API level. Styles:
`Specular`, `Sheen`, `Holographic`.

---

## Configuration

`DuoConfig` is exhaustive, and every field has a default tuned on real hardware. Most callers
never go past `intensity`:

```kotlin
DuoEffect(intensity = 0.7f) { HomeScreen() }
```

Presets: `DuoConfig.Default`, `.Subtle`, `.Pronounced`, `.Card`.

Set a house style once for a subtree, or your whole app:

```kotlin
CompositionLocalProvider(LocalDuoConfig provides myConfig) {
    App()
}
```

The groups underneath, when you need to reach one exact knob:

| Group | What it covers |
|---|---|
| `sensor` | source, sampling rate, tilt range, response curve, dead band, orientation, neutral-pose policy, gyro prediction |
| `smoothing` | 1€ filter, spring response and damping, idle pausing |
| `transform` | which channels are driven and how far each travels, camera distance, edge bleed |
| `depth` | projection model and reference depth |
| `shine` / `glass` / `fold` | per-effect appearance |
| `accessibility` | system reduced-motion behaviour |

### Custom effects

The built-in channels cover the common cases. For anything else, `DuoMotionEffect` maps a
viewer offset onto transform values — the same shape as UIKit's `UIMotionEffect`:

```kotlin
val spin = DuoMotionEffect { offset, out ->
    out.apply(DuoProperty.RotationZ, offset.x * 12f)
}

DuoEffect(effects = listOf(spin)) { Content() }
```

`DuoInterpolatingEffect` and `DuoEffectGroup` mirror `UIInterpolatingMotionEffect` and
`UIMotionEffectGroup` if you prefer to express things that way.

---

## How the motion is produced

```
sensor thread                    frame callback
─────────────                    ──────────────
rotation vector
  → quaternion
  → relative to neutral  ──────► gyro prediction
     (no allocation)               → 1€ filter → critically damped spring
                                   → tilt angle + normalized offset
                                   → graphicsLayer  (draw phase only)
```

A few decisions that are load-bearing:

**Tilt comes from the rotated screen normal, never from Euler angles.** A pitch/roll
decomposition hits gimbal lock at ±90°, which is exactly how people hold a phone.

**Sensor rate is decoupled from frame rate.** Sensors deliver at their own irregular rate
and displays refresh at theirs. The sensor thread only stores the latest sample; all
filtering is integrated once per frame with the real frame delta.

**Motion state is read only inside `graphicsLayer`.** Compose treats a change as a
draw-phase invalidation, so moving the device repaints without recomposing or re-measuring.

**The spring is integrated in closed form**, so it stays exact and stable at any timestep —
an explicit integrator blows up on a dropped frame, which is precisely when you would notice.

**Neutral drifts only while the device is nearly still.** Without that gate, a slow
deliberate tilt gets absorbed as if it were drift and the effect fades out mid-gesture.

---

## Sensors and fallback

`DuoMotionSource.Auto` walks a preference list and settles on the best sensor the hardware
actually reports:

`GAME_ROTATION_VECTOR` → `ROTATION_VECTOR` → `GEOMAGNETIC_ROTATION_VECTOR` →
accelerometer + gyroscope → accelerometer → none.

The game rotation vector is preferred because it leaves the magnetometer out, so nothing
wobbles near a speaker, a car dashboard, or a magnetic case.

**A device with no usable sensor renders your content completely untouched.** DuoMotion
never crashes or changes layout because it could not read motion.

---

## Performance

- One sensor registration per process, reference counted across every effect on screen.
- No allocation on the sensor path or in per-frame transform resolution.
- Sensor callbacks run on a dedicated background thread, never the main looper.
- The frame loop stops entirely once motion settles and resumes on the next real movement.
- Sensors are released whenever the UI is not visible.

---

## Accessibility

DuoMotion honours the system animation setting. Android has no direct equivalent of iOS's
Reduce Motion, so it reads the animator duration scale that the "Remove animations"
accessibility toggle sets to zero, and it updates live when the user changes it.

```kotlin
DuoConfig(
    accessibility = DuoAccessibilityConfig(
        respectSystemReduceMotion = true,
        reducedIntensity = 0f,   // or a small value to keep a hint of depth
    ),
)
```

`DuoConfig(enabled = false)` disables everything and renders the content untouched.

---

## Demo

The `:app` module has six screens: the fold over a light-theme music player, the fold over a
dark one, a layered parallax scene, a tilt-reactive card, the plain `DuoEffect { }` wrapper,
and a live tuner with a control for every parameter plus a readout of what the pipeline is
producing.

```
./gradlew :app:installDebug
```

Each fold screen can be driven from the sensor, from a slider, or from an automatic sweep,
so it demonstrates itself on an emulator with no rotation sensor.

To use your own cover image in the music player, drop a file at
`app/src/main/res/drawable/album_cover.jpg` (or `.png` / `.webp`). It is picked up
automatically; without one, the demo draws its cover art procedurally.

---

## Credit

The folding-glass model — fixed interface plane, stationary eye, glass hinged on one edge,
per-pixel ray cast with gap-proportional scatter — follows the approach in
[atomicx7/duo-animation](https://github.com/Atomicx7/duo-animation), which ports it from the
original Metal shader.

## License

Apache 2.0.
