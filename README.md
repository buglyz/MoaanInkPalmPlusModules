# 墨案迷你阅 Plus (Moaan inkPalm Plus) 自研实用模块合集

专为 **墨案迷你阅 Plus（RK3566 / Android 11）** 打造的轻量级开源模块，均在实机 **Magisk v27.0 + LSPosed v1.9.2** 环境下验证通过。

> Root 教程与原厂备份镜像请移步主仓库：[buglyz/MoaanInkPalmPlusRoot](https://github.com/buglyz/MoaanInkPalmPlusRoot)

---

## 模块列表（精简三件套）

### 1. `inkpalm-toolkit`（Magisk 三合一系统调优模块 · 推荐必装）
- **源码目录**：[`inkpalm-toolkit/`](./inkpalm-toolkit)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-toolkit-v1.0.zip`
- **整合三大系统调优功能**（通过 `/data/adb/modules/inkpalm_toolkit/config.prop` 独立开关）：
  1. **精简冻结 (`ENABLE_DEBLOAT=1`)**：安全冻结 18 个冗余工厂测试 / OTA 升级 / 无用打印屏保 / 墨案预装应用（内置核心防呆白名单，清单见 `freeze_list.txt`）；
  2. **1GB LZ4 ZRAM 内存优化 (`ENABLE_ZRAM=1`)**：为原厂默认未开启 ZRAM 的 2GB 设备启用 1024 MB `lz4` 压缩交换内存并优化 `vm.page-cluster=0`，改善多开杀后台；
  3. **深度待机省电与息屏清后台 (`ENABLE_POWER_SAVER=1`)**：关闭墨案默认开启的 4 项冗余持久化调试日志（`moanlog` / `kernel_log` / `logcat` / `logpersistd`）、加快进入深度 Doze，并在息屏满 **3 分钟** 后自动清理非白名单第三方后台（白名单 `keep_list.txt` 默认保护微信读书、KOReader、多看、Fcitx5、翻页动画、Magisk、LSPosed 等）。
- **统一日志与一键恢复**：日志位于 `/data/adb/modules/inkpalm_toolkit/toolkit.log`，在 Magisk 卸载本模块重启后自动解冻应用并还原 Doze 配置。

---

### 2. `inkpalm-weread-boost`（Magisk 微信读书开机自启与加速 · 按需选装）
- **源码目录**：[`inkpalm-weread-boost/`](./inkpalm-weread-boost)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-weread-boost-v1.0.zip`
- **功能特性**：
  - 开机等待桌面与用户存储就绪后，自动拉起微信读书墨水屏版（带 `--user 0` 与失败重试机制）；
  - 自动保持 Doze 电池优化白名单，推荐配合 `adb shell cmd package compile -m speed -f com.tencent.weread.eink` 做 ARM64 全量 AOT 编译加速；
  - 禁用或卸载重启即可一键关闭自启。

---

### 3. `moaan-offline-readtime`（LSPosed 墨案原厂桌面离线阅读时间 · 按需选装）
- **源码目录**：[`moaan-offline-readtime/`](./moaan-offline-readtime)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `MoanOfflineReadTime-v2.0.apk`
- **适用作用域**：`com.moan.launcher.epd305`（墨案默认桌面）
- **功能特性**：
  - **离线本地持久化账本**：基于 `UsageStatsManager` 与墨案 `ReadAppList.xml` 白名单实时统计，并将每日阅读时长单调持久化到本地 `SharedPreferences`，突破系统 7~10 天记录清理限制，永久累计达标天数与历史总阅读时长；
  - **跨午夜精准分段**：查询 `UsageEvents` 时前溯 12 小时并按当日 `[00:00, 24:00]` 区间裁剪，跨零点熬夜阅读不再丢失时长；
  - **两行居中大字圆环显示**：隐藏冗余“今日完成”标签并优化圆环垂直居中，超 1 小时自动分两行居中大字显示（上行 `X小时`、下行 `Y分钟`），字号醒目清晰；
  - **本地统计详情页（自定义目标 + 30 天打卡热力图）**：无论是否联网，点击时间卡片一律直接打开高对比黑白本地详情页，支持一键切换每日阅读目标（`30 / 45 / 60 / 90` 分钟）、展示 30 天黑白打卡热力图、累计总时长/达标天数、今日各阅读器明细及近 7 天柱状图。

---

## 安装说明

1. **Magisk 模块**：Magisk -> 模块 -> 从本地安装 -> 选择 `inkpalm-toolkit-v1.0.zip`（以及可选的 `inkpalm-weread-boost-v1.0.zip`）-> 重启。
2. **LSPosed 模块**：Magisk 开启 Zygisk 并刷入 `LSPosed-v1.9.2-7024-zygisk-release.zip` 重启 -> 安装 `MoanOfflineReadTime-v2.0.apk` -> 在 LSPosed 中启用并勾选 `com.moan.launcher.epd305` -> 重启生效。
