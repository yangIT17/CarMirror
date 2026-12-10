package top.eiyooooo.easycontrol.app.client.view;

import android.content.Context;
import android.os.Looper;
import android.util.Pair;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import top.eiyooooo.easycontrol.app.entity.AppData;

/**
 * 新界面里放手机画面的容器（Compose 通过 AndroidView 使用它）。
 * 放进来的画面会按容器大小缩放；如果是应用流转（虚拟屏），停止改变大小 0.4 秒后让手机端虚拟屏改成同样的比例，画面就能铺满。
 */
public class EmbedSlot extends FrameLayout {
  public interface Listener {
    void onDetached(ClientView clientView);
  }

  private ClientView clientView;
  private Listener listener;
  private final Runnable resizeRemote = () -> update(true);

  public EmbedSlot(Context context) {
    super(context);
    setBackgroundColor(0xFF000000);
  }

  public void setListener(Listener listener) {
    this.listener = listener;
  }

  public ClientView getClientView() {
    return clientView;
  }

  public void attach(ClientView target) {
    if (target == null || target == clientView) return;
    if (clientView != null) clientView.hide(false);
    target.hide(false);
    ViewGroup parent = (ViewGroup) target.textureView.getParent();
    if (parent != null) parent.removeView(target.textureView);
    clientView = target;
    target.setEmbedSlot(this);
    target.viewMode = 5;
    addView(target.textureView, 0, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    post(() -> update(true));
  }

  // 由 ClientView.hide() 调用（画面变成浮窗 / 全屏 / 分屏 / 关闭时）
  public void detach(ClientView target) {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      AppData.uiHandler.post(() -> detach(target));
      return;
    }
    if (target != clientView) return;
    removeView(target.textureView);
    clientView = null;
    target.setEmbedSlot(null);
    removeCallbacks(resizeRemote);
    if (listener != null) listener.onDetached(target);
  }

  // 只把画面拿出来，不通知 listener（切换到别的应用时用）
  public void release() {
    if (clientView == null) return;
    ClientView target = clientView;
    removeView(target.textureView);
    clientView = null;
    target.setEmbedSlot(null);
    removeCallbacks(resizeRemote);
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    post(() -> update(false));
    removeCallbacks(resizeRemote);
    postDelayed(resizeRemote, 400);
  }

  private void update(boolean resizeRemote) {
    ClientView target = clientView;
    if (target == null) return;
    int width = getWidth();
    int height = getHeight();
    if (width == 0 || height == 0) return;
    target.updateMaxSize(new Pair<>(width, height));
    if (resizeRemote && target.mode == 1) target.changeSize((float) width / (float) height);
  }
}
