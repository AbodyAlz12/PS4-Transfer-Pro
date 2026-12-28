# Contributing

Thank you for your interest in improving PS4 Transfer Pro.

## Before opening an issue

- Search existing issues to avoid duplicates.
- Use a clear, descriptive title.
- Include your Android version and device model when reporting an Android-specific problem.
- Describe the exact steps needed to reproduce the issue.
- Include logs or screenshots only after removing personal information.

## Pull requests

1. Keep changes focused and explain the reason for the change.
2. Avoid unrelated formatting or refactoring.
3. Test the affected workflow where possible.
4. Make sure the project builds with JDK 17 and Android SDK 35.
5. Describe what you changed and how you tested it.

## APK files

Do not commit temporary build outputs or unrelated APK files. The maintained downloadable APK belongs at:

`releases/PS4-Transfer-Pro.apk`

The GitHub Actions workflows are responsible for building and publishing that file.
