package top.eiyooooo.easycontrol.app.client.view;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.util.Pair;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import top.eiyooooo.easycontrol.app.databinding.ActivitySplitBinding;
import top.eiyooooo.easycontrol.app.entity.AppData;
import top.eiyooooo.easycontrol.app.helper.PublicTools;

/**
 * 分屏页面：占满车机屏幕，左右各放一个手机画面（通常是两个流转出来的应用）。
 * - 拖动中间的分隔条调整左右大小，松手后手机端的虚拟屏会按新的比例重新调整，画面铺满
 * - 点一下分隔条交换左右
 * - 每一侧顶部有小横条，点开是这一侧的工具栏（返回 / 主页 / 最近任务 / 全屏 / 变回浮窗 / 关闭）
 */
public class SplitActivity extends Activity {
  private static SplitActivity instance;
  private static boolean starting = false;
  private static final List<ClientView> pending = new ArrayList<>();

  private ActivitySplitBinding split;
  private final ClientView[] slots = new ClientView[2];
  private float leftRatio = 0.5f;
  private boolean leaving = false;

  // 把一个画面放进分屏：分屏页面已经打开就直接放进去，否则先打开分屏页面
  public static void add(ClientView clientView) {
    if (instance != null && !instance.isFinishing()) {
      instance.attach(clientView);
      return;
    }
    synchronized (pending) {
      if (!pending.contains(clientView)) pending.add(clientView);
    }
    if (starting) return;
    starting = true;
    Intent intent = new Intent(AppData.activity, SplitActivity.class);
    if (!(AppData.activity instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    AppData.activity.startActivity(intent);
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    instance = this;
    starting = false;
    split = ActivitySplitBinding.inflate(getLayoutInflater());
    setContentView(split.getRoot());
    setDivider();
    setSlotButtons(0);
    setSlotButtons(1);
    split.leftSlot.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
      if (r - l != or - ol || b - t != ob - ot) updateSlotSize(0, false);
    });
    split.rightSlot.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
      if (r - l != or - ol || b - t != ob - ot) updateSlotSize(1, false);
    });
    List<ClientView> toAdd;
    synchronized (pending) {
      toAdd = new ArrayList<>(pending);
      pending.clear();
    }
    for (ClientView clientView : toAdd) attach(clientView);
    if (slots[0] == null && slots[1] == null) finish();
  }

  @Override
  protected void onResume() {
    PublicTools.setFullScreen(this);
    super.onResume();
  }

  @Override
  protected void onPause() {
    // 离开分屏页面（比如按了车机的主页键）时，把画面变回浮窗，和全屏模式的行为一致
    if (!isChangingConfigurations() && !leaving) {
      leaving = true;
      for (int i = 0; i < 2; i++) {
        if (slots[i] != null) sendBack(slots[i]);
      }
    }
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    if (instance == this) instance = null;
    super.onDestroy();
  }

  @Override
  public void onBackPressed() {
    leaving = true;
    for (int i = 0; i < 2; i++) {
      if (slots[i] != null) sendBack(slots[i]);
    }
    finish();
  }

  // 放进一个画面：优先放空位，两边都满了就替换右边（被替换的变回浮窗）
  private void attach(ClientView clientView) {
    if (slots[0] == clientView || slots[1] == clientView) return;
    int index = slots[0] == null ? 0 : 1;
    if (slots[index] != null) sendBack(slots[index]);
    clientView.hide(false);
    ViewGroup parent = (ViewGroup) clientView.textureView.getParent();
    if (parent != null) parent.removeView(clientView.textureView);
    slots[index] = clientView;
    clientView.setSplitView(this);
    clientView.viewMode = 4;
    slot(index).addView(clientView.textureView, 0, new FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    empty(index).setVisibility(View.GONE);
    handle(index).setVisibility(View.VISIBLE);
    slot(index).post(() -> updateSlotSize(index, true));
  }

  // 画面离开分屏（变回浮窗 / 全屏 / 关闭）时由 ClientView.hide() 调用
  public void detach(ClientView clientView) {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      AppData.uiHandler.post(() -> detach(clientView));
      return;
    }
    for (int i = 0; i < 2; i++) {
      if (slots[i] != clientView) continue;
      slot(i).removeView(clientView.textureView);
      slots[i] = null;
      clientView.setSplitView(null);
      empty(i).setVisibility(View.VISIBLE);
      handle(i).setVisibility(View.GONE);
      toolbar(i).setVisibility(View.GONE);
    }
    if (slots[0] == null && slots[1] == null && !isFinishing()) {
      leaving = true;
      finish();
    }
  }

  // 把画面送回浮窗；如果设置了“总是全屏”（没有浮窗），就送回全屏
  private static void sendBack(ClientView clientView) {
    clientView.changeToSmall();
    if (clientView.viewMode == 4) clientView.changeToFull();
  }

  // 按格子大小重新计算画面大小；resizeRemote 为 true 时，同时让手机端的虚拟屏改成这个比例（只对应用流转有效）
  private void updateSlotSize(int index, boolean resizeRemote) {
    ClientView clientView = slots[index];
    if (clientView == null) return;
    int width = slot(index).getWidth();
    int height = slot(index).getHeight();
    if (width == 0 || height == 0) return;
    clientView.updateMaxSize(new Pair<>(width, height));
    if (resizeRemote && clientView.mode == 1) clientView.changeSize((float) width / (float) height);
  }

  private void applyRatio() {
    LinearLayout.LayoutParams left = (LinearLayout.LayoutParams) split.leftSlot.getLayoutParams();
    LinearLayout.LayoutParams right = (LinearLayout.LayoutParams) split.rightSlot.getLayoutParams();
    left.weight = leftRatio;
    right.weight = 1 - leftRatio;
    split.leftSlot.setLayoutParams(left);
    split.rightSlot.setLayoutParams(right);
  }

  @SuppressLint("ClickableViewAccessibility")
  private void setDivider() {
    final float[] downX = new float[1];
    final boolean[] moved = new boolean[1];
    split.divider.setOnTouchListener((v, event) -> {
      int containerWidth = split.splitContainer.getWidth() - split.divider.getWidth();
      if (containerWidth <= 0) return true;
      switch (event.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          downX[0] = event.getRawX();
          moved[0] = false;
          break;
        case MotionEvent.ACTION_MOVE:
          if (!moved[0] && Math.abs(event.getRawX() - downX[0]) < PublicTools.dp2px(8f)) break;
          moved[0] = true;
          int[] location = new int[2];
          split.splitContainer.getLocationOnScreen(location);
          float x = event.getRawX() - location[0] - split.divider.getWidth() / 2f;
          leftRatio = Math.max(0.25f, Math.min(0.75f, x / containerWidth));
          applyRatio();
          break;
        case MotionEvent.ACTION_UP:
          if (moved[0]) {
            // 松手后再调整手机端的虚拟屏，避免拖动时频繁调整
            split.splitContainer.post(() -> {
              updateSlotSize(0, true);
              updateSlotSize(1, true);
            });
          } else swap();
          break;
        default:
          break;
      }
      return true;
    });
  }

  // 交换左右
  private void swap() {
    ClientView left = slots[0];
    ClientView right = slots[1];
    if (left != null) slot(0).removeView(left.textureView);
    if (right != null) slot(1).removeView(right.textureView);
    slots[0] = right;
    slots[1] = left;
    for (int i = 0; i < 2; i++) {
      if (slots[i] != null) {
        slot(i).addView(slots[i].textureView, 0, new FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
      }
      empty(i).setVisibility(slots[i] == null ? View.VISIBLE : View.GONE);
      handle(i).setVisibility(slots[i] == null ? View.GONE : View.VISIBLE);
      toolbar(i).setVisibility(View.GONE);
    }
    split.splitContainer.post(() -> {
      updateSlotSize(0, true);
      updateSlotSize(1, true);
    });
  }

  private void setSlotButtons(int index) {
    handle(index).setOnClickListener(v -> toggleToolbar(index));
    View[] buttons = index == 0
      ? new View[]{split.leftBack, split.leftHome, split.leftRecents, split.leftFull, split.leftWindow, split.leftClose}
      : new View[]{split.rightBack, split.rightHome, split.rightRecents, split.rightFull, split.rightWindow, split.rightClose};
    buttons[0].setOnClickListener(v -> sendKey(index, 4));
    buttons[1].setOnClickListener(v -> sendKey(index, 3));
    buttons[2].setOnClickListener(v -> sendKey(index, 187));
    buttons[3].setOnClickListener(v -> {
      ClientView clientView = slots[index];
      if (clientView != null) clientView.changeToFull();
    });
    buttons[4].setOnClickListener(v -> {
      ClientView clientView = slots[index];
      if (clientView != null) sendBack(clientView);
    });
    buttons[5].setOnClickListener(v -> {
      ClientView clientView = slots[index];
      if (clientView != null) clientView.onClose.run();
    });
  }

  private void sendKey(int index, int keyCode) {
    ClientView clientView = slots[index];
    if (clientView != null) clientView.controlPacket.sendKeyEvent(keyCode, 0, -1);
    toolbarTimer(index);
  }

  private final Runnable[] hideToolbar = new Runnable[2];

  private void toggleToolbar(int index) {
    View toolbar = toolbar(index);
    if (toolbar.getVisibility() == View.VISIBLE) {
      toolbar.setVisibility(View.GONE);
      return;
    }
    toolbar.setAlpha(0f);
    toolbar.setVisibility(View.VISIBLE);
    toolbar.animate().alpha(1f).setDuration(150).start();
    toolbarTimer(index);
  }

  // 工具栏 4 秒没操作就自动隐藏
  private void toolbarTimer(int index) {
    View toolbar = toolbar(index);
    if (hideToolbar[index] != null) toolbar.removeCallbacks(hideToolbar[index]);
    hideToolbar[index] = () -> toolbar.setVisibility(View.GONE);
    toolbar.postDelayed(hideToolbar[index], 4000);
  }

  private FrameLayout slot(int index) {
    return index == 0 ? split.leftSlot : split.rightSlot;
  }

  private TextView empty(int index) {
    return index == 0 ? split.leftEmpty : split.rightEmpty;
  }

  private View handle(int index) {
    return index == 0 ? split.leftHandle : split.rightHandle;
  }

  private View toolbar(int index) {
    return index == 0 ? split.leftToolbar : split.rightToolbar;
  }
}
