# Joker盒子（JokerBox）

> **語言 / Language**: [简体中文](../README.md) | [English](./README.en.md) | **繁體中文（台灣）**

專為測試機管理與日常研發除錯打造的 Android 多模組工具箱，採用 Kotlin 與 Jetpack Compose（Material 3）實作。

## 應用程式介紹

**Joker盒子（JokerBox，套件名稱 `com.jerryteam.jokerbox`）** 將 19 項高頻測試與除錯工具整合至單一輕量應用程式中，開箱即用：

- **圖示同源現代介面**：取色自 Joker盒子 圖示的靛藍至寶藍 Material 3 主題配色（搭配青藍、暖金與珊瑚粉點綴），支援淺色/深色模式與選用 Material You 動態配色。
- **高效率檢索與快捷入口**：提供膠囊搜尋列、頂欄一鍵切換雙欄網格 / 單欄清單、分類篩選標籤（「全部 / 裝置檢測 / 網路傳輸 / 開發除錯」）以及「最近使用」快捷啟動列。
- **多語言與本機設定**：內建英文（預設）、簡體中文（中國大陸）與繁體中文（台灣）三語即時切換，支援快取大小統計與一鍵清除、系統權限捷徑及應用程式資訊一鍵匯出。

### 權限說明

本應用程式依最小權限原則宣告必要權限（`IntentLab`、`ScreenTest`、`StressTest`、`DevCodec`、`MediaLab`、`RegexDiff`、`FileHash`、`TestData`、`QrBox` 共 9 個模組無需任何權限）：

| 權限 | 所屬模組 | 說明 |
|---|---|---|
| `INTERNET` | `NetTest`、`LanBridge`、`LanScan`、`WebViewLab` | 執行網路探測、區域網路掃描、H5 除錯、測速與區域網路本機 HTTP 服務（一般權限） |
| `ACCESS_NETWORK_STATE` | `DeviceInfo`、`NetTest`、`LanBridge`、`LanScan` | 讀取網路類型、介面、DNS、閘道、Proxy 及連線能力（一般權限） |
| `SET_WALLPAPER` | `DisplayJ` | 將產生的裝置標籤圖片設為系統桌布（一般權限） |
| `RECEIVE_BOOT_COMPLETED` | `DisplayJ` | 裝置重新開機後自動還原上次設定的桌布與常駐通知（一般權限） |
| `VIBRATE` | `AudioTest` | 驅動震動馬達執行觸感與節奏測試（一般權限） |
| `com.google.android.gms.permission.AD_ID` | `DisplayJ`、`DeviceInfo` | Android 13+ 讀取 Google 廣告識別碼（GAID）（一般權限） |
| `QUERY_ALL_PACKAGES` | `AppInspector` | 列舉裝置已安裝應用程式以分析套件資訊、簽章與權限 |
| `POST_NOTIFICATIONS` | `DisplayJ` | Android 13+ 顯示裝置標籤常駐通知（按需動態申請） |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | `SensorLab` | 取得 GPS/GNSS 即時座標與衛星狀態（僅於手動開啟 GNSS 監測時按需申請） |
| `RECORD_AUDIO` | `AudioTest` | 麥克風即時分貝監測與 3 秒錄音迴環檢測（僅於手動啟動麥克風測試時按需申請） |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | `NotifLog` | 監聽並記錄歷史通知（須由使用者於系統「通知存取權」中手動授權） |

---

## 模組概覽

