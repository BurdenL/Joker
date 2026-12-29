# Joker盒子（JokerBox）

> **語言 / Language**: [简体中文](../README.md) | [English](./README.en.md) | **繁體中文（台灣）**

專為測試機管理與日常研發除錯打造的 Android 多模組工具箱，採用 Kotlin 與 Jetpack Compose（Material 3）實作。

## 應用程式介紹

**Joker盒子（JokerBox，套件名稱 `com.jerryteam.jokerbox`）** 將 11 項高頻測試與除錯工具整合至單一輕量應用程式中，開箱即用：

- **圖示同源現代介面**：取色自 Joker盒子 圖示的靛藍至寶藍 Material 3 主題配色（搭配青藍、暖金與珊瑚粉點綴），支援淺色/深色模式與選用 Material You 動態配色。
- **高效率檢索與快捷入口**：提供膠囊搜尋列、頂欄一鍵切換雙欄網格 / 單欄清單、分類篩選標籤（「全部 / 裝置檢測 / 網路傳輸 / 開發除錯」）以及「最近使用」快捷啟動列。
- **多語言與本機設定**：內建英文（預設）、簡體中文（中國大陸）與繁體中文（台灣）三語即時切換，支援快取大小統計與一鍵清除、系統權限捷徑及應用程式資訊一鍵匯出。

### 權限說明

本應用程式依最小權限原則宣告必要權限（`IntentLab`、`ScreenTest`、`StressTest`、`DevCodec` 皆無需任何權限）：

| 權限 | 所屬模組 | 說明 |
|---|---|---|
| `INTERNET` | `NetTest`、`LanBridge` | 執行網路探測、測速與區域網路本機 HTTP 服務（一般權限） |
| `ACCESS_NETWORK_STATE` | `DeviceInfo`、`NetTest`、`LanBridge` | 讀取網路類型、介面、DNS、閘道、Proxy 及連線能力（一般權限） |
| `SET_WALLPAPER` | `DisplayJ` | 將產生的裝置標籤圖片設為系統桌布（一般權限） |
| `RECEIVE_BOOT_COMPLETED` | `DisplayJ` | 裝置重新開機後自動還原上次設定的桌布與常駐通知（一般權限） |
| `com.google.android.gms.permission.AD_ID` | `DisplayJ`、`DeviceInfo` | Android 13+ 讀取 Google 廣告識別碼（GAID）（一般權限） |
| `QUERY_ALL_PACKAGES` | `AppInspector` | 列舉裝置已安裝應用程式以分析套件資訊、簽章與權限 |
| `POST_NOTIFICATIONS` | `DisplayJ` | Android 13+ 顯示裝置標籤常駐通知（按需動態申請） |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | `SensorLab` | 取得 GPS/GNSS 即時座標與衛星狀態（僅於手動開啟 GNSS 監測時按需申請） |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | `NotifLog` | 監聽並記錄歷史通知（須由使用者於系統「通知存取權」中手動授權） |

---

## 模組概覽

本專案採用 **`app` 主應用程式 + `core` 共用函式庫 + `feature/*` 11 個獨立功能模組 + `build-logic` 約定外掛** 架構，各功能模組高內聚拆分，最終由 `:app` 統一聚合打包為單一 APK。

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

用於標記與批次管理 Android 測試裝置身分的小工具。支援結構化編輯裝置標籤、即時預覽並產生符合螢幕解析度的標籤桌布（可選內嵌 QR Code），同時於鎖定畫面與通知列常駐顯示，方便在多台測試機或裝置農場中一眼辨識並快速擷取裝置識別碼。

#### 功能

- **結構化編輯與快速填入**：區分「主標題（大字突顯）」與「詳細資訊」欄位，提供一鍵插入**機型、Android 版本/API、區域網路 IP、Android ID 與 GAID** 的快捷標籤，省去在測試機上重複手動輸入。
- **即時預覽、樣式排版與本機 QR Code**：頂部提供所見即所得迷你桌布預覽；支援 6 種高對比背景色（深灰/靛藍/翡翠綠/琥珀黃/珊瑚紅/深岩藍）、頂部/置中/底部排版位置（避開鎖定畫面時鐘或主螢幕底欄），並可純本機將標籤文字編碼為**桌布 QR Code** 供掃碼讀取。
- **彈性控制生效目標**：可獨立切換「更新桌布」與「常駐通知列」，桌布支援指定套用至**主螢幕與鎖定畫面 / 僅鎖定畫面 / 僅主螢幕**，依螢幕真實物理解析度繪製避免滑動視差裁切。
- **鎖定畫面常駐通知與快速複製**：常駐通知預設於鎖定畫面公開可見，並直接在通知列提供**「複製標籤」**與**「複製 GAID」**快捷按鈕，下拉即可一鍵複製；裝置重新開機後自動依上次樣式還原桌布與通知。
- **ADB 批次設標自動化**：內建廣播接收入口（`com.jerryteam.jokerbox.ACTION_SET_LABEL` / `ACTION_CLEAR_LABEL`），並於介面即時產生可複製的 `adb shell am broadcast` 指令，支援 `--ez append_model / append_os / append_ip / append_gaid true` 批次為多台測試機自動貼標。

