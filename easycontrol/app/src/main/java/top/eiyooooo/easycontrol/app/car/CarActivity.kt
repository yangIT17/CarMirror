package top.eiyooooo.easycontrol.app.car

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import top.eiyooooo.easycontrol.app.entity.AppData
import top.eiyooooo.easycontrol.app.helper.PublicTools

/**
 * 新界面（CarPlay 风格）的入口：连接手机 → 主屏幕（手机应用图标）→ 点图标打开应用。
 * 原来的设备列表界面（MainActivity）仍然保留，从连接页面的“经典界面”进入。
 */
class CarActivity : ComponentActivity() {
  private lateinit var controller: CarController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    AppData.init(this)
    controller = CarController(applicationContext)
    setContent { CarApp(controller, this) }
    controller.start()
  }

  override fun onResume() {
    super.onResume()
    // 经典界面会把 AppData.activity 换成自己，回来时换回
    AppData.activity = this
    PublicTools.setFullScreen(this)
    controller.loadSaved()
  }

  override fun onDestroy() {
    controller.shutdown()
    super.onDestroy()
  }
}