本專案採用 **`app` 主應用程式 + `core` 共用函式庫 + `feature/*` 19 個獨立功能模組 + `build-logic` 約定外掛** 架構，各功能模組高內聚拆分，最終由 `:app` 統一聚合打包為單一 APK。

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
| `:feature:medialab` | Library (`com.jerryteam.medialab`) | 媒體與相機能力探測：硬解/硬編編解碼器、Widevine DRM 安全等級、HDR 顯示能力與 Camera2 鏡頭規格 |
| `:feature:audiotest` | Library (`com.jerryteam.audiotest`) | 音訊與馬達檢測：左右聲道/掃頻/聽筒外放測試、震動馬達觸感測試與按需麥克風分貝迴環 |
| `:feature:lanscan` | Library (`com.jerryteam.lanscan`) | 區域網路掃描與服務發現：`/24` 子網線上主機並行探測、開發連接埠掃描（高光 5555 ADB）與 mDNS 服務發現 |
| `:feature:webviewlab` | Library (`com.jerryteam.webviewlab`) | 內建 WebView / H5 除錯器：自訂 URL 與 UA 切換、清除 Cookie/儲存空間、即時 Console 日誌與 JS 執行面板 |
| `:feature:regexdiff` | Library (`com.jerryteam.regexdiff`) | 正則除錯與文字比對：即時高光配對與擷取群組、常用正則範本及逐行文字/JSON 差異比對 |
| `:feature:filehash` | Library (`com.jerryteam.filehash`) | 檔案與未安裝 APK 校驗：SAF 串流計算/比對 MD5/SHA 雜湊、未安裝 APK 簽章與清單解析及文字/Hex 預覽 |
| `:feature:testdata` | Library (`com.jerryteam.testdata`) | 測試資料與速貼板：邊界超長字元、多語言/Emoji/特殊字元測試串、模擬資料產生與離線常用速貼庫 |
| `:feature:qrbox` | Library (`com.jerryteam.qrbox`) | 離線 QR Code 工作台：L/M/Q/H 容錯 QR Code 產生（文字/Wi-Fi/名片/DeepLink）、PNG 分享、內容解析與歷史紀錄 |

---

## 模組詳情

### 1. DisplayJ (`:feature:displayj`)

用於標記與批次管理 Android 測試裝置身分的小工具。支援結構化編輯裝置標籤、即時預覽並產生符合螢幕解析度的標籤桌布（可選內嵌 QR Code），同時於鎖定畫面與通知列常駐顯示，方便在多台測試機或裝置農場中一眼辨識並快速擷取裝置識別碼。

#### 功能

- **結構化編輯與快速填入**：區分「主標題（大字突顯）」與「詳細資訊」欄位，提供一鍵插入**機型、Android 版本/API、區域網路 IP、Android ID 與 GAID** 的快捷標籤，省去在測試機上重複手動輸入。
- **即時預覽、樣式排版與本機 QR Code**：頂部提供所見即所得迷你桌布預覽；支援 6 種高對比背景色（深灰/靛藍/翡翠綠/琥珀黃/珊瑚紅/深岩藍）、頂部/置中/底部排版位置（避開鎖定畫面時鐘或主螢幕底欄），並可純本機將標籤文字編碼為**桌布 QR Code** 供掃碼讀取。
- **彈性控制生效目標**：可獨立切換「更新桌布」與「常駐通知列」，桌布支援指定套用至**主螢幕與鎖定畫面 / 僅鎖定畫面 / 僅主螢幕**，依螢幕真實物理解析度繪製避免滑動視差裁切。
- **鎖定畫面常駐通知與快速複製**：常駐通知預設於鎖定畫面公開可見，並直接在通知列提供**「複製標籤」**與**「複製 GAID」**快捷按鈕，下拉即可一鍵複製；裝置重新開機後自動依上次樣式還原常駐通知（桌布由系統持久化保留）。
- **ADB 批次設標自動化**：內建廣播接收入口（`com.jerryteam.jokerbox.ACTION_SET_LABEL` / `ACTION_CLEAR_LABEL`，預設關閉、需於介面手動開啟開關後方可生效），並於介面即時產生可複製的 `adb shell am broadcast` 指令，支援 `--ez append_model / append_os / append_ip / append_gaid true` 批次為多台測試機自動貼標。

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

### 12. MediaLab (`:feature:medialab`)

零權限的裝置影音編解碼、DRM 與相機硬體規格探測工具，適用於播放器相容性測試、串流認證排查與鏡頭規格核對。

