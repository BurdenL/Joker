# Joker盒子（JokerBox）

> **语言 / Language**: **简体中文** | [English](doc/README.en.md) | [繁體中文（台灣）](doc/README.zh-TW.md)

面向测试机与日常调试场景的 Android 多模块工具集。

## 模块概览

本项目采用 **「`app` 主应用 + `core` 公共库 + `feature/*` 11 个独立功能库 + `build-logic` 约定插件」** 架构：所有功能模块高内聚拆分、零重复代码，最终由 `:app` 统一聚合打包为单个全功能 **Joker盒子（JokerBox）** APK（`com.jerryteam.jokerbox`），支持英文（默认）、简体中文（中国大陆）与繁體中文（台灣）三语切换。

```text
Joker/
├── app/           # 唯一主应用入口（主页、设置、关于、统一 FileProvider 与自适应图标）
├── core/          # 公共 UI 导航组件与通用资源
├── feature/       # 11 个独立 Android Library 功能模块
├── build-logic/   # 统一 Gradle 约定插件（SDK 版本与 Compose 公共基线）
└── doc/           # 多语言文档（英文与繁体中文）
```

| 模块 | 类型 / 命名空间 | 说明 |
|---|---|---|
| `:app` | Application (`com.jerryteam.jokerbox`) | **Joker盒子 聚合主应用**：图标同源 Material 3 主题、2 列/单列一键切换、胶囊搜索、分类筛选、最近使用快捷栏、设置与关于页、统一 `FileProvider` 与多语言配置 |
| `:core` | Library (`com.jerryteam.jokerbox.core`) | 公共导航组件（Material 3 矢量返回与菜单按钮） |
| `:feature:displayj` | Library (`com.jerryteam.displayj`) | 设备身份标记工具：文本生成壁纸、常驻通知、开机自恢复与 GAID 获取 |
| `:feature:deviceinfo` | Library (`com.jerryteam.deviceinfo`) | 手机信息查看工具：系统硬件、内存存储电池、网络区域与设备标识，支持多语言与一键复制 |
| `:feature:nettest` | Library (`com.jerryteam.nettest`) | 网络测试工具：网络环境面板、ICMP Ping / TCP / HTTP(S) 探测、DNS 与公网 IP、下载测速，支持多语言 |
| `:feature:appinspector` | Library (`com.jerryteam.appinspector`) | 应用包与签名分析器：已安装应用检索、MD5/SHA-1/SHA-256 签名指纹、权限/导出组件与 APK 分享导出 |
| `:feature:intentlab` | Library (`com.jerryteam.intentlab`) | DeepLink / Intent 调试器：自定义 Action/URI/Extras 拉起、匹配应用查询、`adb` 命令生成与收藏历史 |
| `:feature:screentest` | Library (`com.jerryteam.screentest`) | 屏幕与触控检测工具：全屏纯色坏点检测、多点触控画板、实时 FPS/刷新率监测与安全区/挖孔可视化 |
| `:feature:stresstest` | Library (`com.jerryteam.stresstest`) | 设备稳定性与压测工具：屏幕常亮（含 OLED 防烧屏与定时）、可控内存分配模拟与缓存空间占位清理 |
| `:feature:sensorlab` | Library (`com.jerryteam.sensorlab`) | 传感器与 GNSS 定位面板：全硬件传感器实时波形、指南针与水平仪、GPS/GNSS 卫星状态与 TTFF |
| `:feature:lanbridge` | Library (`com.jerryteam.lanbridge`) | 局域网文字与文件快传：内置轻量 HTTP 服务，电脑浏览器双向剪贴板同步与文件上传/下载（支持 PIN） |
| `:feature:notiflog` | Library (`com.jerryteam.notiflog`) | 通知记录与推送排查器：基于通知监听服务持久记录历史通知，支持搜索、按应用筛选与纯文本/JSON 导出 |
| `:feature:devcodec` | Library (`com.jerryteam.devcodec`) | 离线开发编解码工具箱：Base64/URL、MD5/SHA 哈希、JWT 明文解析、时间戳/UUID 与 JSON 格式化校验 |

