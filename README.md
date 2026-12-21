# cheji-apps — 安卓 4.2.2 车机双 App

给 18 款吉利远景（Android 4.2.2 / API 17）用的两个自写 App，push 到 main 即由 GitHub Actions 编译：

| App | 包名 | 作用 |
|---|---|---|
| **cheji-music.apk** | com.cheji.music | 连 NAS 上的 **musicgo**（go-music-dl，默认 `http://192.168.9.2:58033`），列出本地曲库、流式播放（`/music/local_music?format=json` + `/music/download?...&stream=1`） |
| **cheji-emby.apk** | com.cheji.emby | 连 Emby（默认 `http://192.168.9.2:8096`），列媒体库 → 选片 → 播放；H264/MP4 直连，其余走 Emby 转码 HLS 720p（`MaxWidth=1280&MaxHeight=720&VideoBitrate=3000000`，`PlaySessionId` 必带） |

下载（Releases → latest）：

- https://github.com/769784911/cheji-apps/releases/download/latest/cheji-music.apk
- https://github.com/769784911/cheji-apps/releases/download/latest/cheji-emby.apk

## 装到车机

APK 拷 FAT32 U 盘 → 车机文件管理点安装 → 提示未知来源：设置 → 安全 → 勾「未知来源」。
两个 App 右上角都有「设置」，首次装上确认服务器地址：音乐默认 musicgo 的 58033，Emby 默认 8096 + API Key。

## 改代码

```
music/src/main/java/com/cheji/music/MainActivity.java   ← 音乐
emby/src/main/java/com/cheji/emby/{MainActivity,ListActivity,PlayerActivity}.java ← Emby
music/build.gradle / emby/build.gradle                  ← versionCode 改版本号（覆盖安装必须 +1）
```

push 后 2~3 分钟 Actions 自动出包；直链有 CDN 缓存时用 Actions Artifacts（`cheji-apps-apk`）。

## 编译环境（已验证）

JDK 17 · Gradle 7.6.4 · AGP 7.4.2 · compileSdk 33 / buildTools 33.0.2 · minSdk 17 / targetSdk 19 · 纯 Java 无 AndroidX · 仅 v1 签名（keystore.p12，alias `cheji`，密码 `android`）。

## 说明

- Emby 播放依赖 NAS 的 Emby 转码（4 核 CPU，软件转码 4K HEVC 较吃力，能直连的 H264 会直连）
- 音乐源是 musicgo 的本地曲库（NAS 上 `/vol1/1000/docker/musicgo/data/downloads`）
