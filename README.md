# 四时小路 · 小路之声（KomichiPlayer）

[![Ko-fi](https://img.shields.io/badge/Ko--fi-请我喝冰可乐%20%7C%20Buy%20me%20a%20Cold%20Cola-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/arakiw)

[简体中文](README.md) | [English](README.en.md)

小路之声（KomichiPlayer）是一个面向四时小路公开内容生态的非官方原生 Android 粉丝应用，整合音乐播放、公开直播间信息、动态更新、离线媒体入口、多语言界面、桌面小组件、通知，以及受 Shimeji 启发的全局桌宠。

项目使用 Kotlin、Jetpack Compose 与 Media3 编写，主界面不是 WebView 网页封装。

> 本仓库与 Bilibili、相关创作者及外部网站不存在隶属或官方合作关系。重新分发品牌素材前，请先阅读 [NOTICE.md](NOTICE.md)。

## 主要功能

- 原生 Media3 播放器：歌单、收藏、进度拖动、循环、随机播放和系统媒体控制。
- B 站主页、直播间、动态和通知入口。
- 可选的 APP 内 B 站登录；SESSDATA 只保存在 Android 应用私有目录，不会提交到仓库。
- 直播提醒、周期内容同步和离线 JSON 回退。
- 简体中文、繁体中文、英语和日语界面。
- 桌面小组件，以及支持行走、攀爬、悬挂、边缘吸附和拖拽状态的全局桌宠。
- 本地录播和加密彩蛋媒体支持；公开仓库不包含任何视频文件。

## 公开版隐私处理

公开源码从私人开发目录中独立整理，并移除了：

- Windows 绝对路径、手机序列号、下载目录、缓存、构建产物、APK 和本地配置；
- 调试或正式签名文件以及所有服务凭据；
- 真实 SESSDATA、用户设置和手机私有数据；
- 私人视频包，以及原始角色帧图、封面和授权边界不明确的二进制素材。

仓库使用可构建、可再生成的中性占位素材。执行以下命令可以重新生成：

```bash
python tools/generate_placeholder_assets.py
```

私有 KVE 媒体解密密钥不会公开。如果你拥有兼容媒体包，可在仓库外通过 `KVE_KEY_BASE64` 环境变量提供，或者把同名配置写入个人 Gradle 配置 `~/.gradle/gradle.properties`。不要把真实值提交到 Git。

## 构建环境

- JDK 17
- Android SDK 35
- APP 最低支持 Android 7.0 / API 24

在仓库根目录创建不提交到 Git 的 `local.properties`：

```properties
sdk.dir=/你的/Android/Sdk/绝对路径
```

Windows：

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

macOS 或 Linux：

```bash
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug
```

调试 APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

每次向 `main` 推送代码时，GitHub Actions 也会自动测试并生成可下载的 Debug APK Artifact。

## 项目结构

```text
app/src/main/java/live/komichi/player/   Kotlin 应用代码
app/src/main/res/                        Android 资源与公开占位素材
app/src/main/assets/                     离线 JSON 回退数据
app/src/test/                            单元测试
app/src/androidTest/                     设备测试
tools/                                   可复现的公开素材生成器
.github/workflows/                       CI 构建流程
```

## 外部数据来源

APP 可以读取或打开 Bilibili、`komichi.live`、`komichi.cn`、`komichi-vup.com` 以及离线元数据中列出的其他公开页面。内容可用性和服务条款由对应平台决定。

## 参与贡献

欢迎提交 Issue 和 Pull Request。请勿上传登录 Cookie、私人视频、未经授权的角色帧图或正式签名密钥。新增界面文案时，请同步维护四种支持语言。

## 开源许可

源代码和程序生成的占位素材使用 [MIT License](LICENSE)。外部名称、商标、链接内容以及 [NOTICE.md](NOTICE.md) 中说明的其他素材不在 MIT 授权范围内。

## 支持作者

本项目 100% 免费开源。如果它对你有帮助或带来了乐趣，欢迎自愿请我喝一瓶冰可乐：

[![Ko-fi](https://img.shields.io/badge/Ko--fi-请我喝冰可乐%20%7C%20Buy%20me%20a%20Cola-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/arakiw)
