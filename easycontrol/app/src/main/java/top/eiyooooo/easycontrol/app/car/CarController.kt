package top.eiyooooo.easycontrol.app.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import top.eiyooooo.easycontrol.app.adb.Adb
import top.eiyooooo.easycontrol.app.adb.AdbMdns
import top.eiyooooo.easycontrol.app.adb.AdbPairManager
import top.eiyooooo.easycontrol.app.client.Client
import top.eiyooooo.easycontrol.app.client.ClientHost
import top.eiyooooo.easycontrol.app.client.view.ClientView
import top.eiyooooo.easycontrol.app.entity.AppData
import top.eiyooooo.easycontrol.app.entity.Device
import java.io.File
import java.io.FileOutputStream
import java.text.Collator
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

/** 手机上的一个应用 */
data class PhoneApp(val label: String, val pkg: String)

/** 已经打开（正在投屏）的应用 */
class RunningApp(val app: PhoneApp) {
  var client: Client? by mutableStateOf(null)
  var loading by mutableStateOf(true)
}

enum class Screen { Connect, Home, App }

/**
 * 新界面的全部状态和操作。底层仍然是原来的 Adb / Client，这里只负责组织流程：
 * 连接手机 → 读取应用列表和图标 → 点图标在虚拟屏上打开应用 → 画面嵌在界面里显示。
 */
class CarController(private val context: Context) : ClientHost {
  var screen by mutableStateOf(Screen.Connect)
  var device by mutableStateOf<Device?>(null)
  var connecting by mutableStateOf(false)
  var message by mutableStateOf("")
  var pairing by mutableStateOf(false)

  val apps = mutableStateListOf<PhoneApp>()
  val icons = mutableStateMapOf<String, ImageBitmap>()
  val running = mutableStateListOf<RunningApp>()
  var current by mutableStateOf<RunningApp?>(null)

  val nearby = mutableStateListOf<AdbMdns.Service>()
  val saved = mutableStateListOf<Device>()

  // 发给手机端服务的请求不能同时进行，全部放到这一个线程里排队
  private val io = Executors.newSingleThreadExecutor()
  private val prefs = context.getSharedPreferences("car", Context.MODE_PRIVATE)
  @Volatile private var searching = false
  // 正在打开应用时暂停加载图标，把和手机的通道让给打开应用的请求
  @Volatile private var openingCount = 0

  private fun ui(block: () -> Unit) {
    AppData.uiHandler.post(block)
  }

  // ---------- 启动 ----------

  fun start() {
    loadSaved()
    val lastUuid = prefs.getString("last_device", null)
    val last = saved.firstOrNull { it.uuid == lastUuid }
    if (last != null) connect(last) else startSearching()
  }

  fun loadSaved() {
    saved.clear()
    saved.addAll(AppData.dbHelper.getAll().filter { it.isNormalDevice })
  }

  // ---------- 搜索附近处于“配对码”状态的手机 ----------

  fun startSearching() {
    if (searching) return
    searching = true
    Thread {
      while (searching) {
        val found = AdbMdns.discover(context, AdbMdns.TYPE_PAIRING, 3000)
        ui {
          nearby.clear()
          nearby.addAll(found)
        }
      }
    }.start()
  }

  fun stopSearching() {
    searching = false
  }

  // ---------- 配对 ----------

  fun pair(service: AdbMdns.Service, code: String) {
    if (pairing) return
    if (code.length != 6) {
      message = "请输入 6 位配对码"
      return
    }
    pairing = true
    message = "正在配对…"
    Thread {
      try {
        AdbPairManager.ensure().pair(service.host, service.port, code)
      } catch (e: Exception) {
        ui {
          pairing = false
          message = "配对失败：请检查配对码，以及手机上的配对码弹窗是否还在"
        }
        return@Thread
      }
      ui { message = "配对成功，正在查找手机…" }
      var search: AdbMdns.Service? = null
      for (i in 0 until 3) {
        search = AdbMdns.findConnectService(context, service.host)
        if (search != null) break
      }
      val found = search
      ui {
        pairing = false
        if (found == null) {
          message = "配对成功，但没找到手机的无线调试端口。请确认手机的无线调试还开着，然后点下面保存的手机连接"
          loadSaved()
          return@ui
        }
        val target = saveDevice(service.host, "${service.host}:${found.port}")
        loadSaved()
        connect(target)
      }
    }.start()
  }

  // 同一个 IP 只保留一台设备，已存在就更新端口
  private fun saveDevice(ip: String, address: String): Device {
    for (d in AppData.dbHelper.getAll()) {
      if (d.isNormalDevice && d.address != null && d.address.startsWith("$ip:")) {
        d.address = address
        AppData.dbHelper.update(d)
        return d
      }
    }
    val d = Device.getDefaultDevice(UUID.randomUUID().toString(), Device.TYPE_NORMAL)
    d.name = "手机 $ip"
    d.address = address
    d.isAudio = true
    AppData.dbHelper.insert(d)
    return d
  }

  // ---------- 连接手机，读取应用列表 ----------

