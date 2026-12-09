# 相对上游的修改

上游：易控车机版（Easycontrol_For_Car）V1.6.10，https://github.com/eiyooooo/Easycontrol_For_Car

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
