# 轻墨打印（Qingmo Print）

安卓上的“手机直接出纸”工具：不需要电脑、不需要云打印，把 Word / PDF / 图片 / 手写文档
通过 **USB OTG 直连**、**路由器 raw 9100** 或 **局域网 CUPS（NAS）** 打到打印机上。

主要针对兄弟（Brother）代工的 GDI 机型，这类机器不吃 PDF、只认自家光栅指令流，
所以 App 内置了一套光栅编码器（从 brlaser 的协议行为移植，PJL + PCL 1030 raster）。

## 功能

- 导入：Word（.docx）、PDF、图片，或新建文档在手机上直接写
- 编辑：字号、行距、页边距、A4/A5，实时预览分页
- 四种出纸通道
  | 通道 | 说明 | 能读状态 |
  |---|---|---|
  | USB OTG | 手机插线直连，内置光栅编码器 | 是否能识别设备 |
  | 路由器转发 | 打印机 USB 接路由器，走 raw 9100 | 在线/离线 + 面板文字 |
  | 局域网 CUPS | 发给 NAS/旧电脑上的 CUPS 队列，由它驱动出纸 | 空闲/打印中/暂停、队列数、耗材 |
  | 系统打印 | 走 Android 打印框架 | 由系统管理 |
- 打印机实时状态：主界面卡片每 6 秒刷新，状态灯 + 队列任务数 + 耗材余量 + 中文故障原因
- 微信里长按文件 → 其他应用打开 → 选“轻墨打印”，直接进编辑

## 目录

```
src/com/qingmo/print/
  core/      文档解析、排版、PDF 导出、兄弟光栅编码、IPP/CUPS、USB、状态探测
  ui/        首页、编辑器、预览打印、打印机设置、分享接收
  util/      纯代码构建的 UI 小工具（无第三方库）
res/         drawable（矢量图标）、values（字符串/主题）
build.sh     纯 javac + aapt2 的构建脚本，不依赖 Gradle
```

## 构建

只需要 JDK 17 + Android SDK（build-tools 34、platform android-34），不需要 Gradle：

```bash
export JAVA_HOME=/path/to/jdk17
export SDK=/path/to/android-sdk     # 内含 build-tools/34.0.0 与 platforms/android-34
# 按需改 build.sh 顶部的 SDK 路径，然后：
bash build.sh
```

产物是已签名的 `qingmo-print.apk`。首次构建会自动生成 `keystore.jks`
（口令 `qingmo2026`，仅用于本地自签测试，**不要用这个密钥发布正式版**）。

## 已踩过的坑（供参考）

1. 这类 GDI 机型不认 PDF/PostScript，必须发送 PJL + PCL 光栅流，否则出白纸。
2. CUPS 走 brlaser 驱动时，PPD 里 A4 的 `ImageableArea` 若留了左右边距（如 `8 8 587 826`），
   算出来的行宽比机器实际纸宽窄，**每行少几十像素会逐行累积**，打出来整页越往下越歪。
   改成 `0 0 595 842` 后恢复正常。
3. 打印机 PJL 的 `CODE=40000` 不是故障，是“休眠中”，要结合 `ONLINE=TRUE` 判断。
4. CUPS 的 `/printers/<队列>` 若缺 `Allow @LOCAL`，局域网访问一律 403。

## 许可

代码用于学习与自用。**未附加开源许可证**，版权保留；如需商用或二次分发请先联系作者。

## 免责

打印协议实现依赖具体机型行为，不同型号（尤其非兄弟系）可能需要调整。
因使用本软件造成的耗材、纸张或设备问题，作者不承担责任。
