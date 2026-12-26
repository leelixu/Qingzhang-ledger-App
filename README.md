# 轻账（qingzhang-ledger）

## 介绍

轻账是一款原创的 Android 本地记账应用，基于 **Kotlin + Jetpack Compose（Material 3）** 开发，包名 `com.qingzhang.ledger`。

- **当前正式版**：`v0.4.2`（`versionCode 24`），最低支持 Android 7.0（`minSdk 24`）。
- **本地优先**：日常账本数据保存在应用私有目录 `files/ledger.json`，平时记账不上传服务器；无会员、无广告。
- **桌面卡片与人情往来**：支持 2×2「轻账 · 快捷记一笔」桌面小组件，以及设置页内的「人情簿」。
- **在线更新**：内置从本仓库 GitHub Releases 检查并安装新版本的能力，仅在用户手动操作时访问 GitHub（Manifest 仅声明 `INTERNET` 与 `REQUEST_INSTALL_PACKAGES` 两个普通权限）。
- **下载正式版 APK**：前往 [Releases](https://github.com/leelixu/Qingzhang-ledger-App/releases) 页面下载附件 `qingzhang-v0.4.2-release.apk`（正式版 APK 以 Release 附件形式发布，不放进源码目录）。

## 功能简要描述

- **记账（记一笔）**：支持支出 / 收入类型切换、金额四则算式（输入 `+`、`-` 等运算符时「完成」变为「等于」，算出结果后恢复「完成」再保存入账）；日期与时间分开选择；备注支持按分类隔离的历史内容快速选择与长按删除；分类支持拖拽排序并同步记账界面。
- **概览与流水**：首页固定展示本月收入 / 支出与月度预算进度，流水按日期分组且只显示备注（无备注留空）；首次启动展示虚构示例账本与顶部提示条，确认后即可一键删除示例数据、开始真实记账。另有流水搜索、日历视图、分类详情和回收站（恢复或彻底删除已删流水）。
- **账单与资产**：月度账单、年度账单及收支对比图表；「资产管家」按现金 / 储蓄卡 / 虚拟账户 / 负债 / 其他分组管理账户，展示净资产、全部资产、负债及近 6 / 12 个月趋势折线图；附房贷计算器。
- **分类、偏好与外观配色**：分类管理、分类间流水迁移、每月预算、默认记账类型与隐藏总金额开关；内置 5 套配色（经典蓝紫、暖夜护眼、森绿护眼、雾灰低饱和、素纸浅色），「设置 → 外观配色」默认收起、点击「当前：xxxx」展开，切换后全局立即生效并保存。
- **人情簿**：位于设置页独立功能栏，记录「我送出的（支出）」与「收到的（收入）」人情往来，支持按亲友查询具体往来明细、新增与删除记录。
- **2×2 桌面小组件**：「轻账 · 快捷记一笔」卡片，可在桌面直接选分类、输入金额与算式快速记账，保存后与主应用账本同步。
- **数据管理**：导出 JSON 备份文件、从 JSON 备份导入恢复、导出 CSV 表格（可用 Excel 打开）、分类间数据迁移与回收站恢复。
- **在线更新与账本保护**：只识别公开仓库最新非 Draft、非 Pre-release 且带 APK 附件的正式 Release（Tag 形如 `vX.Y.Z` 且等于 APK 内 `versionName`）；下载过程支持后台执行与取消，安装前强制校验包名、递增 `versionCode`、Tag 版本一致、SHA-256 及签名证书一致性。每次调起系统安装器前自动把当前账本备份到应用私有目录（保留最近 5 份），覆盖升级后自动重载全部账本数据，仅在账本读取异常时引导从更新前备份恢复。

## 代码结构

工程为单模块 Gradle 项目（`settings.gradle.kts` 中 `rootProject.name = "qingzhang"`，包含 `:app`）：

```text
Qingzhang-ledger-App/                  # 仓库根目录即工程根目录
├── settings.gradle.kts                # Gradle 仓库源与单模块声明（:app）
├── build.gradle.kts                   # 根构建脚本
├── gradle.properties                  # JVM 参数与 AndroidX 配置
├── gradlew / gradlew.bat               # Gradle Wrapper 启动脚本
├── gradle/wrapper/                    # Gradle Wrapper 8.7 配置与 jar
├── .gitignore                         # 忽略构建缓存、local.properties、签名密钥、APK 与账本导出
└── app/
    ├── build.gradle.kts               # App 构建配置：SDK 版本、签名、R8、Compose 依赖
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml    # 入口 Activity、小组件 Receiver、FileProvider 与权限
        │   ├── java/com/qingzhang/ledger/
        │   │   ├── QingZhangApp.kt              # Application 入口与全局初始化
        │   │   ├── MainActivity.kt              # 主界面 Activity（Compose 宿主）
        │   │   ├── QuickRecordActivity.kt       # 桌面小组件跳转的轻量记账页
        │   │   ├── AppViewModel.kt              # 全局账本与界面状态 ViewModel
        │   │   ├── data/                        # Models.kt 数据模型、LedgerStore.kt 本地读写/导入导出、SeedData.kt 示例账本
        │   │   ├── ui/                          # 各业务页面与主题组件（Theme.kt、OverviewScreen.kt、EditorScreen.kt、BillsScreen.kt、BillScreen.kt、BillMonthScreen.kt、AccountsScreen.kt、GiftBookScreen.kt、SettingsScreen.kt、CategoriesScreen.kt、DetailScreen.kt、SearchScreen.kt、CalendarScreen.kt、TrashScreen.kt、MigrateScreen.kt、OnlineUpdateScreen.kt 等）
        │   │   ├── update/                      # 在线更新：GitHubUpdateClient、UpdateCenter、UpdateBackupManager、UpdateModels
        │   │   └── widget/                      # QuickRecordWidgetProvider 桌面小组件 Provider
        │   └── res/                             # drawable / layout / values / xml（小组件信息、FileProvider 路径、网络安全配置）
        └── debug/res/xml/                       # debug 构建专用的网络安全配置（仅放行本机回环测试地址）
```

## 构建与安装

### 1. 环境要求

- **JDK 17**（工程 `compileOptions` 与 `jvmTarget` 均为 17）。
- **Android SDK Platform 34** 与 **Build-Tools 34.0.0**，设置 `ANDROID_HOME` 环境变量（或在本地根目录创建 `local.properties` 写入 `sdk.dir`）。
- **Gradle 8.7**：工程已自带 `gradle-wrapper.jar`，使用 `./gradlew`（Windows 下 `gradlew.bat`）即可自动下载并使用对应版本。

### 2. 拉取源码

```bash
git clone https://github.com/leelixu/Qingzhang-ledger-App.git
cd Qingzhang-ledger-App
```

### 3. Debug 构建与安装

无需签名文件，直接执行：

```bash
# Windows
gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`。连接设备后安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 4. Release 正式签名构建

`app/build.gradle.kts` 中 Release 默认开启 R8 代码压缩与资源裁剪（`isMinifyEnabled = true`、`isShrinkResources = true`），仅当根目录存在 `keystore.properties` 时才启用 Release 签名：

1. 准备自己的 PKCS12 / JKS 签名文件（例如放在 `keystore/qingzhang-release.jks`）。
2. 在工程根目录新建 `keystore.properties`（该文件和密钥目录已被 `.gitignore` 忽略，**请勿提交到公开仓库**）：

   ```properties
   storeFile=keystore/qingzhang-release.jks
   storePassword=<你的库密码>
   keyAlias=<你的别名>
   keyPassword=<你的密钥密码>
   ```

3. 执行正式构建：

   ```bash
   # Windows
   gradlew.bat assembleRelease

   # macOS / Linux
   ./gradlew assembleRelease
   ```

4. 产物路径：`app/build/outputs/apk/release/app-release.apk`。
   - 如果没有 `keystore.properties`，`assembleRelease` 同样可以编译，但输出的是**未签名** APK，需自行用 `apksigner` 签名后才能安装。
   - **覆盖安装前提**：新 APK 的签名证书必须与手机上已安装版本一致（App 在线更新也会强制比对证书 SHA-256），否则系统或应用会拒绝覆盖安装。

### 5. 发布新版本供 App 在线更新（可选）

1. 在 `app/build.gradle.kts` 中递增 `versionCode` 并修改 `versionName`（例如 `0.4.3`），按上面步骤构建已签名的 Release APK。
2. 推送到 GitHub 后，在仓库创建正式 Release：
   - Tag 使用 `v0.4.3`（必须与 APK 内 `versionName` 完全一致）；
   - 不要勾选 Draft 或 Pre-release；
   - 将 APK 作为附件上传（建议命名为 `qingzhang-v0.4.3-release.apk`）。
3. App 内的「在线更新」读取 `releases/latest` 接口，即可检测到新版本并完成校验、备份与下载。

## 许可协议

本项目源码采用 **PolyForm Noncommercial License 1.0.0** 授权（协议原文见 [`LICENSE`](LICENSE)）。

- **允许**：查看与下载源码、个人学习/研究/测试/业余项目等非商业用途，非商业目的的修改与二次开发，以及非商业目的的复制与再分发；教育、科研、慈善、环保、政府等非商业机构亦可使用。
- **禁止**：一切商业用途（包括但不限于售卖本软件、用于商业公司盈利业务、嵌入商业产品收费获利等）。如需商业使用，须事先取得作者单独书面授权。
- **再分发义务**：向他人提供本软件或其任何部分的副本时，须一并提供 `LICENSE` 条款副本（或上方协议链接）以及本仓库中的版权声明行。
- 说明：PolyForm Noncommercial 属于“源码公开的非商业许可证”（source-available），因限制商业使用而不属于 OSI 严格定义的开源许可证；中文说明仅供理解参考，法律适用以 `LICENSE` 英文原文为准。

Required Notice: Copyright (c) 2026 leelixu
