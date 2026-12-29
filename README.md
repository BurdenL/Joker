# Joker盒子（JokerBox）

> **语言 / Language**: **简体中文** | [English](doc/README.en.md) | [繁體中文（台灣）](doc/README.zh-TW.md)

面向测试机管理与日常研发调试场景的 Android 多模块工具箱，采用 Kotlin + Jetpack Compose（Material 3）构建。

## 应用介绍

**Joker盒子（JokerBox，包名 `com.jerryteam.jokerbox`）** 将 11 项高频测试与调试工具聚合至单个轻量应用中，开箱即用：

- **图标同源现代界面**：采用源自 Joker盒子 图标的靛蓝至宝蓝 Material 3 配色（配青蓝/暖金/珊瑚粉点缀），支持浅色/深色模式及可选 Material You 动态取色。
- **高效检索与快捷入口**：提供胶囊搜索栏、顶栏一键切换双列网格 / 单列列表、分类筛选标签（「全部 / 设备检测 / 网络传输 / 开发调试」）以及「最近使用」快捷启动栏。
- **多语言与本地设置**：内置英文（默认）、简体中文（中国大陆）与繁體中文（台灣）三语实时切换，支持缓存大小查看与一键清理、系统权限快捷入口及应用信息一键导出。

### 权限说明

应用按最小权限原则声明所需权限（`IntentLab`、`ScreenTest`、`StressTest`、`DevCodec` 均无需任何权限）：

| 权限 | 所属模块 | 说明 |
|---|---|---|
| `INTERNET` | `NetTest`、`LanBridge` | 执行网络探测、测速与局域网本地 HTTP 服务（普通权限） |
| `ACCESS_NETWORK_STATE` | `DeviceInfo`、`NetTest`、`LanBridge` | 读取网络类型、接口、DNS、网关、代理及链路能力（普通权限） |
| `SET_WALLPAPER` | `DisplayJ` | 将生成的设备标签图片设为系统壁纸（普通权限） |
| `RECEIVE_BOOT_COMPLETED` | `DisplayJ` | 设备重启后自动恢复上次设置的壁纸与常驻通知（普通权限） |
| `com.google.android.gms.permission.AD_ID` | `DisplayJ`、`DeviceInfo` | Android 13+ 读取 Google 广告标识符（GAID）（普通权限） |
| `QUERY_ALL_PACKAGES` | `AppInspector` | 枚举设备已安装应用以分析包信息、签名与权限 |
| `POST_NOTIFICATIONS` | `DisplayJ` | Android 13+ 发送设备标签常驻通知（按需动态申请） |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | `SensorLab` | 获取 GPS/GNSS 实时坐标与卫星状态（仅手动开启 GNSS 监测时按需申请） |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | `NotifLog` | 监听并记录历史通知（需用户在系统「通知使用权」中手动授权） |

---

## 模块概览

本项目采用 **`app` 主应用 + `core` 公共库 + `feature/*` 11 个独立功能库 + `build-logic` 约定插件** 架构，所有功能模块高内聚拆分，最终由 `:app` 统一聚合打包为单个 APK。

| 模块 | 类型 / 命名空间 | 说明 |
|---|---|---|
| `:app` | Application (`com.jerryteam.jokerbox`) | **Joker盒子 聚合主应用**：图标同源 Material 3 主题、2 列/单列一键切换、胶囊搜索、分类筛选、最近使用快捷栏、设置与关于页、统一 `FileProvider` 与多语言配置 |
| `:core` | Library (`com.jerryteam.jokerbox.core`) | 公共导航组件（Material 3 矢量返回、清除与菜单按钮） |
| `:feature:displayj` | Library (`com.jerryteam.displayj`) | 设备身份标记工具：文本生成壁纸、常驻通知、开机自恢复与 GAID 获取 |
| `:feature:deviceinfo` | Library (`com.jerryteam.deviceinfo`) | 手机信息查看工具：系统硬件、内存存储电池、网络区域与设备标识，支持多语言与一键复制 |
| `:feature:nettest` | Library (`com.jerryteam.nettest`) | 网络测试工具：网络环境面板、ICMP Ping / TCP / HTTP(S) 探测、DNS 与公网 IP、下载测速 |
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

