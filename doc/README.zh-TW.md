# Joker盒子（JokerBox）

> **語言 / Language**: [简体中文](../README.md) | [English](./README.en.md) | **繁體中文（台灣）**

專為測試機管理與日常研發除錯打造的 Android 多模組工具箱，採用 Kotlin 與 Jetpack Compose（Material 3）實作。

## 模組概覽

本專案採用 **「`app` 主應用程式 + `core` 共用函式庫 + `feature/*` 11 個獨立功能模組 + `build-logic` 約定外掛」** 架構：各功能模組高內聚拆分、零重複程式碼，最終由 `:app` 統一聚合打包為單一全功能 **Joker盒子（JokerBox）** APK（`com.jerryteam.jokerbox`），內建英文（預設）、簡體中文（中國大陸）與繁體中文（台灣）三語切換。

```text
Joker/
├── app/           # 唯一主應用程式入口（首頁、設定、關於、統一 FileProvider 與自適應圖示）
├── core/          # 共用 Material 3 導覽元件與基礎資源
├── feature/       # 11 個獨立 Android Library 功能模組
├── build-logic/   # 統一 Gradle 約定外掛（SDK 版本與 Compose 共用基線）
└── doc/           # 多語言文件（英文與繁體中文）
```

| 模組 | 類型 / 命名空間 | 說明 |
|---|---|---|
| `:app` | Application (`com.jerryteam.jokerbox`) | **Joker盒子 聚合主應用程式**：圖示同源 Material 3 主題配色、雙欄/單欄一鍵切換、即時搜尋、分類篩選、最近使用快捷列、設定與關於頁、統一 `FileProvider` 與三語設定 |
| `:core` | Library (`com.jerryteam.jokerbox.core`) | 共用導覽元件（Material 3 向量返回、清除與選單按鈕） |
| `:feature:displayj` | Library (`com.jerryteam.displayj`) | 裝置身分標記工具：文字產生桌布、常駐通知、開機自動還原與 GAID 讀取 |
| `:feature:deviceinfo` | Library (`com.jerryteam.deviceinfo`) | 裝置資訊檢視工具：系統硬體、記憶體/儲存空間/電池、網路區域與裝置識別碼，支援搜尋與一鍵複製 |
| `:feature:nettest` | Library (`com.jerryteam.nettest`) | 網路測試工具：網路環境面板、ICMP Ping / TCP / HTTP(S) 探測、DNS 與公網 IP、串流下載測速 |
| `:feature:appinspector` | Library (`com.jerryteam.appinspector`) | 應用程式套件與簽章分析器：已安裝應用檢索、MD5/SHA-1/SHA-256 簽章指紋、權限/匯出元件與 APK 分享匯出 |
| `:feature:intentlab` | Library (`com.jerryteam.intentlab`) | DeepLink / Intent 除錯器：自訂 Action/URI/Extras 啟動、配對應用查詢、`adb` 指令產生與歷史/收藏 |
| `:feature:screentest` | Library (`com.jerryteam.screentest`) | 零權限螢幕與觸控檢測工具：全螢幕純色/漸層/彩條壞點檢查、多點觸控畫板、即時 FPS/更新率監測與安全區/挖孔視覺化 |
| `:feature:stresstest` | Library (`com.jerryteam.stresstest`) | 零權限穩定性與壓測工具：螢幕恆亮（含 OLED 防烙印漂移與定時）、OOM 安全記憶體壓力模擬與快取空間佔用清理 |
| `:feature:sensorlab` | Library (`com.jerryteam.sensorlab`) | 感測器與 GNSS 定位面板：全硬體感測器即時波形、指南針與雙軸氣泡水平儀、GPS/GNSS 衛星狀態與 TTFF |
| `:feature:lanbridge` | Library (`com.jerryteam.lanbridge`) | 區域網路文字與檔案快傳：內建純 Java `ServerSocket` 輕量 HTTP 服務，電腦瀏覽器雙向剪貼簿同步與檔案上傳/下載（支援 PIN 碼） |
| `:feature:notiflog` | Library (`com.jerryteam.notiflog`) | 通知紀錄與推播排查器：基於通知監聽服務持續紀錄歷史通知，支援搜尋、依應用篩選與純文字/JSON 匯出 |
| `:feature:devcodec` | Library (`com.jerryteam.devcodec`) | 離線開發編解碼工具箱：Base64/URL、MD5/SHA 雜湊、JWT 明文解析、時間戳/UUID 與 JSON 格式化驗證 |

