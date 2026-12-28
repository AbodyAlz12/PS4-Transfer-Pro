<div align="center">

# PS4 Transfer Pro

### Your Android companion for PS4 file management and transfers

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9%2B-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Platform](https://img.shields.io/badge/Platform-Android-blue)](https://developer.android.com/)
[![Latest Release](https://img.shields.io/github/v/release/AbodyAlz12/PS4-Transfer-Pro?label=latest%20release)](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases/latest)

**Manage files, browse tools, download content, and handle transfer tasks between your Android device and PlayStation 4.**

[⬇️ Download APK](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases/latest) · [All Releases](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases) · [Source Code](https://github.com/AbodyAlz12/PS4-Transfer-Pro) · [Report an Issue](https://github.com/AbodyAlz12/PS4-Transfer-Pro/issues)

</div>

---

## 📱 About the Project

**PS4 Transfer Pro** is an Android application designed to make file management and supported transfer workflows involving a phone and a PlayStation 4 easier to access from one place.

The project includes the Android application source code, automated build workflows, and official GitHub release downloads. The app also provides a built-in catalog of **150 applications and tools**.

## ✨ Main Features

- **File Manager:** Browse files and folders stored on your Android device.
- **PS4 Transfer Workflows:** Access the app's supported file-transfer features for PS4.
- **Application Catalog:** Browse a built-in library containing 150 application and tool entries.
- **Downloads:** Download supported files and application packages.
- **Transfer Monitoring:** View transfer progress, completion status, and speed where supported.
- **Notifications:** Follow supported downloads and transfer operations through Android notifications.
- **Downloads Folder:** Keep downloaded files in the device's Downloads location.
- **Support the Project:** Find the in-app support option.

> Available functions depend on Android permissions, network conditions, the connected console, and the particular operation. A listed catalog entry does not mean every item is tested on every console.

## 📲 Supported Devices & Compatibility

### Android devices

| Requirement | Supported configuration |
| --- | --- |
| Device type | Android smartphones and tablets |
| Minimum Android version | **Android 8.0 (Oreo) / API 26** |
| Target Android SDK | API 35 |
| App package | `com.abody.ps4transfer` |
| App version in current release | `1.0` |
| App language / technology | Kotlin |

Any Android device meeting the minimum Android version may be able to install the app, but actual behavior can vary by manufacturer, Android version, permissions, and hardware.

### PlayStation 4

The application is intended to support workflows involving the **PlayStation 4 family**. The console must be reachable through the network for network-based operations.

| Console family | Project target |
| --- | --- |
| PS4 | Intended target |
| PS4 Slim | Intended target |
| PS4 Pro | **Physically tested – successful** |

**Confirmed real-world test:** PS4 Transfer Pro was tested on a **PS4 Pro running system software 13.52**. Both tested workflows completed successfully:
- Direct file transfer.
- Moving/transferring files within the PS4.

PS4 and PS4 Slim remain intended targets; this test result does not establish that every model, firmware version, network setup, or transfer operation has been tested. No universal firmware compatibility guarantee is made.

## ⬇️ Download & Install

### Latest official release

Get the current version from the GitHub Releases page:

**[Download PS4 Transfer Pro – Latest Release](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases/latest)**

The current published release is **v1.0.0** and includes:

- `PS4-Transfer-Pro.apk`

### Installation steps

1. Open the [Latest Release](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases/latest) page.
2. Download `PS4-Transfer-Pro.apk`.
3. Open the downloaded APK on your Android device.
4. If Android asks, allow installation from that browser or file manager.
5. Continue through the Android installation screen.

Only install APK files from sources you trust. Android may display a warning when installing apps outside Google Play.

## 🧰 Technical Information

| Item | Details |
| --- | --- |
| Project name | PS4 Transfer Pro |
| Application ID | `com.abody.ps4transfer` |
| Current app version | `1.0` |
| Version code | `1` |
| Minimum SDK | `26` |
| Target SDK | `35` |
| Compile SDK | `35` |
| Programming language | Kotlin |
| Build system | Gradle |
| Java compatibility | Java 17 |
| Repository visibility | Public |

## 🏗️ Build from Source

### Requirements

- Android Studio or a compatible Android SDK environment.
- JDK 17.
- Android SDK Platform 35.
- Gradle 8.7 (the automated workflow configures the build environment).

### Build a debug APK

From the repository root:

```bash
gradle assembleDebug
```

The generated APK is located at:

```
app/build/outputs/apk/debug/app-debug.apk
```

**Build note:** The APK currently published in the v1.0.0 release is a **Debug build** generated by GitHub Actions. It is provided for installation and evaluation; it is not represented as a production-signed release build.

## ⚙️ Automated Builds & Publishing

GitHub Actions is used to build the Android project and publish the APK.

- [Build APK workflow](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions/workflows/build.yml)
- [Publish APK into repository](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions/workflows/publish-apk-to-repository.yml)
- [Publish official GitHub Release](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions/workflows/publish-official-release.yml)
- [Workflow history](https://github.com/AbodyAlz12/PS4-Transfer-Pro/actions)

## 📂 Repository Structure

```
PS4-Transfer-Pro/
├── .github/
│   └── workflows/       # Automated build and publishing
├── app/                 # Android application source
├── releases/            # APK available in the repository
├── README.md            # Project homepage and documentation
├── CONTRIBUTING.md      # Contribution guidelines
└── SECURITY.md          # Security reporting guidance
```

## 🛠️ Troubleshooting

- **App will not install:** Confirm the device runs Android 8.0 or newer and that the APK download completed.
- **Files are not visible:** Review the Android file/media permissions granted to the app.
- **Transfer does not start:** Check that the phone and PS4 can communicate over the same reachable network where required.
- **Transfer speed is low:** Network quality, Wi-Fi signal, router performance, and the connected devices can affect speed.

## 🤝 Contributing

Bug reports and practical improvement suggestions are welcome through [GitHub Issues](https://github.com/AbodyAlz12/PS4-Transfer-Pro/issues). Please read [CONTRIBUTING.md](CONTRIBUTING.md) before submitting changes.

## 🔐 Security

Do not post passwords, access tokens, private keys, or personal information in public issues. For security-sensitive reports, follow [SECURITY.md](SECURITY.md).

## 📄 License & Trademarks

No open-source license has been declared for this repository. Unless a license is added by the project owner, do not assume that the source code may be redistributed or reused.

PlayStation and PS4 are trademarks of Sony Interactive Entertainment. **PS4 Transfer Pro is an independent project** and is not affiliated with, endorsed by, or sponsored by Sony Interactive Entertainment.

---

## 🇱🇾 المعلومات باللغة العربية

### نبذة عن التطبيق

**PS4 Transfer Pro** هو تطبيق أندرويد لإدارة الملفات والوصول إلى مهام النقل المدعومة بين الهاتف وجهاز PlayStation 4 من مكان واحد. يحتوي المشروع على كود التطبيق، وملفات البناء الآلي، ونسخة APK المنشورة في قسم Releases.

### أهم المميزات

- تصفح وإدارة ملفات الهاتف.
- الوصول إلى وظائف نقل الملفات المدعومة مع PS4.
- مكتبة تضم **150 تطبيقاً وأداة**.
- تنزيل الملفات وحزم التطبيقات المدعومة.
- متابعة تقدم النقل والسرعة عند توفرها.
- إشعارات لمتابعة عمليات التنزيل والنقل المدعومة.
- حفظ الملفات التي تم تنزيلها داخل مجلد Downloads.
- خيار دعم المشروع.

### الأجهزة المدعومة

- **الهواتف والأجهزة اللوحية:** Android 8.0 أو أحدث.
- **أجهزة PS4 المستهدفة:** PS4 وPS4 Slim وPS4 Pro.

**نتيجة اختبار فعلي مؤكدة:** تم اختبار التطبيق على جهاز **PS4 Pro بإصدار نظام 13.52**، ونجحت العمليتان التاليتان:
- النقل المباشر للملفات.
- نقل الملفات داخل جهاز PS4.

هذا الاختبار يؤكد نجاح هذه العمليات على الجهاز والإصدار المذكورين فقط، ولا يعني اختبار جميع أجهزة PS4 أو جميع إصدارات النظام.

### معلومات التطبيق

| المعلومة | التفاصيل |
| --- | --- |
| اسم التطبيق | PS4 Transfer Pro |
| رقم الإصدار المنشور | 1.0.0 |
| رقم إصدار التطبيق | 1.0 |
| الحد الأدنى لأندرويد | Android 8.0 |
| رقم الحزمة | `com.abody.ps4transfer` |
| لغة البرمجة | Kotlin |

### التحميل والتثبيت

1. افتح صفحة [الإصدارات الرسمية Releases](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases).
2. اختر أحدث إصدار وحمّل ملف `PS4-Transfer-Pro.apk`.
3. افتح الملف من الهاتف واتبع خطوات التثبيت.
4. إذا طلب أندرويد الإذن، اسمح بالتثبيت من التطبيق الذي استخدمته للتنزيل.

<div align="center">

**[⬇️ تحميل التطبيق – أحدث إصدار](https://github.com/AbodyAlz12/PS4-Transfer-Pro/releases/latest)**

صُنع لتسهيل إدارة الملفات والنقل بين الهاتف وPS4.

</div>
