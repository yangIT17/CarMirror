package top.eiyooooo.easycontrol.app.car

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import top.eiyooooo.easycontrol.app.MainActivity
import top.eiyooooo.easycontrol.app.R
import top.eiyooooo.easycontrol.app.SetActivity
import top.eiyooooo.easycontrol.app.adb.AdbMdns
import top.eiyooooo.easycontrol.app.client.view.EmbedSlot
import top.eiyooooo.easycontrol.app.entity.Device
import top.eiyooooo.easycontrol.app.helper.PublicTools
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** 新界面的配色：深色底，绿色点缀（和设计稿一致） */
object CarColors {
  val Ground = Color(0xFF0E1013)
  val Dock = Color(0xFF15171B)
  val Card = Color(0xFF15171B)
  val Card2 = Color(0xFF1F2329)
  val Chip = Color(0xFF24272D)
  val Line = Color(0xFF2A2D33)
  val Text = Color(0xFFE8EAED)
  val TextDim = Color(0xFFA9AEB6)
  val Accent = Color(0xFF3DD68C)
  val OnAccent = Color(0xFF0B1A12)
  val Danger = Color(0xFFFF6B6B)
  val Toolbar = Color(0xEB1C1D21)
  val Handle = Color(0xB3FFFFFF)
  private val tiles = listOf(
    Color(0xFF12A594), Color(0xFFE5484D), Color(0xFF30A46C), Color(0xFF3E63DD),
    Color(0xFF8E4EC6), Color(0xFFE5701A), Color(0xFF0B84E0), Color(0xFF5B6271)
  )

  // 图标还没加载出来时的占位底色，按包名固定一种颜色
  fun tile(pkg: String): Color = tiles[(pkg.hashCode() and 0x7fffffff) % tiles.size]
}

@Composable
fun CarApp(c: CarController, activity: Activity) {
  BackHandler {
    when (c.screen) {
      Screen.App -> c.goHome()
      Screen.Home -> activity.moveTaskToBack(true)
      Screen.Connect -> if (c.device != null) c.goHome() else activity.moveTaskToBack(true)
    }
  }
  Box(Modifier.fillMaxSize().background(CarColors.Ground)) {
    if (c.screen == Screen.Connect) {
      ConnectScreen(c, activity)
    } else {
      Row(Modifier.fillMaxSize()) {
        Dock(c)
        Box(Modifier.weight(1f).fillMaxHeight()) {
          if (c.screen == Screen.App) AppScreen(c, activity) else HomeScreen(c, activity)
        }
      }
      // 主屏幕 / 应用页面的提示条，3 秒后消失
      if (c.message.isNotEmpty()) {
        LaunchedEffect(c.message) {
          delay(3000)
          c.message = ""
        }
        Text(
          c.message,
          color = CarColors.Text,
          fontSize = 16.sp,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 28.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CarColors.Toolbar)
            .padding(horizontal = 22.dp, vertical = 12.dp)
        )
      }
    }
  }
}

// ---------------- 通用小组件 ----------------