---

## 模块详情

### 1. DisplayJ (`:displayj`)

一个用于标记安卓设备身份的小工具。输入一段文本，生成图片并设置为壁纸，同时在通知栏常驻显示，方便在多台测试机/设备 farm 中快速肉眼区分设备。

#### 功能

- **文本转图片壁纸**：输入任意文本，自动居中排版（自动换行、自动缩放字号以适配屏幕），生成的图片按屏幕真实物理分辨率渲染并设置为壁纸，避免因壁纸尺寸大于屏幕（用于桌面多页视差滚动）导致的左右滑动跑位、内容显示不全的问题。
- **常驻通知**：应用文本后，通知栏会常驻显示同一段文本（不可滑动清除），可在锁屏/下拉通知栏时快速识别设备。Android 13+ 首次使用会请求通知权限。
- **开机自动恢复**：重启设备后，`BootCompletedReceiver` 会读取上次保存的文本，自动重新生成壁纸并恢复通知，无需重新打开应用。
- **获取 GAID**：点击「获取GAID」按钮读取设备的 Google 广告标识符（Advertising ID），并拼接到输入框已有文本之后，可作为设备唯一标识的一部分。需要设备安装 Google Play 服务；若用户在系统设置中限制了广告跟踪，读取结果可能为空或全零。

#### 权限

| 权限 | 用途 |
|---|---|
| `SET_WALLPAPER` | 设置生成的图片为壁纸 |
| `POST_NOTIFICATIONS` | Android 13+ 发送常驻通知 |
| `RECEIVE_BOOT_COMPLETED` | 开机后自动恢复壁纸/通知 |
| `com.google.android.gms.permission.AD_ID` | 读取 GAID |

#### 目录结构

```text
feature/displayj/src/main/java/com/jerryteam/displayj/
├── MainActivity.kt              # Compose 界面：文本输入、获取GAID、应用按钮
└── label/
    ├── LabelImageGenerator.kt   # 文本 -> 居中排版位图
    ├── WallpaperApplier.kt      # 设置壁纸（含 visibleCropHint，避免系统二次裁剪）
    ├── LabelNotifier.kt         # 常驻通知的创建与更新
    ├── LabelStore.kt            # SharedPreferences 持久化上次的文本
    ├── LabelApplier.kt          # 串联 生成图片 -> 设壁纸 -> 存文本 -> 发通知
    ├── BootCompletedReceiver.kt # 开机后恢复壁纸与通知
    └── GaidProvider.kt          # 读取 Google 广告标识符（GAID）
```

---

### 2. DeviceInfo (`:deviceinfo`)

一个用于快速查看与导出手机基础信息的小工具，采用 Kotlin + Jetpack Compose（Material 3）实现，无需运行时危险权限弹窗。

#### 功能

- **系统与硬件**：品牌、制造商、型号、设备代号、产品名、硬件与主板、Android 版本与 API 级别、安全补丁日期、构建号、内核版本、CPU 核心数、支持 ABI、SoC 芯片（Android 12+）、屏幕物理/逻辑分辨率、DPI 与密度倍率、屏幕刷新率、开机运行时长、构建指纹。
- **内存、存储与电池**：运行内存（RAM 可用/已用/总计及低内存状态）、内部存储空间（可用/已用/总计）、电池电量、充电状态、供电方式（AC/USB/无线）、电池温度、电压与健康度。
- **网络与区域**：当前活跃网络类型（Wi-Fi / 蜂窝 / 以太网 / VPN / 蓝牙）与外网连通状态、本地 IPv4 / IPv6 地址、运营商、系统语言与地区、当前时区及 UTC 偏移。
- **设备标识**：Android ID、Google 广告标识符（GAID）及限制广告跟踪状态、Google Play 服务安装状态与版本号。
- **便捷交互**：支持关键词实时搜索过滤、点击任意条目一键复制对应值、分组复制、复制全部纯文本报告以及手动刷新。
- **多语言支持**：默认英文（`en`），内置简体中文（中国大陆 `zh-rCN`）与繁體中文（台灣 `zh-rTW`），并配置 `locales_config.xml` 支持 Android 13+ 按应用单独切换语言。