---

### 2. DeviceInfo (`:feature:deviceinfo`)

快速檢視與匯出裝置基礎資訊的工具，採用 Kotlin + Jetpack Compose（Material 3）實作，無需危險執行階段權限彈窗。

#### 功能

- **系統與硬體**：品牌、製造商、型號、裝置代號、產品名稱、硬體與主機板、Android 版本與 API 等級、安全性修補程式日期、版本號碼、核心版本、CPU 核心數、支援 ABI、SoC 晶片（Android 12+）、螢幕物理/邏輯解析度、DPI 與密度倍率、螢幕更新率、開機執行時間與建置指紋。
- **記憶體、儲存空間與電池**：RAM 可用/已用/總計及低記憶體狀態；內部儲存空間明細；電池電量、充電狀態、供電方式（AC/USB/無線）、溫度、電壓與健康度。
- **網路與區域**：目前使用中的網路類型（Wi-Fi / 行動網路 / 乙太網路 / VPN / 藍牙）與外網驗證狀態、本機 IPv4 / IPv6 位址、電信業者、系統語言與地區、時區與 UTC 偏移。
- **裝置識別碼**：Android ID、GAID 與限制廣告追蹤狀態、Google Play 服務安裝狀態與版本號。
- **便捷操作**：支援關鍵字即時篩選、點擊單一項目一鍵複製、分組複製、匯出完整純文字報告與手動重新整理。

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

---

### 4. AppInspector (`:feature:appinspector`)

用於分析裝置已安裝應用程式與簽章資訊的小工具，方便快速核對套件名稱、憑證指紋與元件匯出狀態，並支援一鍵匯出安裝檔。

#### 功能

- **應用檢索與篩選**：支援依應用名稱或套件名稱即時搜尋，並於全部、使用者與系統應用程式間快速切換。
- **套件資訊與簽章指紋**：顯示版本名稱/版本代碼、Target/Min SDK、APK 大小與安裝路徑，並自動擷取 **MD5 / SHA-1 / SHA-256** 簽章憑證指紋供一鍵複製。
- **權限與匯出元件**：集中檢視應用程式宣告與申請的權限清單，以及對外匯出的 Activity、Service、Receiver 與 Provider 元件列表。
- **快捷操作與 APK 匯出**：支援一鍵開啟系統應用程式資訊頁、直接啟動目標應用，以及透過 `FileProvider` 分享或匯出本機 APK 檔案。

---

### 5. IntentLab (`:feature:intentlab`)

專為 DeepLink 與 Android Intent 現場除錯打造的小工具，協助研發與測試人員快速驗證頁面跳轉、協定啟動與參數傳遞。

#### 功能

- **視覺化 Intent 組合**：支援設定 `Action`（內建 `VIEW`、`SEND`、`DIAL`、`SETTINGS`、`APP_DETAILS` 等常用範本）、`Data URI`、`MIME Type`、目標套件名/元件類別，以及動態增刪 `String / Int / Boolean` 型別的 `Extras`。
- **配對應用查詢與直接啟動**：啟動前可先檢索系統中可回應此 Intent 的候選應用程式清單，並支援一鍵直接拉起驗證。
- **歷史紀錄與收藏夾**：自動記錄近期除錯過的 Intent 設定，支援一鍵回填與收藏常用 DeepLink，減少重複輸入。
- **ADB 指令產生**：依據目前表單即時產生等價的 `adb shell am start` 指令，方便複製至電腦端重複使用或歸檔。

---

### 6. ScreenTest (`:feature:screentest`)

零權限的螢幕品質、更新率與多點觸控驗收工具，適用於新機驗屏、顯示異常排查與異形螢幕適配測試。

#### 功能

- **壞點與烙印檢查**：提供沉浸式全螢幕純色（紅/綠/藍/黑/白/灰）、漸層與彩條測試畫面，點擊即可切換下一項，長按或按返回鍵退出。
- **多點觸控畫板**：即時繪製每根手指的觸控座標與滑動軌跡，並統計最大同時觸控點數，便於檢測斷觸與多指反應。
- **影格率與更新率監測**：基於 `Choreographer` 即時統計 FPS、影格耗時與卡頓比例，並列出裝置支援的所有解析度與螢幕更新率模式。
- **安全區與挖孔視覺化**：直覺標示狀態列、導覽列與挖孔/瀏海螢幕（`DisplayCutout`）的像素與 `dp` 安全區尺寸，支援一鍵複製適配報告。

