# PhotoClean · 极简暗房相册整理

中文：OLED 极简暗房风格的本地相册整理工具（含原生 Android 客户端与 macOS / Windows 桌面版）。提供 3D 年鉴翻页书、大视频与相似连拍诊断、焦点大图清理流、离线上百城拍摄地解析与年度战报导出。Android 端零网络权限，安全调用系统回收站删除。

English: A local-first OLED darkroom photo & video organizer for Android and macOS/Windows. Features 3D yearbook flipbooks, large-video & similar-burst diagnostics, a focus-first swipe cleanup feed, offline 260+ city EXIF/GPS geocoding, and annual share-card export. Zero `INTERNET` permission on Android.

![PhotoClean 预览](./assets/screenshot.png)

## 在线预览与下载 / Live Page & Android APK

- [Cloudflare Page](https://photoclean.xiaosang.cc/)
- [Android APK v1.2.0 Download](https://github.com/holynova/photoclean/releases/download/v1.2.0/PhotoClean-v1.2.0-release.apk)
- [GitHub Repo](https://github.com/holynova/photoclean)

<img src="./assets/qr.png" width="180" alt="扫码访问 PhotoClean 下载与预览页">

## 本地运行 / Run locally

```bash
pnpm run install:all
pnpm run dev
```

## 发布 / Deploy

```bash
pnpm run deploy
```

Cloudflare Pages · Custom Domain: `photoclean.xiaosang.cc`

源码与部署配置均在同一主分支 `main` 维护，在本地手动发布，不创建 Cloudflare 专用分支或 GitHub Action。