---

## 模組詳情

### 1. DisplayJ (`:feature:displayj`)

用於標記 Android 測試裝置身分的小工具。輸入一段文字即可產生置中排版桌布並於通知列常駐顯示，方便在多台測試機或裝置農場中一眼區分裝置。

#### 功能

- **文字轉圖片桌布**：輸入任意文字即自動換行並縮放字體大小，依螢幕真實物理解析度繪製並設定為桌布（含 `visibleCropHint` 避免桌布滑動視差造成裁切偏移）。
- **常駐通知**：套用文字後會在通知列持續顯示相同標記（不可滑動清除），鎖定畫面或下拉通知列即可快速辨識。Android 13+ 首次使用會請求通知權限。
- **開機自動還原**：重新開機後，`BootCompletedReceiver` 會讀取上次儲存的文字，自動重新產生桌布並恢復通知，無需手動重新開啟應用程式。
- **讀取 GAID**：點擊按鈕讀取裝置的 Google 廣告識別碼（Advertising ID）並附加至輸入框。需裝置安裝 Google Play 服務；若系統已限制廣告追蹤，結果可能為空或全零。

#### 權限

| 權限 | 用途 |
|---|---|
| `SET_WALLPAPER` | 將產生的圖片設為系統桌布 |
| `POST_NOTIFICATIONS` | Android 13+ 顯示常駐通知 |
| `RECEIVE_BOOT_COMPLETED` | 開機後自動還原桌布與通知 |
| `com.google.android.gms.permission.AD_ID` | 讀取 GAID |

#### 目錄結構

```text
feature/displayj/src/main/java/com/jerryteam/displayj/
├── ui/
│   └── DisplayJScreen.kt        # Compose 介面：文字輸入、讀取 GAID、套用按鈕
└── label/
    ├── LabelImageGenerator.kt   # 文字 -> 置中排版點陣圖
    ├── WallpaperApplier.kt      # 套用桌布（含 visibleCropHint）
    ├── LabelNotifier.kt         # 常駐通知建立與更新
    ├── LabelStore.kt            # SharedPreferences 儲存上次文字
    ├── LabelApplier.kt          # 串聯 產圖 -> 設桌布 -> 存文字 -> 發通知
    ├── BootCompletedReceiver.kt # 開機後自動還原桌布與通知
    └── GaidProvider.kt          # 讀取 Google 廣告識別碼（GAID）
```

---

### 2. DeviceInfo (`:feature:deviceinfo`)

快速檢視與匯出裝置基礎資訊的工具，採用 Kotlin + Jetpack Compose（Material 3）實作，無需危險執行階段權限彈窗。

#### 功能

- **系統與硬體**：品牌、製造商、型號、裝置代號、產品名稱、硬體與主機板、Android 版本與 API 等級、安全性修補程式日期、版本號碼、核心版本、CPU 核心數、支援 ABI、SoC 晶片（Android 12+）、螢幕物理/邏輯解析度、DPI 與密度倍率、螢幕更新率、開機執行時間與建置指紋。
- **記憶體、儲存空間與電池**：RAM 可用/已用/總計及低記憶體狀態；內部儲存空間明細；電池電量、充電狀態、供電方式（AC/USB/無線）、溫度、電壓與健康度。
- **網路與區域**：目前使用中的網路類型（Wi-Fi / 行動網路 / 乙太網路 / VPN / 藍牙）與外網驗證狀態、本機 IPv4 / IPv6 位址、電信業者、系統語言與地區、時區與 UTC 偏移。
- **裝置識別碼**：Android ID、GAID 與限制廣告追蹤狀態、Google Play 服務安裝狀態與版本號。
- **便捷操作**：支援關鍵字即時篩選、點擊單一項目一鍵複製、分組複製、匯出完整純文字報告與手動重新整理。