#### 权限

| 权限 | 用途 |
|---|---|
| `ACCESS_NETWORK_STATE` | 读取当前网络连接类型与能力状态（普通权限，无需动态申请） |
| `com.google.android.gms.permission.AD_ID` | Android 13+ 读取 GAID |

#### 目录结构

```text
feature/deviceinfo/src/main/
├── java/com/jerryteam/deviceinfo/
│   ├── MainActivity.kt                          # 应用入口
│   ├── model/
│   │   └── DeviceInfoModels.kt                  # 数据模型、搜索过滤、字节/时长格式化与纯文本导出
│   ├── collector/
│   │   ├── SystemHardwareCollector.kt           # 系统、硬件、CPU、屏幕与开机时长采集
│   │   ├── MemoryStorageBatteryCollector.kt     # 内存、内部存储与电池状态采集
│   │   ├── NetworkLocaleCollector.kt            # 网络、本地 IP、运营商、语言与时区采集
│   │   ├── IdentifierCollector.kt               # Android ID、GAID 与 Play 服务状态采集
│   │   └── DeviceInfoRepository.kt              # 汇总全部采集器并在 IO 线程异步执行
│   └── ui/
│       ├── DeviceInfoScreen.kt                  # Compose 界面：搜索、分组卡片、刷新与一键复制
│       └── theme/                               # Material 3 主题配色与排版
└── res/
    ├── values/strings.xml                       # 默认英文资源
    ├── values-zh-rCN/strings.xml                # 简体中文（中国）资源
    ├── values-zh-rTW/strings.xml                # 繁體中文（台灣）资源
    └── xml/locales_config.xml                   # Android 13+ 按应用语言配置
```

---

### 3. NetTest (`:nettest`)

一个面向移动网络排障与测速的小工具，采用 Kotlin + Jetpack Compose（Material 3）实现，无需运行时危险权限弹窗。

#### 功能

- **网络环境面板**：展示当前网络类型（Wi-Fi / 蜂窝 / 以太网 / VPN / 蓝牙）、外网验证状态、计费网络、VPN 状态、网络接口名、系统上报上下行带宽、本地 IPv4 / IPv6、DNS 服务器、默认网关与 HTTP 代理，支持点击条目一键复制与全部复制。
- **连通性测试**：
  - **ICMP Ping**：支持自定义主机/IP 与发包数（带严格主机校验防命令注入），统计发包/收包/丢包率及 `min / avg / max` 延迟，并展示原始输出与随时停止能力。
  - **TCP 端口探测**：测量目标主机指定端口的 TCP 握手连接耗时与连通状态。
  - **HTTP(S) 请求探测**：展示状态码、首字节耗时（TTFB）、总耗时、重定向后的最终 URL、`Content-Type` 与 `Content-Length`。
- **DNS 与公网出口**：支持域名解析（分离列出 IPv4 A 记录与 IPv6 AAAA 记录及解析耗时），以及多节点回退的公网出口 IP 与响应延迟检测。
- **下载吞吐测速**：流式读取响应体（不写磁盘），内置 Cloudflare 10 MB / 25 MB 快捷预设并支持自定义测速 URL，实时展示当前/平均/峰值速率（`Mbps` 与 `MB/s`）、下载进度、已下载量与耗时，支持随时取消。
- **多语言支持**：默认英文（`en`），内置简体中文（中国大陆 `zh-rCN`）与繁體中文（台灣 `zh-rTW`），并配置 `locales_config.xml` 支持 Android 13+ 按应用单独切换语言。

#### 权限

| 权限 | 用途 |
|---|---|
| `INTERNET` | 执行 Ping、TCP、HTTP(S)、DNS、公网 IP 及下载测速 |
| `ACCESS_NETWORK_STATE` | 读取当前网络类型、接口、DNS、网关、代理及链路能力（普通权限，无需动态申请） |

