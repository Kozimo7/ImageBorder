# Image Resizer

> A modern Android app designed for film photographers to frame and resize 35mm film photos ($3:2$ and $2:3$) for Instagram without cropping or losing a single pixel of quality.

---

## The Problem It Solves

35mm film scans naturally have an aspect ratio of **$3:2$** (landscape) or **$2:3$** (portrait) — commonly scanned at resolutions such as $5,397 \times 3,590$ or $3,584 \times 5,392$ px.

When uploading these directly to Instagram:
- **Vertical $2:3$ photos** get aggressively cropped on the top and bottom because Instagram only supports vertical ratios up to $4:5$ or $3:4$.
- **Horizontal $3:2$ photos** appear small on mobile feeds unless presented in a tall vertical frame.

**Image Resizer** solves this by generating a mathematically exact canvas with symmetrical borders (white, black, or custom), ensuring **100% of the original photo** is displayed in full resolution.

---

## Mathematical Framing Modes

The app dynamically calculates padding for any image resolution so that the original image is never downscaled or clipped:

| Input Aspect & Dimensions | Target Aspect Ratio | Output Canvas Resolution | Border Added |
| :--- | :--- | :--- | :--- |
| **Vertical ($2:3$)**<br>`3,584 × 5,392 px` | **$3:2$ Landscape**<br>*(Wide Film Frame)* | **`8,088 × 5,392 px`** | **$+2,252\text{ px}$** left & right |
| **Horizontal ($3:2$)**<br>`5,397 × 3,590 px` | **$3:4$ IG Portrait**<br>*(Tall Feed Post)* | **`5,397 × 7,196 px`** | **$+1,803\text{ px}$** top & bottom |
| **Vertical ($2:3$)**<br>`3,584 × 5,392 px` | **$3:4$ IG Portrait**<br>*(Subtle Side Borders)* | **`4,044 × 5,392 px`** | **$+230\text{ px}$** left & right |

*Also supports **$4:5$ Portrait** (classic IG feed), **$1:1$ Square**, and **$9:16$ Story / Reel**.*

---

##  Features

- **Seamless Instagram Carousel Split**:
  Turn horizontal $3:2$ film frames into **two seamless $3:4$ portrait slides** with mathematically **0% cropping** and zero white bars. Includes live preview with dashed cut lines, slide-by-slide inspection, and direct multi-slide sharing to Instagram carousels.
- **Full-Resolution Lossless Export**:
  The on-screen preview uses a downsampled bitmap for fluid 60 FPS performance, while the export engine renders the full native image ($40\text{+} \text{MP}$) using `android:largeHeap="true"`.
- **EXIF Orientation Aware**:
  Automatically reads EXIF rotation metadata on film scans so rotated shots are framed right-side up.
- **Batch Processing for Full Rolls**:
  Select 24 or 36 photos at once. Swipe through the interactive carousel to preview adjustments, then tap **"Save All (N)"** to export the entire roll in one click.
- **Direct System Sharing**:
  - **Inbound**: Select photos in Google Photos / Gallery $\rightarrow$ tap **Share** $\rightarrow$ choose **Image Resizer** to import immediately.
  - **Outbound**: Use the in-app **Share** button to post directly to Instagram (Feed, Stories, or DMs) or Lightroom.
- **Customizable Framing**:
  - **Border Colors**: Pure White (`#FFFFFF`, default), Pure Black (`#000000`), Warm Cream (`#F7F5EE`), and Soft Gray (`#E5E5EA`).
  - **Extra Inner Margin**: Adjustable slider ($0\%$ to $15\%$) for a museum mat / gallery border aesthetic.

---

## ️ Tech Stack & Architecture

- **Language**: Kotlin 2.2+
- **UI Toolkit**: Jetpack Compose with Material 3
- **Architecture**: MVVM with Kotlin Coroutines & StateFlow
- **Image Pipeline**: Android `Bitmap` & `Canvas`, `androidx.exifinterface`, and Scoped Storage `MediaStore` API
- **Minimum SDK**: API 26 (Android 8.0 Oreo)
- **Target SDK**: API 36 (Android 15+)

---

##  Project Structure

```text
app/src/main/
├── java/com/example/imageborder/
│   ├── MainActivity.kt               # Lifecycle & incoming share intent handling
│   ├── model/
│   │   ├── AspectRatioPreset.kt      # Presets (3:4, 3:2, 4:5, 1:1, 9:16)
│   │   ├── BorderColorOption.kt      # Color palette options
│   │   ├── FrameCalculator.kt        # Exact aspect ratio & padding math engine
│   │   └── PhotoItem.kt              # Photo model & dimensions metadata
│   ├── ui/
│   │   ├── ImageBorderViewModel.kt   # State management & background export jobs
│   │   ├── MainScreen.kt             # Compose UI (preview canvas, controls, dialogs)
│   │   └── theme/                    # Color schemes & typography
│   └── util/
│       └── ImageUtils.kt             # High-res rendering, EXIF, MediaStore & sharing
└── res/
    ├── drawable/                     # App launcher foreground & assets
    ├── mipmap-*/                     # Multi-density app icons
    └── values/strings.xml            # App name configuration ("Image Resizer")
```

---

##  Building & Installing

### Prerequisites
- JDK 17 or 21
- Android SDK (API 34+)

### Build Debug APK
```bash
./gradlew assembleDebug
```
The compiled APK will be generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Install Directly on a Connected Device
Enable USB Debugging on your Android phone and run:
```bash
./gradlew installDebug
```