#### 權限

| 權限 | 用途 |
|---|---|
| `ACCESS_NETWORK_STATE` | 讀取目前網路連線類型與能力狀態（一般權限，無需動態申請） |
| `com.google.android.gms.permission.AD_ID` | Android 13+ 讀取 GAID |

#### 目錄結構

```text
feature/deviceinfo/src/main/
├── java/com/jerryteam/deviceinfo/
│   ├── model/
│   │   └── DeviceInfoModels.kt                  # 資料模型、搜尋篩選、格式化與純文字匯出
│   ├── collector/
│   │   ├── SystemHardwareCollector.kt           # 系統、硬體、CPU、螢幕與開機時間擷取
│   │   ├── MemoryStorageBatteryCollector.kt     # 記憶體、儲存空間與電池狀態擷取
│   │   ├── NetworkLocaleCollector.kt            # 網路、本機 IP、電信業者、語言與時區擷取
│   │   ├── IdentifierCollector.kt               # Android ID、GAID 與 Play 服務狀態擷取
│   │   └── DeviceInfoRepository.kt              # 彙整全部擷取器並於 IO 執行緒非同步執行
│   └── ui/
│       └── DeviceInfoScreen.kt                  # Compose 介面：搜尋、分組卡片、重整與複製
└── res/
    ├── values/strings.xml                       # 預設英文資源
    ├── values-zh-rCN/strings.xml                # 簡體中文（中國）資源
    └── values-zh-rTW/strings.xml                # 繁體中文（台灣）資源
```

---

### 3. NetTest (`:feature:nettest`)

專為行動網路除錯與測速打造的小工具，採用 Kotlin + Jetpack Compose（Material 3）實作，無需危險執行階段權限彈窗。

#### 功能

- **網路環境面板**：顯示目前網路類型、外網驗證狀態、計費網路、VPN 狀態、介面名稱、系統回報上下行頻寬、本機 IPv4 / IPv6、DNS 伺服器、預設閘道與 HTTP Proxy，支援點擊單項與全部一鍵複製。
- **連通性測試**：
  - **ICMP Ping**：支援自訂主機/IP 與封包數（含嚴格主機格式驗證防指令注入），統計傳送/接收/遺失率及 `min / avg / max` 延遲，顯示原始輸出並支援隨時停止。
  - **TCP 連接埠探測**：測量目標主機指定連接埠的 TCP 交握耗時與連通狀態。
  - **HTTP(S) 請求探測**：顯示狀態碼、首位元組耗時（TTFB）、總耗時、重新導向後最終 URL、`Content-Type` 與 `Content-Length`。
- **DNS 與公網出口**：支援網域解析（分開列出 IPv4 `A` 與 IPv6 `AAAA` 紀錄及解析耗時），並提供多節點備援的公網出口 IP 與延遲檢測。
- **串流下載測速**：於記憶體串流讀取回應內容（不寫入儲存空間），內建 Cloudflare 10 MB / 25 MB 預設並支援自訂測速 URL，即時顯示目前/平均/峰值速率（`Mbps` 與 `MB/s`）、下載進度、已下載量與耗時，隨時可取消。

#### 權限

| 權限 | 用途 |
|---|---|
| `INTERNET` | 執行 Ping、TCP、HTTP(S)、DNS、公網 IP 與下載測速 |
| `ACCESS_NETWORK_STATE` | 讀取網路類型、介面、DNS、閘道、Proxy 與連線能力（一般權限） |

#### 目錄結構