  fun connect(target: Device) {
    if (connecting) return
    // 换了一台手机：先关掉上一台手机打开的应用
    val old = device
    if (old != null && old.uuid != target.uuid) {
      for (r in running.toList()) r.client?.release(null)
      running.clear()
      current = null
      icons.clear()
    }
    connecting = true
    message = "正在连接 ${target.name}…"
    io.execute {
      try {
        if (Adb.adbMap[target.uuid] == null) {
          Adb.adbMap[target.uuid] = Adb(target.uuid, target.address, AppData.keyPair)
        }
        val list = loadApps(target)
        ui {
          connecting = false
          message = ""
          device = target
          apps.clear()
          apps.addAll(list)
          prefs.edit().putString("last_device", target.uuid).apply()
          stopSearching()
          screen = Screen.Home
        }
        loadIcons(target, list)
      } catch (e: Exception) {
        Adb.adbMap.remove(target.uuid)
        ui {
          connecting = false
          message = "连接失败：" + (e.message ?: "未知错误")
          screen = Screen.Connect
          startSearching()
        }
      }
    }
  }

  // 手机返回的格式：包名<!@r@!>应用名<!@r@!>…，每个应用之间用 <!@n@!> 分隔
  private fun loadApps(target: Device): List<PhoneApp> {
    // 优先只读桌面上能看到的应用；读不到（比如手机端服务太旧）就退回读全部用户应用
    var output = try {
      Adb.getStringResponseFromServer(target, "getLauncherApps")
    } catch (e: Exception) {
      ""
    }
    if (!output.contains("<!@r@!>")) output = Adb.getStringResponseFromServer(target, "getAllAppInfo", "app_type=1")
    val result = LinkedHashMap<String, PhoneApp>()
    for (info in output.split("<!@n@!>")) {
      val parts = info.split("<!@r@!>")
      if (parts.size < 2) continue
      val pkg = parts[0].trim()
      if (pkg.isEmpty() || pkg == context.packageName) continue
      val label = parts[1].trim().ifEmpty { pkg }
      result[pkg] = PhoneApp(label, pkg)
    }
    // 按应用名排序，中文按拼音
    val collator = Collator.getInstance(Locale.CHINA)
    return result.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
  }

  // 图标缓存在车机本地，第二次打开就很快
  private fun loadIcons(target: Device, list: List<PhoneApp>) {
    val dir = File(context.filesDir, "icons")
    dir.mkdirs()
    for (app in list) {
      io.execute {
        if (device?.uuid != target.uuid) return@execute
        var waited = 0
        while (openingCount > 0 && waited < 20000) {
          Thread.sleep(200)
          waited += 200
        }
        val file = File(dir, app.pkg + ".png")
        val cached: Bitmap? = if (file.isFile) BitmapFactory.decodeFile(file.path) else null
        val bitmap: Bitmap? = cached ?: fetchIcon(target, app.pkg, file)
        val image = bitmap?.asImageBitmap()
        if (image != null) ui { icons[app.pkg] = image }
      }
    }
  }

  private fun fetchIcon(target: Device, pkg: String, file: File): Bitmap? {
    return try {
      val remote: Bitmap? = Adb.getRemoteIconByDevice(target, pkg)
      if (remote != null) {
        FileOutputStream(file).use { out -> remote.compress(Bitmap.CompressFormat.PNG, 100, out) }
      }
      remote
    } catch (e: Exception) {
      null
    }
  }

  fun disconnect() {
    for (r in running.toList()) r.client?.release(null)
    running.clear()
    current = null
    device = null
    apps.clear()
    prefs.edit().remove("last_device").apply()
    loadSaved()
    screen = Screen.Connect
    startSearching()
  }

  // ---------- 打开 / 切换 / 关闭应用 ----------

  fun open(app: PhoneApp) {
    val existing = running.firstOrNull { it.app.pkg == app.pkg }
    if (existing != null) {
      current = existing
      screen = Screen.App
      return
    }
    val d = device ?: return
    val copy = Device(d.uuid, d.type)
    Device.copyDevice(d, copy)
    copy.specified_app = app.pkg
    val r = RunningApp(app)
    running.add(0, r)
    current = r
    screen = Screen.App
    openingCount++
    Client.pendingHost = this
    r.client = Client(copy, null, 1)
  }

  fun switchTo(r: RunningApp) {
    current = r
    screen = Screen.App
  }

  fun goHome() {
    if (device != null) screen = Screen.Home
  }

  fun close(r: RunningApp) {
    val client = r.client
    if (client != null) client.release(null) else removeRunning(r)
  }

  private fun removeRunning(r: RunningApp) {
    running.remove(r)
    if (current === r) {
      current = null
      if (screen == Screen.App) screen = Screen.Home
    }
  }

  // 画面离开了界面里的容器（变成浮窗 / 分屏 / 全屏）：回到主屏幕
  fun onSlotDetached(clientView: ClientView) {
    val r = running.firstOrNull { it.client?.clientView === clientView } ?: return
    if (current === r && screen == Screen.App) screen = Screen.Home
  }

  override fun onClientReady(client: Client) {
    val r = running.firstOrNull { it.client === client } ?: return
    if (r.loading) openingCount = maxOf(0, openingCount - 1)
    r.loading = false
  }

  override fun onClientReleased(client: Client) {
    val r = running.firstOrNull { it.client === client } ?: return
    if (r.loading) {
      openingCount = maxOf(0, openingCount - 1)
      message = "打开 ${r.app.label} 失败，请再试一次。如果一直失败，可以在经典界面里查看日志"
    }
    removeRunning(r)
  }

  fun shutdown() {
    stopSearching()
    io.shutdownNow()
  }
}
