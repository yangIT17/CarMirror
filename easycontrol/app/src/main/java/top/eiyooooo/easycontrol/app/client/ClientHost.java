package top.eiyooooo.easycontrol.app.client;

/**
 * 新界面接管画面显示时用：连接成功后不再自动弹出浮窗 / 全屏，而是交给 host 处理。
 * 用法：在 new Client(...) 之前设置 Client.pendingHost。两个回调都在主线程执行。
 */
public interface ClientHost {
  void onClientReady(Client client);

  void onClientReleased(Client client);
}
