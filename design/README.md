# Design

- `logo.svg` is the app's icon, the same as House TV Remote's. In the app it is `logo.xml` in `src/main/res/drawable`, drawn on 150 x 150
  instead of 100 x 100, because Android cuts off the edges of an icon.
- `banner.svg` is what the TV's home screen shows: the logo without its box, and the name in Instrument Sans at weight 600, as outlines.

After changing the banner, make its two pictures again, from the main folder:

```shell
npx @resvg/resvg-js-cli --fit-width 320 design/banner.svg src/main/res/mipmap-xhdpi/banner.png
npx @resvg/resvg-js-cli --fit-width 640 design/banner.svg src/main/res/mipmap-xxxhdpi/banner.png
```
