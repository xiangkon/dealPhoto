# Photo Processor (PP) - Specification Document

## 1. Project Overview

- **Project Name**: Photo Processor
- **Package Name**: com.pp.photoprocessor
- **Core Functionality**: A professional Android image editing app featuring border addition with logo/text overlay, RGB histogram display, and screen color picking with magnifier.

## 2. Technology Stack & Choices

### Framework & Language
- **Language**: Kotlin 1.9.22
- **UI Framework**: Jetpack Compose (BOM 2024.02.00)
- **Min SDK**: 29 (Android 10)
- **Target SDK**: 34

### Key Libraries
- **Image Loading**: Coil 2.5.0 (Compose integration)
- **EXIF Reading**: AndroidX ExifInterface 1.3.7
- **Screen Capture**: MediaProjection + ImageReader
- **Persistence**: DataStore Preferences (for logo library)
- **DI**: Manual dependency injection (simple app scope)

### Architecture
- **Pattern**: MVVM with Clean Architecture
- **State Management**: Compose State + ViewModel + StateFlow
- **Navigation**: Single Activity with Compose Navigation

## 3. Feature List

### Module 1: Home Screen
- Three feature entry cards: Add Border, View Histogram, Color Sampling
- Dark professional photography theme

### Module 2: Border Addition
- Single/batch image import (max 20 images)
- Dual slider controls for border size (left/right/top vs bottom)
- Border range: 0.01-0.3 of image's shortest edge
- Logo library management (add/delete, PNG with alpha support)
- Logo size slider and position (left/center/right on bottom border)
- EXIF auto-read + manual edit for拍摄参数
- Font size slider, fixed monospace black text
- Save options: overwrite or save as new file with `_PP` suffix

### Module 3: RGB Histogram
- Grid background histogram display
- Tab switch: RGB overlay mode vs R/G/B single channel modes
- Auto-display on image import

### Module 4: Screen Color Picker
- Floating window with draggable icon
- MediaProjection permission with disclaimer text
- Real-time CIE LAB color display (1 decimal)
- Black semi-transparent floating info box
- Rectangle magnifier with white border and crosshair
- Default 5x magnification, adjustable
- 120dp-150dp magnifier window, follows finger with offset

## 4. UI/UX Design Direction

- **Visual Style**: Professional dark photography theme, minimalist
- **Color Scheme**:
  - Background: Dark gray (#121212)
  - Surface: Slightly lighter gray (#1E1E1E)
  - Primary accent: Subtle blue (#4A9EFF)
  - Text: White (#FFFFFF) and light gray (#B3B3B3)
- **Layout**: Bottom navigation or card-based home, full-screen editors
- **Typography**: Monospace for technical info (EXIF data), Sans-serif for UI