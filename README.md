# 车镜（CarMirror）

把安卓手机的屏幕镜像到安卓车机上，并在车机上直接操控手机，还可以把单个手机应用流转到车机。

**手机上不需要安装任何软件**：车机通过 ADB（USB 调试 / 无线调试）连接手机，临时推送一个服务端程序，用来录屏、传音频、注入触摸，断开后不留任何东西。

## ⚠️ 永久免费

**车镜永久免费，不收取任何费用，也不包含广告。** 任何收费的“车镜”都不是本项目发布的，请勿上当。

本项目使用 **GPL-3.0** 许可证：任何人都可以免费使用、修改、再分发。但修改后的版本**必须以同样的 GPL-3.0 许可证公开全部源代码**，任何人都能免费获取。

## 来源与致谢

本项目 fork 自 [易控车机版（Easycontrol_For_Car）](https://github.com/eiyooooo/Easycontrol_For_Car) V1.6.10，作者 eiyooooo，GPL-3.0。
它又基于 [易控（Easycontrol）](https://github.com/mingzhixian/Easycontrol) 和 [scrcpy](https://github.com/Genymobile/scrcpy)。感谢以上项目的作者。

相对上游的修改见 [CHANGES.md](CHANGES.md)。

## 使用要求

- **车机**：基于安卓、可以安装第三方软件
- **手机**：安卓，能打开“开发者选项 → USB 调试 / 无线调试”
  - 部分品牌（如小米 / 红米）还需要打开“USB 调试（安全设置）”，否则无法用车机点击手机

## 快速开始（Android 11 及以上的手机）

1. 手机和车机连同一个 Wi-Fi（或车机连手机热点）
2. 手机打开：设置 → 开发者选项 → 无线调试 → 使用配对码配对设备
3. 车机打开车镜，点主页面右上角的配对按钮，输入手机上显示的 6 位配对码
4. 配对成功后设备会自动添加，回到主页面点它就能连接

Android 10 及以下的手机：用数据线连接车机，或者先用电脑执行 `adb tcpip 5555` 后添加 `手机IP:5555`。

## 使用说明

见 [HOW_TO_USE.md](HOW_TO_USE.md)，软件内“设置 → 使用说明”也可以查看。

## 编译

见 [BUILD_WINDOWS.md](BUILD_WINDOWS.md)。

## 截图

<img src="pic/screenshot/main.webp" width="300px">
<img src="pic/screenshot/small.webp" width="300px">
<img src="pic/screenshot/small_landscape.webp" width="300px">
<img src="pic/screenshot/full.webp" width="300px">
