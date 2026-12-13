# Find X9 Pro (`PLG110`) 原生硬件遥测与生活量化 App — V2.0 Full 完整版

专为国行 **OPPO Find X9 Pro（`PLG110` / `PLG110_11` · ColorOS 17 / Android 17 API 37 · 内核 `6.12.69-android16-6-4k` · 双卡基带 `M_V3_P10`）** 打造的本地优先（Local-First）、零降级伪造（Zero-Fallback Fabrication）、严格遵循 Apple HIG 的全硬件实时遥测与历史量化分析 App。

## 已完成全部里程碑（Phase 0 → Phase 3）
- **Apple HIG 视觉与交互底座**：亮色（`#F2F2F7`/`#FFFFFF`）+ OLED 纯黑（`#000000`/`#1C1C1E`）手动切换、强制 `tnum` 等宽数字、毛玻璃浮动五标签栏、X 轴线性马达 `PRIMITIVE_TICK` / `PRIMITIVE_CLICK` 触觉反馈、`T1`–`T4` 溯源 BottomSheet。
- **Phase 1 核心真机采集引擎**：
  - 硅碳电池实时功率/温升双轴游标曲线、快充协议识别、单次连续充电库仑积分健康度估算（基准 7500 mAh 典型 / 7290 mAh 额定）。
  - 双卡 5G NR / LTE 基带（RSRP/RSRQ/SINR/PCI）、Wi-Fi 7（802.11be）与实时吞吐率。
  - 五星 GNSS（北斗/GPS/GLONASS/Galileo/QZSS）原始星历与交互式天空图。
  - 三轴 `UNCALIBRATED` IMU 示波器、环境光照与 9 通道私有光谱传感器动态探测绑定、Camera2 四摄光学参数、`UsageEvents` 精确闭合配对时长统计。
- **Phase 2 NDK C++ 原生引擎（`arm64-v8a`）**：
  - UFS 4.1 `O_DIRECT | O_SYNC` 4KB 对齐绕过缓存读写与 4K 随机读 IOPS 实测。
  - `AudioSource.UNPROCESSED` 48kHz 原声 4096 点 Radix-2 FFT + Hann 窗 + IEC 61672 A 计权 + 1/3 倍频程频谱 + YIN 基频检测 + NIOSH 声暴露剂量。
  - ISO 2631 三轴加权振动 RMS 与 VDV 计算。
- **Phase 3 高级分析、规则与导出**：
  - 本地 Room WAL 溯源数据库 + 240 项指标（`M001`–`M240`）完整注册表（严格屏蔽气压计、UWB、卫星短报文）。
  - 6×6 实时 Pearson 相关性矩阵（≥30 组配对样本自动计算）、硬件告警规则引擎（高温/弱 5G/高噪声/冲击）、ColorOS OTA 回归快照对比。
  - 外部计量基准校准中心、CSV / JSON 导出分享与可选局域网实时遥测看板（端口 `8765`，默认关闭）。

## 自动编译 APK（GitHub Actions）
将解压后的工程文件推送至你的 GitHub 仓库主分支，`.github/workflows/build-apk.yml` 会自动安装 NDK/CMake 并编译 `FindX9Pro-Telemetry-V2-Full-APK` 供下载安装。