### 1. DisplayJ (`:feature:displayj`)

一个用于标记与批量管理安卓测试设备身份的小工具。支持结构化编辑设备标签，实时预览并生成适配屏幕分辨率的标签壁纸（可选内嵌二维码），同时在锁屏与通知栏常驻展示，方便在多台测试机/设备 farm 中快速区分与提取设备标识。

#### 功能

- **结构化编辑与快捷填充**：拆分「主标题（大字突出）」与「详情信息」输入区，提供一键插入**机型、Android 版本/API、局域网 IP、Android ID 与 GAID** 快捷芯片，避免在小屏测试机上重复手动输入。
- **实时预览与样式排版**：顶部提供所见即所得迷你壁纸预览；支持 6 种高对比背景色（深灰/靛蓝/翡翠绿/琥珀黄/珊瑚红/深岩蓝）、顶部/居中/底部排版位置（避开锁屏时钟或桌面底栏），并可纯本地将标签内容编码为**壁纸二维码**供扫码读取。
- **按需控制生效目标**：支持独立开关「更新壁纸」与「常驻通知栏」，壁纸可指定应用至**桌面和锁屏 / 仅锁屏 / 仅桌面**，按设备真实物理分辨率渲染避免视差偏移。
- **锁屏常驻通知与快捷复制**：常驻通知默认锁屏公开可见，并在通知栏直接提供**「复制标签」**与**「复制 GAID」**快捷操作按钮，下拉即可一键复制；设备重启后自动按上次样式恢复壁纸与通知。
- **ADB 批量设标自动化**：内置广播接口（`com.jerryteam.jokerbox.ACTION_SET_LABEL` / `ACTION_CLEAR_LABEL`）并在界面实时生成可复制的 `adb shell am broadcast` 命令，支持 `--ez append_model / append_os / append_ip / append_gaid true` 批量为多台测试机自动贴标。

---

### 2. DeviceInfo (`:feature:deviceinfo`)

一个用于快速查看与导出手机基础信息的小工具，采用 Kotlin + Jetpack Compose（Material 3）实现，无需运行时危险权限弹窗。

#### 功能

- **系统与硬件**：品牌、制造商、型号、设备代号、产品名、硬件与主板、Android 版本与 API 级别、安全补丁日期、构建号、内核版本、CPU 核心数、支持 ABI、SoC 芯片（Android 12+）、屏幕物理/逻辑分辨率、DPI 与密度倍率、屏幕刷新率、开机运行时长、构建指纹。
- **内存、存储与电池**：运行内存（RAM 可用/已用/总计及低内存状态）、内部存储空间（可用/已用/总计）、电池电量、充电状态、供电方式（AC/USB/无线）、电池温度、电压与健康度。
- **网络与区域**：当前活跃网络类型（Wi-Fi / 蜂窝 / 以太网 / VPN / 蓝牙）与外网连通状态、本地 IPv4 / IPv6 地址、运营商、系统语言与地区、当前时区及 UTC 偏移。
- **设备标识**：Android ID、Google 广告标识符（GAID）及限制广告跟踪状态、Google Play 服务安装状态与版本号。
- **便捷交互**：支持关键词实时搜索过滤、点击任意条目一键复制对应值、分组复制、复制全部纯文本报告以及手动刷新。

---

### 3. NetTest (`:feature:nettest`)

一个面向移动网络排障与测速的小工具，采用 Kotlin + Jetpack Compose（Material 3）实现，无需运行时危险权限弹窗。

#### 功能