@Composable
fun AppIcon(pkg: String, label: String, icon: ImageBitmap?, size: Int, radius: Int) {
  Box(
    Modifier.size(size.dp).clip(RoundedCornerShape(radius.dp)).background(if (icon == null) CarColors.tile(pkg) else Color.Transparent),
    contentAlignment = Alignment.Center
  ) {
    if (icon != null) {
      Image(bitmap = icon, contentDescription = label, modifier = Modifier.fillMaxSize())
    } else {
      Text(label.take(1), color = Color.White, fontSize = (size * 0.4f).sp, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun RoundIconButton(icon: Int, description: String, size: Int = 44, background: Color = Color(0x1AFFFFFF), tint: Color = Color.White, onClick: () -> Unit) {
  Box(
    Modifier.size(size.dp).clip(CircleShape).background(background).clickable(onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Image(
      painter = painterResource(icon),
      contentDescription = description,
      colorFilter = ColorFilter.tint(tint),
      modifier = Modifier.size((size * 0.45f).dp)
    )
  }
}

private fun nowText(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

// ---------------- 左侧竖栏 ----------------

@Composable
fun Dock(c: CarController) {
  var time by remember { mutableStateOf(nowText()) }
  LaunchedEffect(Unit) {
    while (true) {
      time = nowText()
      delay(5000)
    }
  }
  Column(
    Modifier.width(112.dp).fillMaxHeight().background(CarColors.Dock).padding(vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp)
  ) {
    Text(time, color = CarColors.Text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
    Box(Modifier.width(56.dp).height(1.dp).background(CarColors.Line))
    // 正在运行的应用（最多 4 个），点一下切过去
    for (r in c.running.take(4)) {
      val active = c.screen == Screen.App && c.current === r
      Box(
        Modifier
          .size(70.dp)
          .then(if (active) Modifier.border(3.dp, CarColors.Accent, RoundedCornerShape(21.dp)) else Modifier)
          .clip(RoundedCornerShape(21.dp))
          .clickable { c.switchTo(r) },
        contentAlignment = Alignment.Center
      ) {
        AppIcon(r.app.pkg, r.app.label, c.icons[r.app.pkg], 60, 17)
      }
    }
    Spacer(Modifier.weight(1f))
    RoundIconButton(R.drawable.ic_apps, "主屏幕", size = 64, background = CarColors.Chip, tint = if (c.screen == Screen.Home) CarColors.Accent else CarColors.Text) {
      c.goHome()
    }
  }
}

// ---------------- 主屏幕：手机应用图标 ----------------

@Composable
fun HomeScreen(c: CarController, activity: Activity) {
  Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
      Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF1C1F24)).clickable { c.screen = Screen.Connect }.padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(CarColors.Accent))
        Text((c.device?.name ?: "手机") + " · 已连接", color = CarColors.Text, fontSize = 16.sp)
      }
      RoundIconButton(R.drawable.ic_settings, "设置", background = Color(0xFF1C1F24)) {
        activity.startActivity(Intent(activity, SetActivity::class.java))
      }
    }

    if (c.apps.isEmpty()) {
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("正在读取手机上的应用…", color = CarColors.TextDim, fontSize = 18.sp)
      }
      return@Column
    }

    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
      // 屏幕小时缩小图标，保证每一行的图标和名字都完整显示
      val dotsHeight = 24f
      val gridHeight = maxHeight.value - dotsHeight
      val rows = max(1, min(3, (gridHeight / 120f).toInt()))
      val cellHeight = gridHeight / rows
      val iconSize = (cellHeight - 52f).coerceIn(48f, 104f).toInt()
      val cols = max(3, min(6, (maxWidth.value / max(150f, iconSize + 60f)).toInt()))
      val perPage = cols * rows
      val pages = (c.apps.size + perPage - 1) / perPage
      val pagerState = rememberPagerState(pageCount = { pages })
      Column(Modifier.fillMaxSize()) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
          val items = c.apps.drop(page * perPage).take(perPage)
          Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            for (row in 0 until rows) {
              Row(Modifier.fillMaxWidth()) {
                for (col in 0 until cols) {
                  val index = row * cols + col
                  Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (index < items.size) AppTile(c, items[index], iconSize)
                  }
                }
              }
            }
          }
        }
        if (pages > 1) {
          Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            for (i in 0 until pages) {
              val selected = i == pagerState.currentPage
              Box(Modifier.width(if (selected) 24.dp else 8.dp).height(8.dp).clip(CircleShape).background(if (selected) CarColors.Text else Color(0xFF4A4E56)))
            }
          }
        }
      }
    }
  }
}

