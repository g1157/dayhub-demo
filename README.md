# Mobile Hub Android

`mobile-hub-android` 是一个原生 Android APK 工程，用来把 Readwise、墨墨背单词、手机 Usage Stats、CLIProxyAPI 管理状态聚合到一个 App 中，再通过 OpenAI-compatible 模型生成日报，并把结果发到 Telegram / GitHub。

## 已实现的主链路

- `Settings` 页保存所有关键参数，使用 `EncryptedSharedPreferences` 存储。
- `Today` 页展示最近一次同步的 AI 反思、复习建议、专注度评分和数据摘要。
- `Monitor` 页展示 CLIProxyAPI 状态、Telegram / GitHub 结果和最近日志。
- 后台周期同步通过 `WorkManager` 调度。
- 本地瞬时数据通过 `Room` 保存，并按 `retentionDays` 清理。
- GitHub 同步走 `PUT /repos/{owner}/{repo}/contents/{path}`。
- Telegram 推送走 Bot API `sendMessage`。

## 当前环境限制

这台机器当前 shell 里可见的是：

- `java -version` -> `1.8.0_401`
- `ANDROID_HOME / ANDROID_SDK_ROOT / JAVA_HOME` 为空
- `adb` 在 `D:\platform-tools\adb.exe`

这意味着源码已经可以继续完善，但本机当前不满足现代 Android Gradle 工程的标准构建条件。要真正出 APK，至少需要：

1. JDK 17
2. Android SDK（建议通过 Android Studio 安装）
3. `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`

## 建议的本机准备

1. 安装 Android Studio Koala 或更高版本
2. 安装 Android SDK Platform 35 和 Build-Tools
3. 配置 JDK 17，并设置 `JAVA_HOME`
4. 在项目根执行：

```powershell
cd D:\Users\a1157\Desktop\MY_Document\_Try\mobile-hub-android
.\gradlew.bat assembleDebug
```

## 目录说明

- `app/src/main/java/com/a1157/mobilehub/core/`
  - 配置存储、Room、网络仓库、同步编排、WorkManager
- `app/src/main/java/com/a1157/mobilehub/ui/`
  - Compose 页面与 ViewModel

## 设计边界

- 首版只做 Android，不做 iOS。
- 微信未接入；当前只实现 Telegram。
- `CLIProxyAPI` 监控按现有证据走 `/v0/management/auth-files` 和健康页，不按错误拼写的 `/v0/manegement`。
