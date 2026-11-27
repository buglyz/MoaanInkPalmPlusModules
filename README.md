# 墨案迷你阅 Plus (Moaan inkPalm Plus) 自研实用模块合集

专为 **墨案迷你阅 Plus（RK3566 / Android 11）** 打造的轻量级开源模块，均在实机 **Magisk v27.0 + LSPosed v1.9.2** 环境下验证通过。

> Root 教程与原厂备份镜像请移步主仓库：[buglyz/MoaanInkPalmPlusRoot](https://github.com/buglyz/MoaanInkPalmPlusRoot)

---

## 包含模块

### 1. `inkpalm-debloat`（Magisk 系统精简冻结模块）
- **源码目录**：[`inkpalm-debloat/`](./inkpalm-debloat)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-debloat-v1.0.zip`
- **功能特性**：
  - 默认安全冻结 18 个冗余系统/预装应用（4 个工厂/老化/压力测试、2 个 OTA 在线升级防误更新、7 个无用打印/屏保/动态壁纸/跟踪、5 个墨案预装商店/云服务/浏览器/WPS Lite/词典）；
  - **核心防呆白名单**：脚本内置保护，拒绝冻结桌面、SystemUI、设置、Magisk、文件选择器等关键组件；
  - **可随时自定义**：编辑 `/data/adb/modules/inkpalm_debloat/freeze_list.txt`（`#` 注释行）重启生效，日志保存在同目录 `freeze.log`；
  - **卸载自动一键恢复**：在 Magisk 中卸载本模块并重启，`uninstall.sh` 自动将清单内所有应用全部解冻恢复。

---

### 2. `moaan-offline-readtime`（LSPosed 墨案原厂桌面离线阅读时间模块）
- **源码目录**：[`moaan-offline-readtime/`](./moaan-offline-readtime)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `MoanOfflineReadTime-v1.2.apk`
- **适用作用域**：`com.moan.launcher.epd305`（墨案默认桌面）
- **解决痛点**：墨案原厂桌面首页的阅读时间与详情页强依赖联网和云端接口，断网时归零且点击提示“没有联网”。
- **功能特性**：
  1. **完全离线实时统计**：拦截 `Launcher.getMainViewReadTime()`，直接通过 Android 原生 `UsageStatsManager`（按墨案 `ReadAppList.xml` 阅读器白名单）精确统计今日及近 30 天阅读时长，每次返回桌面自动实时刷新；
  2. **圆环百分比改为中文阅读时间**：不足 1 小时显示 `X分钟`，满 1 小时自动调整字号显示 `X小时X分钟`（次日清零自动恢复大字号），圆环进度条仍按每日 30 分钟目标正常填充；
  3. **离线打开阅读数据详情页**：放行点击时间卡片的断网/未登录拦截（带滑屏防误触），断网时直接在详情页 WebView 中渲染**纯黑白高对比离线统计报表**（今日总时长、目标完成度、今日各阅读器分项明细、近 7 天每日柱状统计）；联网且已登录时仍保留原厂在线页面；
  4. **性能友好**：历史 30 天达标天数按自然日缓存，单次 IPC 查询，返回桌面零卡顿。

### 3. `inkpalm-zram`（Magisk 1GB LZ4 ZRAM 内存优化模块）
- **源码目录**：[`inkpalm-zram/`](./inkpalm-zram)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-zram-v1.0.zip`
- **解决痛点**：墨案迷你阅 Plus 原厂 2GB RAM 默认未开启 ZRAM（`Swap: 0`），多开微信读书 / KOReader / 浏览器极易杀后台。
- **功能特性**：
  - 开机自动启用 **1024 MB `lz4` 压缩交换内存**（实测兼容 Magisk BusyBox `swapon`）；
  - 配合 2GB 机型推荐 VM 参数（`vm.page-cluster=0`、`vm.swappiness=100`、`vm.vfs_cache_pressure=80`）；
  - 禁用或卸载本模块重启即恢复原厂状态，运行日志见 `/data/adb/modules/inkpalm_zram/zram.log`。

### 4. `inkpalm-weread-boost`（Magisk 微信读书开机自启与加速模块）
- **源码目录**：[`inkpalm-weread-boost/`](./inkpalm-weread-boost)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-weread-boost-v1.0.zip`
- **功能特性**：
  - 开机桌面就绪后自动拉起微信读书墨水屏版（`com.tencent.weread.eink/com.tencent.weread.LauncherActivity`）；
  - 自动保持 Doze 电池优化白名单，配合 `cmd package compile -m speed -f com.tencent.weread.eink` 显著提升冷启动与驻留体验；
  - 在 Magisk 中禁用或卸载重启即可一键关闭自启。

### 5. `inkpalm-power-saver`（Magisk 深度待机省电与息屏清后台模块）
- **源码目录**：[`inkpalm-power-saver/`](./inkpalm-power-saver)
- **成品下载**：前往 [Releases](https://github.com/buglyz/MoaanInkPalmPlusModules/releases) 下载 `inkpalm-power-saver-v1.0.zip`
- **功能特性**：
  - 关闭墨案默认开启的 4 项冗余后台持久化调试日志（`moanlog` / `kernel_log` / `logcat` / `logpersistd`），减少闪存损耗与耗电；
  - 优化 Doze 休眠参数（息屏 1 分钟轻度 Doze，5 分钟深度 Doze）；
  - 息屏持续满 **3 分钟** 自动清理非白名单第三方后台（默认白名单 `keep_list.txt` 保护微信读书、KOReader、多看、Fcitx5、翻页动画、Magisk、LSPosed 等），并强制进入深度休眠；
  - 卸载本模块重启后自动恢复原厂 Doze 配置。

---

## 安装说明

1. **精简冻结模块 / ZRAM 内存优化模块**：Magisk -> 模块 -> 从本地安装 -> 选择 `inkpalm-debloat-v1.0.zip` / `inkpalm-zram-v1.0.zip` -> 重启。
2. **离线阅读时间模块**：
   - 在 Magisk 中开启 Zygisk 并刷入 `LSPosed-v1.9.2-7024-zygisk-release.zip` 重启；
   - 安装 `MoanOfflineReadTime-v1.2.apk`；
   - 在 LSPosed 管理器 -> 模块 -> 启用「墨案离线阅读时间」（自动勾选 `com.moan.launcher.epd305`）；
   - 重启设备或 `su -c "pkill -f com.moan.launcher.epd305"` 重载桌面即生效。