@Composable
fun AppTile(c: CarController, app: PhoneApp, iconSize: Int) {
  Column(
    Modifier.width((iconSize + 46).dp).clip(RoundedCornerShape(20.dp)).clickable { c.open(app) }.padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    AppIcon(app.pkg, app.label, c.icons[app.pkg], iconSize, iconSize * 27 / 100)
    Text(app.label, color = CarColors.Text, fontSize = if (iconSize < 80) 14.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
  }
}

// ---------------- 应用页面：手机画面嵌在右边 ----------------

private fun hasOverlayPermission(activity: Activity): Boolean =
  Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(activity)

@Composable
fun AppScreen(c: CarController, activity: Activity) {
  val r = c.current ?: return
  var toolbar by remember { mutableStateOf(false) }
  LaunchedEffect(toolbar) {
    if (toolbar) {
      delay(4000)
      toolbar = false
    }
  }
  Box(Modifier.fillMaxSize().background(Color.Black)) {
    key(r) {
      AndroidView(
        factory = { ctx -> EmbedSlot(ctx).apply { setListener { cv -> c.onSlotDetached(cv) } } },
        modifier = Modifier.fillMaxSize(),
        onRelease = { slot -> slot.release() },
        update = { slot ->
          val cv = if (r.loading) null else r.client?.clientView
          if (cv != null && slot.clientView !== cv) {
            slot.release()
            slot.attach(cv)
          }
        }
      )
    }

    if (r.loading) {
      Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        AppIcon(r.app.pkg, r.app.label, c.icons[r.app.pkg], 96, 26)
        CircularProgressIndicator(color = CarColors.Accent, modifier = Modifier.size(36.dp))
        Text("正在打开 ${r.app.label}…", color = CarColors.TextDim, fontSize = 18.sp)
      }
    }

    // 顶部小横条：点开是车镜自己的控制条
    Box(
      Modifier.align(Alignment.TopCenter).size(width = 140.dp, height = 34.dp).clickable { toolbar = !toolbar },
      contentAlignment = Alignment.Center
    ) {
      Box(Modifier.size(width = 56.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(CarColors.Handle))
    }
    if (toolbar) {
      Row(
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = 40.dp)
          .clip(RoundedCornerShape(28.dp))
          .background(CarColors.Toolbar)
          .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(28.dp))
          .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        RoundIconButton(R.drawable.caret_left, "返回") {
          r.client?.clientView?.controlPacket?.sendKeyEvent(4, 0, -1)
          toolbar = false
          toolbar = true
        }
        RoundIconButton(R.drawable.ic_split, "分屏") {
          toolbar = false
          r.client?.clientView?.changeToSplit()
        }
        RoundIconButton(R.drawable.ic_window, "变成浮窗") {
          toolbar = false
          if (hasOverlayPermission(activity)) {
            r.client?.clientView?.changeToSmall()
          } else {
            Toast.makeText(activity, "浮窗需要“显示在其他应用上层”权限，请在接下来的页面里打开", Toast.LENGTH_LONG).show()
            activity.startActivity(PublicTools.getOverlayPermissionIntent(activity))
          }
        }
        RoundIconButton(R.drawable.x, "关闭", background = Color(0x33FF6B6B), tint = CarColors.Danger) {
          toolbar = false
          c.close(r)
        }
      }
    }
  }
}

// ---------------- 连接页面 ----------------

