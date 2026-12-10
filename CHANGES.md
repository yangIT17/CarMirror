# 相对上游的修改

上游：易控车机版（Easycontrol_For_Car）V1.6.10，https://github.com/eiyooooo/Easycontrol_For_Car

## 2.2.0

- **新增左右分屏**：在浮窗工具栏点“分屏”按钮，应用会放进占满车机屏幕的分屏页面
  - 拖动中间的分隔条调整左右大小（25%～75%）。松手后手机端的虚拟屏会按新比例调整，应用流转的画面能铺满格子
  - 点一下分隔条交换左右
  - 每一侧顶部有小横条，点开是这一侧的工具栏：返回、主页、最近任务、全屏、变回浮窗、关闭
  - 两边都满时再放入新的应用，会替换右边，被替换的变回浮窗；按返回键退出分屏，两个应用都变回浮窗
- **浮窗工具栏重新设计**：深色半透明圆角面板，圆形按钮，触摸区域更大，关闭按钮标红
- 浮窗右下角显示缩放手柄，拖动它可以调整浮窗大小

## 2.1.0

- **Android 11 及以上的手机不再需要 5555 端口**：直接用“无线调试”的加密（TLS）端口连接，用配对证书认证；Android 10 及以下继续用 5555 / USB
- **重做无线配对页面**：自动搜索处于配对状态的手机，只需要输入 6 位配对码；配对成功后自动找到连接端口并添加设备
- 无线调试端口变了（手机重启、重新打开无线调试）时，连接会通过 mDNS 自动找到新端口，并更新保存的地址
- 连接失败时显示具体原因（连不上 / 没配对 / 手机拒绝授权），不再只显示 ADB connect error
- 新增 Conscrypt 依赖，让老车机系统也支持 TLS 1.3
- 配对证书有效期从 1 天改为 10 年；手机“已配对设备”里显示的名字改为 CarMirror-xxxx
- 从配对页面返回主页面时自动刷新设备列表

## 2.0.0

- 应用改名为“车镜 / CarMirror”，applicationId 改为 `io.github.carmirror`，可以和原版同时安装
  - Java 包名（namespace）保持 `top.eiyooooo.easycontrol.app` 不变
- 外部控制广播地址改为 `io.github.carmirror.CONTROL`（跟随 applicationId），避免和原版互相干扰
- 关于页面的链接改为可配置（`gradle.properties` 里的 `carmirror.projectUrl`），并新增指向上游项目的致谢入口
- 构建环境升级：Gradle 8.0 → 8.9，Android Gradle Plugin 8.1.3 → 8.7.3，可以在 JDK 17 / 21（新版 Android Studio 自带）下编译
- 编译 app 时会自动先编译手机端 server 并打包进去，不用再手动执行 `:server:copyRelease`
- 支持通过 `keystore.properties` 配置正式签名
- 修复 GitHub Actions：`upload-artifact@v2` 已经停用，升级到 v4；push 到 main 时自动构建
- 隐私政策改为本项目自己的版本；删除上游的捐赠二维码和旧编译说明