- **网络环境面板**：展示当前网络类型（Wi-Fi / 蜂窝 / 以太网 / VPN / 蓝牙）、外网验证状态、计费网络、VPN 状态、网络接口名、系统上报上下行带宽、本地 IPv4 / IPv6、DNS 服务器、默认网关与 HTTP 代理，支持点击条目一键复制与全部复制。
- **连通性测试**：
  - **ICMP Ping**：支持自定义主机/IP 与发包数（带严格主机校验防命令注入），统计发包/收包/丢包率及 `min / avg / max` 延迟，并展示原始输出与随时停止能力。
  - **TCP 端口探测**：测量目标主机指定端口的 TCP 握手连接耗时与连通状态。
  - **HTTP(S) 请求探测**：展示状态码、首字节耗时（TTFB）、总耗时、重定向后的最终 URL、`Content-Type` 与 `Content-Length`。
- **DNS 与公网出口**：支持域名解析（分离列出 IPv4 A 记录与 IPv6 AAAA 记录及解析耗时），以及多节点回退的公网出口 IP 与响应延迟检测。
- **下载吞吐测速**：流式读取响应体（不写磁盘），内置 Cloudflare 10 MB / 25 MB 快捷预设并支持自定义测速 URL，实时展示当前/平均/峰值速率（`Mbps` 与 `MB/s`）、下载进度、已下载量与耗时，支持随时取消。

---

### 4. AppInspector (`:feature:appinspector`)

一个用于分析设备已安装应用与签名信息的小工具，方便快速核对包名、证书指纹与组件暴露情况，并支持一键导出安装包。

#### 功能

- **应用检索与筛选**：支持按应用名称或包名实时搜索，并在全部应用、用户应用与系统应用之间快速切换。
- **包信息与签名指纹**：展示版本名称/版本号、Target/Min SDK、APK 体积与安装路径，并自动提取 **MD5 / SHA-1 / SHA-256** 签名证书指纹，支持一键复制。
- **权限与导出组件**：集中查看应用声明与申请的权限列表，以及对外导出的 Activity、Service、Receiver、Provider 组件清单。
- **快捷操作与 APK 导出**：支持一键打开系统应用详情页、直接启动目标应用，以及通过 `FileProvider` 分享或导出本地 APK 文件。

---

### 5. IntentLab (`:feature:intentlab`)

一个面向 DeepLink 与 Android Intent 现场调试的小工具，帮助研发与测试人员快速验证页面跳转、协议拉起与参数传递。

#### 功能

- **可视化 Intent 构造**：支持配置 `Action`（内置 `VIEW`、`SEND`、`DIAL`、`SETTINGS`、`APP_DETAILS` 等常用预设）、`Data URI`、`MIME Type`、目标包名/组件类名，以及动态增删 `String / Int / Boolean` 类型的 `Extras`。
- **匹配应用查询与直拉**：拉起前可先检索系统中能够响应该 Intent 的候选应用列表，并支持一键直接启动验证。
- **历史记录与收藏夹**：自动记录近期调试过的 Intent 配置，支持一键回填与收藏常用 DeepLink，减少重复输入。
- **ADB 命令生成**：根据当前表单实时生成等价的 `adb shell am start` 命令行指令，方便复制到电脑端复用或归档。

---

### 6. ScreenTest (`:feature:screentest`)

一个零权限的屏幕素质、刷新率与触控验收工具，适用于新机验屏、显示异常排查与异形屏适配测试。

#### 功能

- **坏点与烧屏检测**：提供沉浸式全屏纯色（红/绿/蓝/黑/白/灰）、渐变与彩条测试画面，支持点击切换下一项，长按或返回键退出。
- **多点触控画板**：实时绘制每根手指的触控坐标与滑动轨迹，并记录最大同时触控点数，用于检测触控断触与多指响应。
- **帧率与刷新率监测**：基于 `Choreographer` 实时统计当前 FPS、帧耗时与卡顿帧占比，并列出设备支持的全部显示分辨率与刷新率模式。
- **安全区与挖孔可视化**：直观标注状态栏、导航栏与挖孔/刘海屏（`DisplayCutout`）的像素与 `dp` 安全区尺寸，支持一键复制适配报告。

---

### 7. StressTest (`:feature:stresstest`)

一个零权限的设备稳定性与资源压力模拟小工具，适用于长稳烤机、低内存回收验证与低存储场景测试。