#### 功能

- **編解碼器目錄**：列舉裝置所有硬體與軟體影音編解碼器（H.264 / HEVC / AV1 / VP9 / AAC 等），支援依硬解/軟解/視訊/音訊篩選與關鍵字搜尋，並顯示最大支援解析度與影格率上限。
- **Widevine DRM 與 HDR**：查詢 Widevine 安全等級（`L1 / L3`）、系統 ID、演算法與 HDCP 等級，同時顯示螢幕支援的 HDR 類型（HDR10 / HDR10+ / HLG / Dolby Vision）與亮度範圍。
- **Camera2 鏡頭規格**：無需相機權限即可讀取全部前後置及外接鏡頭的 Camera2 硬體等級（`LEGACY / LIMITED / FULL / LEVEL_3`）、感光元件尺寸、最大 JPEG 解析度、焦距、光圈與 OIS 防手震支援，並支援一鍵複製完整報告。

---

### 13. AudioTest (`:feature:audiotest`)

用於驗收裝置揚聲器、聽筒、震動馬達與麥克風的硬體檢測小工具，補足螢幕測試之外的聲學與觸感驗收能力。

#### 功能

- **揚聲器與聽筒測試**：內建純本機正弦波音訊合成器，支援左聲道、右聲道、立體聲切換，提供 `250 Hz` 至 `8000 Hz` 定頻與 `200→4000 Hz` 連續掃頻，並支援外放與聽筒音訊路由切換。
- **震動馬達與觸感**：偵測裝置震動器與振幅調整能力，提供短震、雙脈衝、SOS 節奏、強/中/輕三檔振幅及系統觸感回饋（`CLOCK_TICK / CONFIRM / REJECT / LONG_PRESS`）測試。
- **麥克風分貝與迴環**：按需申請錄音權限後即時監測麥克風 RMS / 峰值 dBFS 並繪製捲動柱狀波形，支援 3 秒記憶體錄音並立即回放，快速完成收音與放音端到端自檢。

---

### 14. LanScan (`:feature:lanscan`)

專為區域網路排查打造的線上裝置掃描、連接埠探測與 mDNS 服務發現工具，便於在測試環境中快速定位同網段裝置與開放服務。

#### 功能

- **子網線上主機掃描**：自動偵測目前 `/24` 區域網段並並行探測所有線上裝置（結合可達性偵測與常見連接埠快探，穿透禁 Ping 主機），即時顯示進度、延遲、主機名稱並高光標示 `5555 (ADB)` 等開放連接埠。
- **批次連接埠探測**：支援從掃描結果一鍵帶入目標主機，內建 16 個常用開發連接埠範本並支援自訂連接埠區間（上限 500），即時列出開放連接埠與服務名稱。
- **mDNS / NSD 服務發現**：基於系統 `NsdManager` 即時發現區域網路內 HTTP、無線 ADB（`_adb-tls-connect._tcp.` / `_adb-tls-pairing._tcp.`）、印表機、投屏與 SSH 服務並解析位址與連接埠。

---

### 15. WebViewLab (`:feature:webviewlab`)

內建於應用程式中的輕量 H5 與 Hybrid 網頁除錯瀏覽器，無需連接電腦即可在實機上快速驗證活動頁、UA 適配與腳本錯誤。

#### 功能

- **可控內嵌瀏覽器**：支援網址列導覽（自動補齊 `https://` 並阻擋不安全本機協定）、上一頁/下一頁/重新整理與載入進度顯示，並支援一鍵開啟 Chrome 遠端除錯（`chrome://inspect`）。
- **UA 切換與快取清除**：內建預設、Android 行動裝置、iOS Safari、桌面 Chrome 與自訂 User-Agent 切換，支援一鍵徹底清除 Cookie、WebStorage 與 WebView 快取。
- **即時 Console 與 JS 執行**：底部可展開控制台即時擷取網頁 `console.log / warn / error` 與載入錯誤，並內建 JS REPL 輸入框與常用快捷運算式（`document.title`、`navigator.userAgent`、`document.cookie`、`localStorage`）。