```text
feature/nettest/src/main/
├── java/com/jerryteam/nettest/
│   ├── engine/
│   │   ├── NetworkEnvironmentCollector.kt       # 網路環境、IP、DNS、閘道與 Proxy 擷取
│   │   ├── ConnectivityProber.kt                # ICMP Ping、TCP 連接埠與 HTTP(S) 探測引擎
│   │   ├── DnsAndPublicIpProber.kt              # DNS 網域解析與公網出口 IP 偵測
│   │   ├── DownloadSpeedTester.kt               # 串流下載吞吐測速引擎
│   │   └── NetTestFormatters.kt                 # 主機/URL 驗證、速率/延遲格式化與 Ping 解析
│   └── ui/
│       └── NetTestScreen.kt                     # 四分頁 Compose 介面與一鍵複製
└── res/
    ├── values/strings.xml                       # 預設英文資源
    ├── values-zh-rCN/strings.xml                # 簡體中文（中國）資源
    └── values-zh-rTW/strings.xml                # 繁體中文（台灣）資源
```

---

### 4. AppInspector (`:feature:appinspector`)

已安裝應用程式套件與簽章分析工具（支援三語在地化）。

- **功能**：依名稱/套件名搜尋全部/使用者/系統應用程式；檢視版本、SDK、APK 大小與安裝路徑；一鍵複製 **MD5 / SHA-1 / SHA-256** 簽章憑證指紋；檢視宣告/申請權限與匯出元件；快速開啟系統應用資訊、啟動應用及透過 `FileProvider` 分享匯出 APK。
- **權限**：`QUERY_ALL_PACKAGES`（用於列舉裝置已安裝應用程式）。

---

### 5. IntentLab (`:feature:intentlab`)

DeepLink 與 Intent 現場除錯工具。

- **功能**：視覺化組合 `Action`（含 `VIEW`/`SEND`/`DIAL`/`SETTINGS`/`APP_DETAILS` 快速範本）、`Data URI`、`MIME Type`、目標套件名/元件類別與動態 `Extras`（String/Int/Boolean）；支援查詢可回應應用程式、直接啟動、自動記錄歷史與收藏夾，並一鍵複製等價的 `adb shell am start` 指令。
- **權限**：無危險執行階段權限。

---

### 6. ScreenTest (`:feature:screentest`)

零權限螢幕、更新率與多點觸控驗收工具。

- **功能**：沉浸式全螢幕純色/漸層/彩條壞點與烙印檢查（點擊切換、長按或返回退出）；多點觸控軌跡與最大同時觸控數畫板；基於 `Choreographer` 的即時 FPS / 影格耗時 / 卡頓統計與支援顯示模式清單；狀態列、導覽列與挖孔螢幕 `DisplayCutout` 像素/dp 安全區視覺化與報告複製。
- **權限**：零權限。

---

### 7. StressTest (`:feature:stresstest`)

零權限裝置穩定性與壓力測試工具。

- **功能**：螢幕恆亮控制（可調亮度、定時自動停止與 OLED 防烙印漂移暗屏）；OOM 安全的記憶體配置模擬（`+16/+64/+128 MB`、手動釋放與離開自動回收）；應用程式私有快取目錄可控大檔佔用（`+50/+200/+500 MB`、保留 100 MB 安全餘量、一鍵全部清除）。
- **權限**：零權限。

---

### 8. SensorLab (`:feature:sensorlab`)

硬體感測器與 GNSS 定位面板。

- **功能**：列舉裝置所有硬體感測器並點擊展開即時數值與捲動波形圖；基於加速度計與磁力計的 Canvas 指南針與雙軸氣泡水平儀；按需申請定位權限的 GPS/GNSS 即時座標、精度、速度、TTFF 與可見/參與解算衛星數監測。
- **權限**：`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`（僅於手動點擊開始 GNSS 監測時按需申請）。

---

### 9. LanBridge (`:feature:lanbridge`)

內建純 Kotlin/Java `ServerSocket` 的區域網路文字與檔案快傳工具。