#### 目录结构

```text
feature/nettest/src/main/
├── java/com/jerryteam/nettest/
│   ├── MainActivity.kt                          # 应用入口
│   ├── engine/
│   │   ├── NetworkEnvironmentCollector.kt       # 当前网络环境、IP、DNS、网关与代理采集
│   │   ├── ConnectivityProber.kt                # ICMP Ping、TCP 端口与 HTTP(S) 探测引擎
│   │   ├── DnsAndPublicIpProber.kt              # DNS 域名解析与公网出口 IP 检测
│   │   ├── DownloadSpeedTester.kt               # 流式下载吞吐测速引擎
│   │   └── NetTestFormatters.kt                 # 主机/URL 校验、速率/延迟格式化与 Ping 解析
│   └── ui/
│       ├── NetTestScreen.kt                     # 四标签页 Compose 界面与一键复制
│       └── theme/                               # Material 3 主题配色与排版
└── res/
    ├── values/strings.xml                       # 默认英文资源
    ├── values-zh-rCN/strings.xml                # 简体中文（中国）资源
    ├── values-zh-rTW/strings.xml                # 繁體中文（台灣）资源
    └── xml/locales_config.xml                   # Android 13+ 按应用语言配置
```

---

### 4. AppInspector (`:appinspector`)

已安装应用包与签名分析工具，支持英文（默认）、简体中文（中国）与繁體中文（台灣）。

- **功能**：按名称/包名检索全部/用户/系统应用；查看版本、SDK、APK 大小与安装路径；一键复制 **MD5 / SHA-1 / SHA-256** 签名证书指纹；查看声明/申请权限与导出组件；快捷打开系统应用详情、启动应用及通过 `FileProvider` 分享导出 APK。
- **权限**：`QUERY_ALL_PACKAGES`（用于枚举设备已安装应用）。

---

### 5. IntentLab (`:intentlab`)

DeepLink 与 Intent 现场调试工具，支持三语本地化。

- **功能**：可视化构造 `Action`（含 `VIEW`/`SEND`/`DIAL`/`SETTINGS`/`APP_DETAILS` 快捷预设）、`Data URI`、`MIME Type`、目标包名/组件类与动态 `Extras`（String/Int/Boolean）；支持查询可响应应用、直接拉起、自动记录历史与收藏夹，以及一键复制等价的 `adb shell am start` 命令。
- **权限**：无运行时危险权限。

---

### 6. ScreenTest (`:screentest`)

零权限屏幕、刷新率与触控验收工具，支持三语本地化。

- **功能**：沉浸式全屏纯色/渐变/彩条坏点与烧屏检测（点击切换、长按/返回退出）；多点触控轨迹与最大触点数检测画板；基于 `Choreographer` 的实时 FPS / 帧耗时 / 卡顿统计与支持显示模式列表；状态栏、导航栏与挖孔屏 `DisplayCutout` 像素/dp 安全区可视化与报告复制。
- **权限**：零权限。

---

### 7. StressTest (`:stresstest`)

零权限设备稳定性与压力测试小工具，支持三语本地化。

- **功能**：屏幕常亮控制（可调亮度、定时自动停止与 OLED 防烧屏漂移暗屏）；OOM 安全的内存分配模拟（`+16/+64/+128 MB`、释放与退出自动回收）；应用私有缓存目录可控大文件占位（`+50/+200/+500 MB`、保留 100 MB 安全余量、一键全清理）。
- **权限**：零权限。

---

### 8. SensorLab (`:sensorlab`)

硬件传感器与 GNSS 定位面板，支持三语本地化。

- **功能**：枚举设备全部硬件传感器并点击展开实时数值与滚动波形图；基于加速度计与磁力计的 Canvas 指南针与双轴气泡水平仪；按需申请定位权限的 GPS/GNSS 实时坐标、精度、速度、TTFF 与可见/参与解算卫星数监测。
- **权限**：`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`（仅在手动点击开始 GNSS 监测时按需申请）。

