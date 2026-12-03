# PhotoClean Android — 原型 A · 极简暗房原生版

基于 **Kotlin + Jetpack Compose** 实现的纯本地离线 Android 原生相册整理与 3D 翻页书应用，像素级还原 **Prototype A（极简暗房原生版 / FlipYear OLED 视觉风格）**。

## 核心特性

- **100% 纯本地离线隐私**：`AndroidManifest.xml` 不申请 `INTERNET` 权限，所有照片读取、64 位 dHash 感知哈希、拉普拉斯清晰度择优与 Room 数据库均留在手机本机。
- **01 年鉴弧形转盘**：纯黑 OLED 空间转盘，惯性阻尼滑动 + 微震动触感反馈，3D 硬壳书封（左侧硬装书脊 + 右侧彩色书脊带 + 白色书页块），支持一键推荐清理。
- **02 3D 月历翻页书**：12 个月独立暗房主题渐变背景，支持横向 3D 翻页手势（`rotationY` 透视 + 翻页音效）、满格月历视图、清空日星标 ⭐、旋转双环「X月已清理」印章，点击单日可进入双指缩放高清灯箱。
- **03 弧形时间轴滑动清理**：按日期沿圆弧排开，右拽触发边缘绯红光晕与垃圾桶图标，支持**硬件加速度计摇一摇撤销**、按日期 / 文件大小 / 智能推荐排序，确认后调用 **Android 11+ 原生 `MediaStore.createTrashRequest()`** 移入系统相册「最近删除」（30 天可恢复）。
- **04 相似连拍并排对比精选**：本地 64 位 dHash + 时间窗自动聚簇连拍，拉普拉斯锐度自动选出最清晰一帧标 `★ 最佳 · 最清晰`，支持大图点击切换保留/删除与底部胶片条并排对比。
- **05 收工盖章分享卡**：金属质感深色分享卡 + 弹跳落下月度印章 + 渐变成就大字 + 5 张扇形保留照片，支持渲染 **1080×1440（3:4 小红书竖图比例）高清 PNG** 保存到相册或调用系统 ShareSheet 一键分享。
- **06 那年今日 · 3D 翻页书 & 自定义主题书**：跨年份对折 3D 重温往年今日，或自由选图装订旅行、宠物专属翻页书。
- **内置精选演示相册**：零风险体验完整 6 大页面与连拍对比流程，也可随时切换到本机真实 `MediaStore` 相册。

## 编译与安装

### 命令行编译 Debug APK

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

编译产物位于：`app/build/outputs/apk/debug/app-debug.apk`

### 安装到安卓手机

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

或直接在 **Android Studio** 中打开 `android/` 目录运行。