#### 功能

- **屏幕常亮与防烧屏**：支持一键保持屏幕常亮、自由调节测试亮度与设置自动停止倒计时，并提供 OLED 防烧屏暗屏漂移保护模式。
- **内存压力模拟**：提供 OOM 安全的分段内存分配（`+16 MB / +64 MB / +128 MB`），实时展示堆内存与系统可用内存变化，支持手动释放且退出应用自动回收。
- **缓存空间占位**：在应用私有缓存目录中按档位生成可控占位文件（`+50 MB / +200 MB / +500 MB`），内置 100 MB 可用空间安全底线保护，并支持一键全部清理。

---

### 8. SensorLab (`:feature:sensorlab`)

一个集成硬件传感器监测、指南针水平仪与 GNSS 卫星定位状态的诊断面板，便于快速核验设备传感器与定位能力。

#### 功能

- **全传感器列表与实时波形**：自动枚举设备全部硬件传感器（加速度、陀螺仪、磁力计、光线、气压、距离等），点击即可展开实时数值与滚动波形曲线。
- **指南针与气泡水平仪**：基于加速度计与磁力计实时计算方位角与俯仰/翻滚倾角，提供直观的指针罗盘与双轴气泡水平仪。
- **GNSS 定位与卫星状态**：按需手动开启 GPS/GNSS 监测，实时展示经纬度、海拔、精度、速度、首次定位耗时（TTFF）以及可见/参与解算卫星数量。

---

### 9. LanBridge (`:feature:lanbridge`)

一个内置轻量 HTTP 服务的局域网文字与文件快传工具，无需数据线或第三方客户端，手机与电脑在同一局域网下即可互传。

#### 功能

- **一键本地 HTTP 服务**：自动识别局域网 IP 并启动本地服务，支持开启可选 4 位 PIN 码访问校验，保障临时传输安全。
- **双向剪贴板同步**：电脑浏览器打开服务地址后即可与手机实时互发文本、链接或调试日志，支持一键复制。
- **流式文件互传与管理**：网页端支持拖拽大文件流式上传、下载与删除；手机端支持选取本地文件共享、直接打开已接收文件并查看实时传输日志。

---

### 10. NotifLog (`:feature:notiflog`)

一个用于推送排查与通知归档的轻量通知历史记录器，帮助验证消息到达、通知渠道配置与文案展示。

#### 功能

- **实时捕获与持久保存**：后台静默记录最近 300 条系统通知的完整信息，包括来源包名、应用名、标题、正文、Channel ID、通知分类与接收时间戳。
- **权限状态引导**：直观提示系统「通知使用权」开启状态，并提供一键跳转系统授权设置页的快捷入口。
- **筛选检索与报告导出**：支持按应用筛选与关键词实时搜索，支持单条通知内容复制以及全部记录导出为纯文本或 JSON。

---

### 11. DevCodec (`:feature:devcodec`)

一个完全离线、零权限的开发者编解码与数据格式化工具箱，满足研发与联调现场的常用数据处理需求。

#### 功能

- **Base64 与 URL 编解码**：支持标准 Base64 与 URL-Safe Base64 双向转换，以及 URL 百分号编码与解码，输入即出结果。
- **多算法哈希计算**：支持对输入文本即时计算 **MD5 / SHA-1 / SHA-256 / SHA-512** 摘要值，并支持大小写切换与一键复制。
- **JWT 令牌解析**：离线解析 JWT 的 Header 与 Payload 明文 JSON，并自动校验 `iat`、`exp`、`nbf` 时间声明与过期状态。
- **时间戳与 UUID 工具**：提供实时时钟、Unix 秒/毫秒时间戳与日期时间双向转换，以及 UUID v4 批量生成。
- **JSON 格式化与校验**：纯本地实现 JSON 美化缩进、单行压缩，并在语法出错时给出精确的行列位置提示。

---

## 构建与测试

```bash
# 构建聚合版 Joker盒子 APK（包含全部 11 项功能）
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease

# 运行全部模块的单元测试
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
