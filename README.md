# CarDesk 車機桌面 · Android Car Launcher

> 自己寫的安卓車機桌面（Launcher），**不是**改別人的 APK。純 Java + 系統 API，零第三方函式庫、零 native 程式碼，整個 APK 只有 **45 KB**。

一個 APK 通吃 **Android 6 ~ 17** 與 **arm64-v8a / armeabi-v7a / x86 / x86_64**，適合老車機（PX5/MTCD 這類改機 ROM 也行）、安卓車機、平板改裝、電視盒子當桌面用。

![主界面](screenshots/shot_main.png)

## 特色

- 🕒 **超大時鐘 + 日期星期**，永遠一行、字級依欄寬自動縮放（顯示秒數也不會折行），12/24 小時制
- 🔲 **大 App 開啟鍵**：2 列大格子（3~5 欄依螢幕自適應），圖示約佔格子 52%，開車一眼看到、一指就中
- 🎨 **12 套強調色 + 自訂色相滑桿**，拉一下就變成任意顏色，即時生效並記住
- 👆 **長按任何圖示＝更換 App**，直接列出機器上所有 App 讓你挑
- 📄 **左右滑動換頁**，最多 18 格並自動分頁
- 🚗 **底部常駐大鍵**：導航 / 音樂 / 電話 / 收音機 / 全部應用
- 🎵 **媒體卡**：顯示**歌名 / 歌手**（讀系統 MediaSession，需一次性授權通知存取權）＋ 上一首 / 播放暫停 / 下一首
- ☀️ **快捷面板**：亮度、音量、靜音、螢幕常亮
- 📱 **全部應用抽屜**：全螢幕大圖示網格
- 🏠 有 HOME intent-filter，可設為預設桌面，開機直接進這個桌面

## 截圖

| 主界面 | 全部應用 |
| --- | --- |
| ![](screenshots/shot_main.png) | ![](screenshots/shot_drawer.png) |

| 設定（12 色 + 自訂色相） | 長按換 App |
| --- | --- |
| ![](screenshots/shot_settings.png) | ![](screenshots/shot_picker.png) |

| 快捷面板 | 媒體資訊（歌名 / 歌手） |
| --- | --- |
| ![](screenshots/shot_quick.png) | ![](screenshots/shot_media.png) |

## 規格

| 項目 | 內容 |
| --- | --- |
| 套件名 | `com.seanlan.cardesk` |
| 最低版本 | Android 6.0（API 23） |
| 目標版本 | Android 16（API 36），可跑在 Android 17 |
| CPU 架構 | 全架構通用（無 .so，純 dex） |
| APK 大小 | 約 45 KB |
| 簽章 | v1（JAR）+ v2 + v3 三重簽章，老車機 ROM 也認 |
| 第三方依賴 | 無（不用 AndroidX / Gradle） |

## 安裝

```bash
adb install -r CarDesk.apk
```

裝完到「設定 → 應用 → 預設應用 → 桌面」選 **CarDesk 桌面**；沒有這個頁面的話，按一次 Home 鍵，系統跳出選擇框時勾「不再詢問」再選 CarDesk。也可以直接用指令：`adb shell cmd package set-home-activity com.seanlan.cardesk/.MainActivity`。

部分車機有「開機自動啟動 App」設定頁，也可以直接在裡面指定。

### 車機（PX5 / MTCD 等改機 ROM）裝不上時

1. **先卸載舊版**：設定 → 應用程式 → 找 `CarDesk 桌面` → 解除安裝。同包名不同簽章一定會擋。
2. **打開側載開關**：設定 → 安全 → 未知來源 / 「允許安裝非市場應用」，有些車機叫「安裝未知應用」。
3. **確認安裝檔完整**：用檔案管理器複製到車機本機再點，不要直接在 USB 隨身碟上點安裝。
4. 還是失敗時，看提示是哪一種：
   - **解析套件時發生問題** → 檔案傳輸不完整或架構不符（本 APK 全架構通用，通常是傳壞了，重新複製）。
   - **未安裝應用程式 / App not installed** → 多半是簽章衝突或舊版佔位，照第 1、2 步處理。

本專案已同時帶 **v1 + v2 + v3** 三重簽章，並把 minSdk 降到 23，就是為了避開老 ROM 只認 v1 的問題。

## 自己編譯

不需要 Android Studio 工程，也不需要 Gradle，一支 `build.ps1` 搞定（aapt2 → javac → d8 → zipalign → apksigner）。

**需求**

- Windows + PowerShell
- Android SDK：`build-tools;36.0.0`、`platforms;android-36`（預設路徑 `%LOCALAPPDATA%\Android\Sdk`）
- JDK：Android Studio 內建的 JBR，或任何 JDK 11+（改 `build.ps1` 開頭 `$jdk` 變數）

**編譯**

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```

產出 `CarDesk.apk`（已簽名）。第一次執行若沒有 `cardesk.jks`，腳本會自動產生一把；要上架或長期更新請自己換成固定的金鑰。

## 專案結構

```
app/src/main/
├── AndroidManifest.xml
├── java/com/seanlan/cardesk/
│   ├── MainActivity.java   版面組裝：時鐘、格子、底部欄、快捷面板、設定、App 抽屜
│   ├── Ui.java             顏色 / 強調色 / 卡片樣式 / dp 工具，改這裡全桌面變色
│   ├── AppRepo.java        App 清單查詢與預設挑選規則（導航/音樂/電話關鍵字）
│   ├── Tile.java           單顆大按鍵：圖示 + 文字 + 按壓動畫
│   ├── Pager.java          左右翻頁容器（吸附 + 快速輕掃）
│   ├── PageGrid.java       固定欄列的大格子區
│   ├── FlowGrid.java       依寬度自動換行的網格（App 抽屜）
│   ├── BgView.java         背景：深色漸層 + 強調色光暈 + 拉絲紋
│   ├── Overlay.java        全螢幕浮層（抽屜 / 設定 / 選擇器共用）
│   └── AppInfo.java        App 資料結構
└── res/                    主題、圖示、啟動圖
build.ps1                   一鍵編譯腳本
```

## 已知限制

- 媒體卡要顯示歌名／歌手，得先到「設定（右上 ⚙）→ 音樂資訊（歌名／歌手）→ 去授權」開啟 **通知存取權**；沒授權時卡片照常顯示「音樂播放中 / 待機」，不會崩。有些播放器（例如只播影片的 App）不會把資訊放進 MediaSession，這時抓不到歌名。
- 亮度滑桿調的是本桌面的視窗亮度，不是全域背光（全域背光需要 `WRITE_SETTINGS` 特殊權限）。
- 不含小工具（Widget）支援。

## License

[MIT](LICENSE) © Seanlan
