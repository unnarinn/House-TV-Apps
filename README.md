# House TV Apps

See all the apps on your Google TV on your phone, and open any of them.

A Google TV does not tell a remote which apps it has. This small app does. Put it on the TV, and
[House TV Remote](https://github.com/unnarinn/House-TV-Remote) on your phone shows them all.

- There is nothing to set up on the TV.
- It can open the TV's picture settings too, which a phone cannot do by itself.
- It only runs for a moment, when the phone asks.
- No ads, no account, and nothing is sent to the internet. [Privacy policy](PRIVACY.md).

It works on Google TV and Android TV, from Android 8. An NVIDIA Shield does not need it.

## For developers

Your own remote can use it too. [How to do that](DEVELOPERS.md), with an example in Python.

## Build it

You need JDK 21 and the Android SDK, with `ANDROID_HOME` pointing at the SDK. This installs it on a TV that `adb` is connected to:

```shell
git clone https://github.com/unnarinn/House-TV-Apps.git
cd House-TV-Apps
./gradlew installDebug
```

On Windows, use `.\gradlew.bat installDebug`.

## Licence

[GPLv3](LICENSE), © 2026 unnarinn. The font and the arrows in the logo keep their own licences:
[Instrument Sans](https://github.com/Instrument/instrument-sans) the [SIL Open Font License](src/main/assets/ofl.txt), and Google's
[Material Symbols](https://github.com/google/material-design-icons) the [Apache License 2.0](src/main/assets/apache.txt).

---

Co-authored by Claude. Not made by or connected to Google.