---

### 7. StressTest (`:feature:stresstest`)

零權限的裝置穩定性與資源壓力模擬工具，適用於長時穩定測試、低記憶體回收驗證與低儲存空間邊界測試。

#### 功能

- **螢幕恆亮與防烙印**：支援一鍵維持螢幕恆亮、自由調整測試亮度與設定自動停止倒數計時，並提供 OLED 防烙印暗屏漂移保護模式。
- **記憶體壓力模擬**：提供 OOM 安全的分段記憶體配置（`+16 MB / +64 MB / +128 MB`），即時顯示堆積與系統可用記憶體變化，支援手動釋放並於離開應用時自動回收。
- **快取空間佔用**：於應用程式私有快取目錄中依檔位產生可控佔位檔案（`+50 MB / +200 MB / +500 MB`），內建 100 MB 可用空間安全底線保護，並支援一鍵全部清除。

---

### 8. SensorLab (`:feature:sensorlab`)

整合硬體感測器監測、指南針水平儀與 GNSS 衛星定位狀態的診斷面板，便於快速確認裝置感測器與定位能力。

#### 功能

- **全感測器清單與即時波形**：自動列舉裝置所有硬體感測器（加速度、陀螺儀、磁力計、光線、氣壓、距離等），點擊即可展開即時數值與捲動波形曲線。
- **指南針與氣泡水平儀**：依加速度計與磁力計即時計算方位角與俯仰/翻滾傾角，提供直覺的指標羅盤與雙軸氣泡水平儀。
- **GNSS 定位與衛星狀態**：按需手動開啟 GPS/GNSS 監測，即時顯示經緯度、海拔、精度、速度、首次定位耗時（TTFF）及可見/參與解算衛星數。

---

### 9. LanBridge (`:feature:lanbridge`)

內建輕量 HTTP 服務的區域網路文字與檔案快傳工具，無需傳輸線或額外桌面軟體，手機與電腦處於同一區域網路即可快速互傳。

#### 功能

- **一鍵本機 HTTP 服務**：自動偵測區域網路 IP 並啟動本機服務，支援選用 4 位 PIN 碼存取驗證，兼顧便利與暫時傳輸安全。
- **雙向剪貼簿同步**：電腦瀏覽器開啟服務網址後，即可與手機即時互傳文字、連結或除錯日誌並支援一鍵複製。
- **串流檔案互傳與管理**：網頁端支援拖曳大檔串流上傳、下載與刪除；手機端支援選取本機檔案分享、直接開啟已接收檔案並檢視即時傳輸紀錄。

---

### 10. NotifLog (`:feature:notiflog`)

專為推播排查與通知歸檔設計的輕量通知歷史紀錄器，協助驗證訊息送達、通知頻道設定與文案呈現。

#### 功能

- **即時擷取與持久化保存**：於背景紀錄最近 300 筆系統通知完整資訊，包含來源套件名、應用名稱、標題、內容、Channel ID、通知分類與接收時間戳。
- **權限狀態引導**：清楚顯示系統「通知存取權」開啟狀態，並提供一鍵跳轉系統授權設定頁的快捷入口。
- **篩選搜尋與報告匯出**：支援依應用程式篩選與關鍵字即時搜尋，可複製單筆通知內容或將全部紀錄匯出為純文字或 JSON。

---

### 11. DevCodec (`:feature:devcodec`)

完全離線、零權限的開發者編解碼與資料格式化工具箱，滿足研發與串接現場常見的資料處理需求。

#### 功能

- **Base64 與 URL 編解碼**：支援標準 Base64 與 URL-Safe Base64 雙向轉換，以及 URL 百分比編碼與解碼，輸入即即時輸出結果。
- **多演算法雜湊計算**：即時計算輸入文字的 **MD5 / SHA-1 / SHA-256 / SHA-512** 摘要值，支援大小寫切換與一鍵複製。
- **JWT 權杖解析**：完全離線解析 JWT 的 Header 與 Payload 明文 JSON，並自動檢核 `iat`、`exp`、`nbf` 時間聲明與過期狀態。
- **時間戳與 UUID 工具**：提供即時時鐘、Unix 秒/毫秒時間戳與日期時間雙向轉換，以及 UUID v4 批次產生。
- **JSON 格式化與驗證**：純本機執行 JSON 美化縮排、單行壓縮，於語法錯誤時提供精確的行列位置提示。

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
