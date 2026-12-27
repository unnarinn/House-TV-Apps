# House TV Apps

An app for Google TV and Android TV that lets a remote on your phone list the apps on the TV and open any of them. Without it, a remote
cannot see which apps such a TV has, and can only open those that take a link.

It is made for [House TV Remote](https://github.com/unnarinn/House-TV-Remote), and your own remote can use it too. There is nothing to set
up on the TV, and it only runs for a moment, when a remote asks. With House TV Remote, an NVIDIA Shield does not need it.

No ads. For Android 8 and newer. [Privacy policy](PRIVACY.md).

## Use it from your own remote

Remotes talk to these TVs over the Android TV remote protocol (port 6466), and have to be paired with the TV before they can send
anything. House TV Apps understands two links, sent over that connection.

### Send a link

Send it in field 90 of the remote message, `remote_app_link_launch_request` in some libraries, with only field 1 in it: the link. This
needs feature 512 among the features that your remote and the TV agree on when they connect.

Leave out field 2, the package, and field 3, which allows the Play Store. With both of them every link goes through the Play Store, even
when House TV Apps is installed. That is slower, and on a TV without an account the store stays on the screen. With field 2 alone nothing
happens.

If House TV Apps is not installed, the TV shows nothing and answers with an error that contains your link (field 3 of the TV's message).
Older versions of the TV's remote service then also close the connection. To offer the installation, open the app's page in the TV's Play
Store with these fields:

| Field | Value |
|---|---|
| 1 | `https://play.google.com/store/apps/details?id=app.houseremote.tvapps` |
| 2 | `com.android.vending` |

House TV Apps ignores links that it does not know, and unknown parts of links that it does.

### Open an app

```
housetvapps://open/<package name>
```

This opens any app in the list. If the app is not on the TV, a short message there says so.

### List the apps

```
housetvapps://list?port=<port>&key=<key>
```

| Parameter | Value |
|---|---|
| `port` | a TCP port on the TV, where you pick up the list. Choose one at random from 61000 to 65535, which Android leaves free |
| `key` | 32 random bytes in base64url without padding. Make a new key for each link |

House TV Apps opens that port, sends the list to the first client that connects, and closes it. Keep trying to connect: it takes from a
tenth of a second to a few seconds. Send nothing, and read until the connection closes.

After 10 seconds the port closes in any case. If you have no answer by then, ask again with another port and key. The port may have been
taken, or somebody else on the network was first. Without the key they cannot read the answer.

| Bytes in the answer | What |
|---|---|
| the first 12 | nonce |
| the rest | the list, encrypted with AES-256-GCM, with your key, that nonce and no associated data. The last 16 bytes are the tag |

Discard an answer that does not decrypt. The list is a protobuf message, [app_list.proto](src/main/proto/app_list.proto):

```proto
syntax = "proto3";
package app.houseremote.tvapps;

message AppList {
  repeated ListedApp apps = 1;  // the ones on the TV's home screen
}

message ListedApp {
  string id = 1;  // its package name
  string name = 2;  // in the language of the TV
  bytes icon = 3;  // a square WebP picture of at most 192 x 192. Empty when the app has none
}
```

The apps are in no particular order, and House TV Apps itself is left out. Later versions may add fields to these messages.

Asking for the list pauses the app on the screen for a moment, and some then have to load their stream again. So keep the list, and do
not ask for a new one while an app from it is on the screen. To a remote with feature 4, the TV names that app in
`remote_ime_key_inject`, field 20 of its message.

### Test vector

For `housetvapps://list?port=61001&key=yMnKy8zNzs_Q0dLT1NXW19jZ2tvc3d7f4OHi4-Tl5uc`, this is an answer with two apps, in hex:

```
000102030405060708090a0bd20575f860f429e2b39a57d42b86b5a7b3d367a09fe3b10d64576f6465fd3e001bbbb934e286b893
cbaa71f22b50221a339f48804cb8c407b58f2b4627adbbc98974ed50d275e4738c6b72b66452d3af
```

| `id` | `name` | `icon` |
|---|---|---|
| `com.example.films` | `Películas` | `010203` |
| `com.example.news` | `News` | empty |

### Example

This lists the apps of a TV and opens one. The first time, it asks for the code that the TV shows. Save it as `tv_apps.py`, with
`app_list.proto` beside it:

```python
import asyncio
import base64
import os
import random
import sys

from androidtvremote2 import AndroidTVRemote, InvalidAuth
from app_list_pb2 import AppList
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


async def read_all(tv, port):
    while True:
        try:
            reader, writer = await asyncio.open_connection(tv, port)
        except ConnectionRefusedError:  # the port is not open yet
            await asyncio.sleep(0.1)
            continue
        answer = await reader.read()
        writer.close()
        return answer


async def list_apps(remote, tv):
    port = random.randint(61000, 65535)
    key = os.urandom(32)
    text = base64.urlsafe_b64encode(key).decode().rstrip("=")
    remote.send_launch_app_command(f"housetvapps://list?port={port}&key={text}")
    answer = await asyncio.wait_for(read_all(tv, port), 10)
    return AppList.FromString(AESGCM(key).decrypt(answer[:12], answer[12:], None)).apps


async def main(tv, package=None):
    remote = AndroidTVRemote("My remote", "cert.pem", "key.pem", tv)
    await remote.async_generate_cert_if_missing()
    try:
        await remote.async_connect()
    except InvalidAuth:  # not paired yet
        await remote.async_start_pairing()
        await remote.async_finish_pairing(input("Code on the TV: "))
        await remote.async_connect()
    for app in await list_apps(remote, tv):
        print(app.id, app.name, f"{len(app.icon)} bytes of icon")
    if package:
        remote.send_launch_app_command(f"housetvapps://open/{package}")
        await asyncio.sleep(1)
    remote.disconnect()


asyncio.run(main(*sys.argv[1:]))
```

```shell
pip install androidtvremote2 cryptography grpcio-tools
python -m grpc_tools.protoc --proto_path=. --python_out=. app_list.proto
python tv_apps.py <address of the TV> com.google.android.youtube.tv
```

It ends with a `TimeoutError` when House TV Apps is not on the TV.

## Build it

You need JDK 21 and the Android SDK, with `ANDROID_HOME` pointing at the SDK. This installs it on a TV that `adb` is connected to:

```shell
git clone https://github.com/unnarinn/House-TV-Apps.git
cd House-TV-Apps
./gradlew installDebug
```

On Windows, use `.\gradlew.bat installDebug`. `./gradlew check` runs the checks, and `./gradlew ktfmtFormat` formats the code.

## Credits

The name is set in [Instrument Sans](https://github.com/Instrument/instrument-sans), under the
[SIL Open Font License](src/main/assets/ofl.txt). The arrows in the logo are from Google's
[Material Symbols](https://github.com/google/material-design-icons), under the [Apache License 2.0](src/main/assets/apache.txt).

---

Co-authored by Claude. Not made by or connected to Google.