- **功能**：一鍵啟動本機 HTTP 服務並顯示區域網路網址（支援選用 4 位 PIN 碼驗證）；電腦瀏覽器開啟即可雙向同步剪貼簿文字、拖曳串流上傳/下載/刪除檔案；手機端支援選取本機檔案分享、開啟接收檔案與檢視傳輸紀錄。
- **權限**：`INTERNET`、`ACCESS_NETWORK_STATE`。

---

### 10. NotifLog (`:feature:notiflog`)

推播排查與通知歷史紀錄工具。

- **功能**：透過 `NotificationListenerService` 即時擷取並保存最近 300 筆通知（套件名、應用名稱、標題、內容、Channel ID、分類與時間戳）；顯示通知存取權狀態並一鍵前往系統授權頁；支援依應用篩選、關鍵字搜尋、單筆複製與全部匯出（純文字 / JSON）。
- **權限**：系統通知存取權（`BIND_NOTIFICATION_LISTENER_SERVICE`）。

---

### 11. DevCodec (`:feature:devcodec`)

完全離線的開發者編解碼與格式化工具箱。

- **功能**：Base64（標準 / URL-Safe）與 URL 編解碼；MD5 / SHA-1 / SHA-256 / SHA-512 雜湊計算；JWT Header/Payload 明文解析與 `iat`/`exp`/`nbf` 效期檢查；即時 Unix 時間戳互轉與 UUID v4 批次產生；純 Kotlin JSON 美化、壓縮與行列級錯誤驗證。
- **權限**：零權限，完全離線。

---

### 12. App (`:app`) — Joker盒子 統一入口

主應用程式模組（`com.jerryteam.jokerbox`），整合全部 11 個功能函式庫：

- **圖示同源現代介面**：取色自 Joker盒子 自適應圖示的靛藍至寶藍 Material 3 主題配色，搭配青藍、暖金與珊瑚粉點綴（完整淺色/深色模式，並可於設定中選用系統 Material You 動態配色）。
- **高效率檢索與切換**：無框圓角膠囊搜尋列、頂欄一鍵切換雙欄網格 / 單欄清單、橫向分類篩選標籤（「全部 / 裝置檢測 / 網路傳輸 / 開發除錯」），以及持久化「最近使用」快捷啟動列。
- **設定與關於頁**：支援主題模式、品牌色板預覽、動態配色、首頁版面、應用內三語即時切換、快取大小統計與一鍵清除、系統權限捷徑，以及呈現套件資訊、SDK、簽章 `SHA-256`、安裝/更新時間、開源授權與原始碼儲存庫的品牌漸層「關於」頁。
- **統一基礎設施**：集中管理 `FileProvider`（涵蓋 `:feature:appinspector` APK 分享與 `:feature:lanbridge` 檔案目錄）、`locales_config.xml` 三語設定，以及離開應用程式時的記憶體壓力釋放與區域網路服務停止。

---

## 建置與測試

```bash
# 建置聚合版 Joker盒子 APK（包含全部 11 項功能）
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease

# 執行全部模組的單元測試
./gradlew testDebugUnitTest
```

- `compileSdk`：37
- `targetSdk`：36
- `minSdk`：24

---

## 授權條款與免責聲明

本專案採用 [Apache License 2.0](../LICENSE) 開源授權，版權聲明與第三方依賴歸屬請參閱 [NOTICE](../NOTICE)。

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

### 免責與合規說明

- **依現況提供**：本軟體與原始碼依「現況（AS IS）」提供，不附帶任何明示或默示擔保；作者不對因使用、修改或無法使用本軟體所導致之任何直接或間接損失承擔責任。
- **合法用途**：本專案僅供裝置除錯、測試機管理與研發自測等合法用途。使用涉及裝置識別碼（如 Android ID、GAID）的功能時，使用者須自行遵守所在地適用法律法規及應用程式商店/第三方平台政策。
- **第三方依賴**：本專案所引用之第三方函式庫（AndroidX、Jetpack Compose、Kotlin、Google Play Services 等）均受其各自原授權條款與服務條款約束。