@Composable
fun ConnectScreen(c: CarController, activity: Activity) {
  var code by remember { mutableStateOf("") }
  var selected by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(Unit) {
    c.loadSaved()
    c.startSearching()
  }
  Row(Modifier.fillMaxSize().padding(horizontal = 64.dp, vertical = 48.dp), horizontalArrangement = Arrangement.spacedBy(56.dp)) {
    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
      Text("车镜", color = CarColors.Accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
      Text("连接你的手机", color = CarColors.Text, fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
      Text("手机和车机连同一个 Wi-Fi，或者车机连手机热点。第一次需要配对，以后上车自动连接。", color = CarColors.TextDim, fontSize = 17.sp, lineHeight = 27.sp)
      Step(1, "手机打开 设置 → 开发者选项 → 无线调试")
      Step(2, "点“使用配对码配对设备”")
      Step(3, "在右边输入手机上显示的 6 位配对码")
      Spacer(Modifier.weight(1f))
      if (c.device != null) {
        Text("← 返回主屏幕", color = CarColors.Text, fontSize = 17.sp, modifier = Modifier.clickable { c.goHome() }.padding(vertical = 8.dp))
      }
      Text(
        "经典界面（数据线连接、手动添加、高级设置） →",
        color = CarColors.Accent,
        fontSize = 17.sp,
        modifier = Modifier.clickable { activity.startActivity(Intent(activity, MainActivity::class.java)) }.padding(vertical = 8.dp)
      )
    }

    Column(
      Modifier
        .width(540.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(28.dp))
        .background(CarColors.Card)
        .verticalScroll(rememberScrollState())
        .padding(28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("附近的手机", color = CarColors.Text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(8.dp).clip(CircleShape).background(CarColors.Accent))
        Text("  正在搜索", color = CarColors.TextDim, fontSize = 15.sp)
      }
      if (c.nearby.isEmpty()) {
        Text("还没找到。请在手机上打开“使用配对码配对设备”，并且和车机在同一网络。", color = CarColors.TextDim, fontSize = 16.sp, lineHeight = 24.sp)
      }
      for (s in c.nearby) {
        val isSelected = selected == s.name || (selected == null && s === c.nearby.firstOrNull())
        NearbyCard(
          service = s,
          selected = isSelected,
          code = code,
          pairing = c.pairing,
          onSelect = { selected = s.name },
          onCode = { value -> code = value.filter { it.isDigit() }.take(6) },
          onPair = { c.pair(s, code) }
        )
      }
      if (c.message.isNotEmpty()) {
        Text(c.message, color = CarColors.TextDim, fontSize = 16.sp, lineHeight = 24.sp)
      }
      if (c.saved.isNotEmpty()) {
        Text("保存的手机", color = CarColors.TextDim, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        for (d in c.saved) SavedRow(d, c)
      }
    }
  }
}

@Composable
private fun Step(number: Int, text: String) {
  Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(CarColors.Card2), contentAlignment = Alignment.Center) {
      Text(number.toString(), color = CarColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
    Text(text, color = CarColors.Text, fontSize = 18.sp)
  }
}

@Composable
private fun NearbyCard(
  service: AdbMdns.Service,
  selected: Boolean,
  code: String,
  pairing: Boolean,
  onSelect: () -> Unit,
  onCode: (String) -> Unit,
  onPair: () -> Unit
) {
  Column(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(CarColors.Card2)
      .then(if (selected) Modifier.border(2.dp, CarColors.Accent, RoundedCornerShape(20.dp)) else Modifier)
      .clickable(onClick = onSelect)
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2A2F36)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_phone_device), contentDescription = null, colorFilter = ColorFilter.tint(CarColors.Text), modifier = Modifier.size(24.dp))
      }
      Column {
        Text("手机 ${service.host}", color = CarColors.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Text("等待输入配对码", color = CarColors.TextDim, fontSize = 14.sp)
      }
    }
    if (selected) {
      CodeInput(code, onCode)
      Box(
        Modifier
          .fillMaxWidth()
          .height(56.dp)
          .clip(RoundedCornerShape(28.dp))
          .background(if (pairing) CarColors.Chip else CarColors.Accent)
          .clickable(enabled = !pairing, onClick = onPair),
        contentAlignment = Alignment.Center
      ) {
        Text(if (pairing) "正在配对…" else "配对并连接", color = if (pairing) CarColors.TextDim else CarColors.OnAccent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

// 6 个格子的配对码输入框
@Composable
private fun CodeInput(code: String, onCode: (String) -> Unit) {
  BasicTextField(
    value = code,
    onValueChange = onCode,
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    textStyle = TextStyle(color = Color.Transparent),
    decorationBox = { inner ->
      Box {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          for (i in 0 until 6) {
            Box(
              Modifier
                .weight(1f)
                .height(60.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CarColors.Ground)
                .then(if (i == code.length) Modifier.border(2.dp, CarColors.Accent, RoundedCornerShape(14.dp)) else Modifier),
              contentAlignment = Alignment.Center
            ) {
              Text(code.getOrNull(i)?.toString() ?: "", color = CarColors.Text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }
        Box(Modifier.alpha(0f)) { inner() }
      }
    }
  )
}

@Composable
private fun SavedRow(d: Device, c: CarController) {
  val isCurrent = c.device?.uuid == d.uuid
  Row(
    Modifier
      .fillMaxWidth()
      .height(64.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(CarColors.Card2)
      .clickable(enabled = !c.connecting) { if (isCurrent) c.goHome() else c.connect(d) }
      .padding(horizontal = 20.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(d.name ?: d.address ?: "手机", color = CarColors.Text, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
      when {
        isCurrent -> "已连接"
        c.connecting -> "…"
        else -> "点击连接"
      },
      color = CarColors.Accent,
      fontSize = 15.sp
    )
  }
}