---

### 9. LanBridge (`:lanbridge`)

基于内置纯 Kotlin/Java `ServerSocket` 的局域网文字与文件快传工具，支持三语本地化。

- **功能**：一键启动本地 HTTP 服务并展示局域网访问地址（支持可选 4 位 PIN 码校验）；电脑浏览器直接访问即可双向同步剪贴板文本、拖拽流式上传/下载/删除文件，手机端支持选取本地文件共享、打开接收文件与查看传输日志。
- **权限**：`INTERNET`、`ACCESS_NETWORK_STATE`。

---

### 10. NotifLog (`:notiflog`)

推送排查与通知历史记录工具，支持三语本地化。

- **功能**：通过 `NotificationListenerService` 实时捕获并持久化最近 300 条通知（包名、应用名、标题、正文、Channel ID、分类与时间戳）；支持监听权限状态提示与一键跳转授权页、按应用筛选与关键词搜索、单条复制与全部导出（纯文本 / JSON）。
- **权限**：系统通知使用权（`BIND_NOTIFICATION_LISTENER_SERVICE`）。

---

### 11. DevCodec (`:devcodec`)

完全离线的开发者编解码与格式化工具箱，支持三语本地化。

- **功能**：Base64（标准 / URL-Safe）与 URL 编解码；MD5 / SHA-1 / SHA-256 / SHA-512 哈希计算；JWT Header/Payload 明文解析与 `iat`/`exp`/`nbf` 过期校验；实时 Unix 时间戳互转与 UUID v4 批量生成；纯 Kotlin JSON 美化、压缩与行列级错误校验。
- **权限**：零权限，完全离线。

---

### 12. App (`:app`) — Joker盒子 统一入口

主应用壳模块（`com.jerryteam.jokerbox`），负责聚合全部 11 个功能库：

- **图标同源现代界面**：采用源自 Joker盒子 图标的靛蓝至宝蓝 Material 3 配色（配青蓝/暖金/珊瑚粉点缀），支持浅色/深色模式及可选 Material You 动态取色。
- **高效检索与快捷入口**：提供胶囊搜索栏、顶栏一键切换双列网格 / 单列列表、分类筛选标签（「全部 / 设备检测 / 网络传输 / 开发调试」）以及「最近使用」快捷启动栏。
- **设置与关于页**：支持主题模式、品牌配色预览、动态取色、布局切换、应用内三语切换、缓存清理、系统权限快捷入口，以及展示包名、版本、SDK、签名 `SHA-256`、安装/更新时间、协议与仓库地址的品牌渐变关于页。
- **统一基础设施**：统一管理 `FileProvider`（同时覆盖 `:feature:appinspector` 的 APK 分享目录与 `:feature:lanbridge` 的文件目录）、`locales_config.xml` 三语切换以及退出时的内存压力释放与局域网服务关闭。

---

## 构建与测试

```bash
# 构建聚合版 Joker APK（包含全部 11 项功能）
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease

# 运行全部 12 个模块的单元测试
./gradlew testDebugUnitTest
```

- `compileSdk`：37
- `targetSdk`：36
- `minSdk`：24

---

## 许可证与免责声明

本项目基于 [Apache License 2.0](LICENSE) 开源，版权声明及第三方依赖归属请参见 [NOTICE](NOTICE)。

```text
Copyright 2026 BurdenL

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

### 免责与合规说明

- **按现状提供**：本软件及源码按「现状（AS IS）」提供，不附带任何明示或暗示的担保；作者不对使用、修改或无法使用本软件所导致的任何直接或间接损失承担责任。
- **合法用途**：本项目仅面向设备调试、测试机管理与研发自测等合法用途。使用涉及设备标识符（如 Android ID、GAID）的功能时，使用者须自行遵守所在地区适用法律法规及应用商店/第三方平台政策。
- **第三方依赖**：项目所引用的第三方库（AndroidX、Jetpack Compose、Kotlin、Google Play Services 等）均受其各自原许可证与服务条款约束。

