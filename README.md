<div align="center">

# PS4 Transfer Pro

**Android companion for managing files and transfers between your phone and PlayStation 4.**

[Download APK](https://github.com/AbodyAlz12/PS4-Transfer-Pro/raw/refs/heads/main/releases/PS4-Transfer-Pro.apk) · [Browse source](https://github.com/AbodyAlz12/PS4-Transfer-Pro/tree/main) · [Report a bug](https://github.com/AbodyAlz12/PS4-Transfer-Pro/issues)

</div>

---

## Overview

PS4 Transfer Pro is an Android application focused on file management and file transfer workflows involving an Android phone and a PS4 console.

The repository contains the Android Studio project, automated build workflows, and the downloadable APK in the `releases/` directory.

## Download

### Latest APK

**[Download PS4-Transfer-Pro.apk](https://github.com/AbodyAlz12/PS4-Transfer-Pro/raw/refs/heads/main/releases/PS4-Transfer-Pro.apk)**

You can also browse the [releases folder](https://github.com/AbodyAlz12/PS4-Transfer-Pro/tree/main/releases) in this repository.

> Android may ask you to allow installation from your browser or file manager. Only install APK files you trust. Check the file and its source before installing.

## Features

- Browse and manage files stored on the Android device.
- Work with PS4-related file transfer workflows.
- Browse a built-in catalog of 150 applications and tools.
- Download supported files and applications.
- Monitor transfer progress and transfer speed.
- Receive progress notifications for supported background operations.
- Keep downloaded files organized in the device's Downloads folder.

*Feature availability depends on the connected device, Android version, permissions, and the specific transfer workflow.*

## Compatibility

| Item | Value |
| --- | --- |
| Platform | Android |
| Minimum Android SDK | 26 (Android 8.0) |
| Target SDK | 35 |
| Application ID | `com.abody.ps4transfer` |
| Version name | `1.0` |
| Build system | Gradle |
| Language | Kotlin |

## Installation

1. Download the APK using the link above.
2. Open the downloaded `PS4-Transfer-Pro.apk` file.
3. If Android asks, allow your browser or file manager to install unknown apps.
4. Follow the Android installer instructions.

## Build from source

### Requirements

- Android Studio or a compatible Android SDK setup.
- JDK 17.
- Android SDK Platform 35.
- Gradle 8.7 (the CI workflow configures this automatically).

### Build

From the repository root, run:

```bash
gradle assembleDebug
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Automated builds

GitHub Actions builds the Android debug APK when changes are pushed to `main`. The build workflow uploads an artifact named `PS4-Transfer-Pro-APK`.

A separate publishing workflow copies the selected successful build into `releases/PS4-Transfer-Pro.apk`, making it easy to find directly in the repository.

- [Build workflow](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions/workflows/build.yml)
- [APK publishing workflow](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions/workflows/publish-apk-to-repository.yml)
- [All workflow runs](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions)

## Repository layout

```
PS4-Transfer-Pro/
├── .github/
│   └── workflows/
│       ├── build.yml
│       └── publish-apk-to-repository.yml
├── app/
│   └── src/
├── releases/
│   └── PS4-Transfer-Pro.apk
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Contributing

Bug reports and practical improvement suggestions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening an issue or pull request.

## Security

Please do not publish passwords, private keys, tokens, or personal information in issues. For security-sensitive reports, see [SECURITY.md](SECURITY.md).

## Disclaimer

PlayStation and PS4 are trademarks of Sony Interactive Entertainment. This is an independent project and is not affiliated with, endorsed by, or sponsored by Sony Interactive Entertainment. All product names and trademarks belong to their respective owners.

---

## العربية

**PS4 Transfer Pro** تطبيق أندرويد يساعد في إدارة الملفات وتنفيذ مهام نقل الملفات المرتبطة بالهاتف وجهاز PS4.

- [تحميل أحدث ملف APK مباشرة](https://github.com/AbodyAlz12/PS4-Transfer-Pro/raw/refs/heads/main/releases/PS4-Transfer-Pro.apk)
- [عرض ملفات المشروع](https://github.com/AbodyAlz12/PS4-Transfer-Pro)
- [الإبلاغ عن مشكلة](https://github.com/AbodyAlz12/PS4-Transfer-Pro/issues)

الحد الأدنى للتشغيل هو Android 8.0. بعد تنزيل الملف، افتحه واتبع تعليمات التثبيت التي يعرضها أندرويد.

**ملاحظة:** المشروع مستقل وغير تابع لشركة Sony.