---

### 16. RegexDiff (`:feature:regexdiff`)

零權限的離線正規表示式除錯器與逐行文字/JSON 差異比對工具，適合現場核對 API 回應資料與驗證正則規則。

#### 功能

- **正則即時高光與擷取群組**：支援 `IgnoreCase / Multiline / DotMatchesAll` 旗標與 8 組常用開發正則範本（電子郵件、URL、IPv4、UUID、SemVer、手機號碼、日期、十六進位色碼），即時高光全部配對結果、列出擷取群組並預覽取代結果。
- **逐行文字與 JSON Diff**：純本機 LCS 行級差異比對引擎，以綠增紅刪清楚標記變更行號與統計數量，支援忽略空白差異、比對前一鍵格式化 JSON 及複製標準 Unified Diff。

---

### 17. FileHash (`:feature:filehash`)

零儲存空間權限的本機檔案校驗與未安裝 APK 解析工具，透過系統 SAF 檔案選擇器安全讀取任意本機檔案。

#### 功能

- **單趟串流多演算法校驗**：一次串流讀取同步計算 **MD5 / SHA-1 / SHA-256 / SHA-512** 摘要並顯示進度，支援貼上預期雜湊值即時呈現相符/不相符核驗狀態。
- **未安裝 APK 分析**：選取 `.apk` 檔案時自動解析套件名稱、應用名稱、版本、Target/Min SDK、申請權限清單與 **MD5 / SHA-1 / SHA-256** 簽章憑證指紋，分析完成後立即清除暫存快取。
- **文字與十六進位預覽**：支援切換檢視檔案開頭 UTF-8 文字內容（前 16 KB）與標準十六進位 Hex Dump（前 4 KB）。

---

### 18. TestData (`:feature:testdata`)

零權限、純離線的邊界測試資料產生器與常用測試片段速貼板，提升表單驗證與回歸測試效率。

#### 功能

- **定長邊界字元產生**：支援 `16 / 64 / 255 / 1024 / 4096` 與自訂長度（最高 20,000 字元），可選 ASCII、中文 CJK、純數字、Emoji/ZWJ 或特殊符號字元集，即時統計字元數與 UTF-8 位元組數。
- **極端測試用例與模擬資料**：內建多語系 RTL、複雜組合 Emoji、零寬空白、跳脫引號、輸入過濾探測字串及數值極值一鍵複製卡片，並提供隨機電子郵件、手機號碼、強密碼、UUID 與模擬使用者 JSON 產生器。
- **離線常用速貼庫**：持久化保存常用測試帳號、網域或指令片段，支援分類標籤、關鍵字搜尋、置頂排序與一鍵複製。

---

### 19. QrBox (`:feature:qrbox`)

零權限的離線 QR Code 產生、匯出分享與內容結構化解析工作台，滿足日常除錯、Wi-Fi 分享與 DeepLink 核驗需求。

#### 功能

- **全等級離線 QR Code 產生**：內建純 Kotlin ISO/IEC 18004 編碼器，支援 **L / M / Q / H** 四檔容錯等級（V1–V12）與 4 種前景色，提供文字/URL、Wi-Fi 設定、MECARD 名片與 DeepLink 範本，即時預覽矩陣尺寸並支援匯出 1024×1024 高清 PNG 分享。
- **QR Code 內容解析器**：貼上任意 QR Code 內容（支援剪貼簿一鍵貼上）即可自動辨識並結構化拆解 `WIFI:`、`MECARD / vCard`、`HTTP / DeepLink`（含查詢參數表與直接啟動）、`mailto / tel / geo` 及 JSON 內容。
- **本機歷史紀錄**：自動管理最多 30 筆已儲存的 QR Code 紀錄，支援一鍵回填編輯、複製內容或刪除。

---

## 建置與測試

```bash
# 建置聚合版 Joker盒子 APK（包含全部 19 項功能）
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
