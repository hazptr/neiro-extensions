# neiro-extensions

Extensions for [Neiro](https://github.com/hazptr/neiro), a manga reader that plays background music
provided by a source. It holds four extensions:

- **Webtoons.com Audio** (`eu.kanade.tachiyomi.extension.all.webtoonsaudio`): the Webtoons.com
  extension, plus the background music of sound episodes, each track on the pages it plays over.
  It has its own package and source IDs, so it installs next to keiyoushi's Webtoons.com instead
  of replacing it. In an app without page music, sound episodes read normally, without music.
- **Naver Webtoon Audio** (`eu.kanade.tachiyomi.extension.ko.naveraudio`): the Naver Webtoon source
  from keiyoushi's Naver Comic, plus the background music of the episodes that have one. Those
  episodes are marked with a music note in the chapter list. Challenge and Best Challenge are left out, as their
  episodes have no music. It has its own package and source ID, so it installs next to keiyoushi's
  Naver Comic.
- **Dongman Manhua Audio** (`eu.kanade.tachiyomi.extension.zh.dongmanaudio`): keiyoushi's Dongman
  Manhua (咚漫, dongmanmanhua.cn), plus the background music of the episodes that have one. Those
  episodes are marked with a music note in the chapter list. It has its own package and source ID, so it
  installs next to keiyoushi's Dongman Manhua.
- **Shonen Semanal Audio** (`eu.kanade.tachiyomi.extension.es.shonensemanalaudio`): keiyoushi's El
  Shonen Semanal (mangas.shonensemanal.cc), plus the soundtrack the site's reader plays, each track on
  the pages it plays over. The site's chapter lists don't mark which chapters have music, so chapters
  carry no music note. It has its own package and source ID, so it installs next to keiyoushi's Shonen
  Semanal.

The store and everything in it: [hazptr.github.io/neiro-extensions](https://hazptr.github.io/neiro-extensions/)

## Adding the repo

In Neiro: **Settings → Browse → Extension stores → Add extension store**, and enter

```
https://raw.githubusercontent.com/hazptr/neiro-extensions/repo/index.min.json
```

All four extensions then show up in the extension list.

## Building

The build is keiyoushi's. Extensions compile against the `stub` module: keiyoushi's extensions-lib
plus the preview series and chapter metadata and page music (`Page.musicKey`). Sources build
core's models, and core hands the app only the members it has, so the extensions also run on apps
without them.

```
./gradlew :src:all:webtoons:assembleRelease
./gradlew :src:ko:naveraudio:assembleRelease
./gradlew :src:zh:dongmanaudio:assembleRelease
./gradlew :src:es:shonensemanalaudio:assembleRelease
```

Release builds are signed with `signingkey.jks` in the repository root when it exists, using the
`ALIAS`, `KEY_STORE_PASSWORD` and `KEY_PASSWORD` environment variables, and with the debug key
otherwise. CI builds every push to `main` and publishes the repo to the `repo` branch.

## Credits

Based on [keiyoushi/extensions-source](https://github.com/keiyoushi/extensions-source) at
[`ff521c17bb3e503c01e658e8fac00b60a95829f3`](https://github.com/keiyoushi/extensions-source/tree/ff521c17bb3e503c01e658e8fac00b60a95829f3),
trimmed to what the four extensions need. Licensed under the Apache License 2.0, see [LICENSE](LICENSE).
