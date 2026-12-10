# 车镜（CarMirror）Windows 编译说明

按下面的步骤，在一台 Windows 电脑上编译出可以装到车机上的 APK。第一次大约需要 30–60 分钟，大部分时间花在下载上。

> 这份代码改完后**还没有实际编译过**。如果编译报错，把 Android Studio 底部 **Build** 窗口里的完整报错文字复制下来，发回给负责改代码的人。

---

## 1. 安装 Android Studio

1. 到 https://developer.android.com/studio 下载最新版 Android Studio，一路默认安装即可。
2. 第一次打开时选 **Standard（标准）** 安装，它会自动下载 Android SDK。
3. **不用另外装 JDK**：Android Studio 自带一个 JDK（JDK 21），本项目可以直接用它编译。

### 网络问题（在国内编译时必读）

编译时要从这些地方下载东西：`services.gradle.org`、`dl.google.com`、`maven.google.com`、`repo.maven.apache.org`、`jitpack.io`。国内经常下载失败或者非常慢。

**最简单的办法是开代理**：Android Studio → `File → Settings → Appearance & Behavior → System Settings → HTTP Proxy`，填上代理地址，点 **Check connection** 测试一下。它会询问是否同时给 Gradle 也设置代理，选 **是**。

## 2. 准备代码

1. 把 `CarMirror.zip` 解压到一个**路径里没有中文和空格**的位置，比如 `D:\CarMirror`。路径带中文时，Gradle 在 Windows 上偶尔会出问题。
2. 解压后的结构大致如下：
   ```
   D:\CarMirror\
     ├─ easycontrol\      ← Android 工程在这里
     ├─ README.md
     ├─ BUILD_WINDOWS.md  ← 就是本文件
     └─ ...
   ```

## 3. 用 Android Studio 打开工程

1. Android Studio → `File → Open`，选择 **`D:\CarMirror\easycontrol`** 文件夹（注意是 `easycontrol`，**不是** `CarMirror`）。
2. 弹出 “Trust project?” 时选 **Trust Project**。
3. 右下角会开始 **Gradle Sync**，第一次会下载 Gradle 8.9 和各种依赖，要等一阵。
4. 如果提示缺少 **Android SDK Platform 34** 或者 **Build-Tools**，点提示里的 **Install** 链接安装即可。
5. 如果弹出提示建议升级 Android Gradle Plugin（“AGP Upgrade Assistant”），**不要升级**，直接关掉。

同步成功的标志是底部没有红色报错，左边的工程树里能看到 `app` 和 `server` 两个模块。

> 从 3.0.0 开始，项目用到了 Kotlin 和 Jetpack Compose，第一次同步要多下载几百 MB 的依赖，会比之前慢一些。

## 4. 编译测试版（debug）

打开 Android Studio 底部的 **Terminal**，当前目录应该就是 `D:\CarMirror\easycontrol`，运行：

```bat
.\gradlew.bat :app:assembleDebug
```

这一步会先自动编译手机端的 server，打包进 app，然后再编译 app。看到 `BUILD SUCCESSFUL` 就是成功了。生成的 APK 在：

```
easycontrol\app\build\outputs\apk\debug\app-debug.apk
```

⚠️ debug 版本用的是**这台电脑专属的调试签名**。如果以后换一台电脑编译，新的 APK 不能直接覆盖安装，需要先在车机上卸载旧版本（设备列表会丢失）。长期使用建议编译下面的正式版。

## 5. 编译正式版（release，推荐）

### 5.1 生成签名文件（只需要做一次）

在 Terminal 里运行（Android Studio 默认安装在下面这个路径；如果装在别的位置，自己改一下路径）：

```bat
"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore carmirror.jks -keyalg RSA -keysize 2048 -validity 36500 -alias carmirror
```

按提示设置密码，姓名、单位这些可以随便填。完成后 `easycontrol` 目录里会出现 `carmirror.jks`。

### 5.2 创建 keystore.properties

在 `D:\CarMirror\easycontrol\` 下新建一个文本文件，命名为 `keystore.properties`（注意扩展名不要是 `.txt`），内容如下：

```properties
storeFile=carmirror.jks
storePassword=你设置的密码
keyAlias=carmirror
keyPassword=你设置的密码
```

### 5.3 编译

```bat
.\gradlew.bat :app:assembleRelease
```

生成的 APK 在：

```
easycontrol\app\build\outputs\apk\release\app-release.apk
```

### ⚠️ 一定要备份签名文件

**`carmirror.jks` 和密码一定要备份好**（网盘、U 盘都可以）。以后所有更新都必须用同一个签名文件编译，否则新版本没法覆盖安装旧版本。另外，这两个文件**不要上传到 GitHub**，`.gitignore` 里已经把它们排除了。

## 6. 安装到车机

把 APK 拷到 U 盘，在车机的文件管理器里点开安装。或者如果车机能连 ADB，直接运行：

```bat
adb install -r app-release.apk
```

## 7. 发布到 GitHub 之前

1. 打开 `easycontrol\gradle.properties`，把 `carmirror.projectUrl` 改成你自己的仓库地址，比如 `https://github.com/你的用户名/CarMirror`。软件“关于”页面里的链接会用到这个地址。
2. 每次发布新版本时，把 `easycontrol\app\build.gradle` 里的 `versionCode` 加 1（比如 20000 → 20001），同时修改 `versionName`。
3. 仓库推到 GitHub 以后，每次 push 到 `main` 分支，GitHub Actions 都会自动编译一个 debug 版本（在仓库的 **Actions** 页面下载）。

## 常见问题

| 报错 / 现象 | 解决办法 |
|---|---|
| 一直卡在 `Downloading https://services.gradle.org/...` 或者依赖下载超时 | 网络问题，参照第 1 步设置代理 |
| `Could not resolve com.github.MuntashirAkon:...` | `jitpack.io` 访问不了，同样是网络问题，设置代理 |
| `Unsupported class file major version` 或者 JDK 版本相关的报错 | `File → Settings → Build, Execution, Deployment → Build Tools → Gradle`，把 **Gradle JDK** 选成 Android Studio 自带的 `jbr-21` 或者任意 JDK 17 |
| `SDK location not found` | 用 Android Studio 打开一次工程，它会自动生成 `local.properties` |
| `resource raw/easycontrol_server not found` | 手动先运行 `.\gradlew.bat :server:copyRelease`，然后再编译 app |
| 车机上安装时提示“签名不一致”或者 `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | 签名和已安装的版本不同。先卸载旧版本再安装 |
| 其他报错 | 复制 Build 窗口里的**完整**报错文字，发回给负责改代码的人 |
