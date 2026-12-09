package top.eiyooooo.easycontrol.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;

import java.util.List;
import java.util.UUID;

import top.eiyooooo.easycontrol.app.adb.Adb;
import top.eiyooooo.easycontrol.app.adb.AdbMdns;
import top.eiyooooo.easycontrol.app.adb.AdbPairManager;
import top.eiyooooo.easycontrol.app.databinding.ActivityPairBinding;
import top.eiyooooo.easycontrol.app.entity.AppData;
import top.eiyooooo.easycontrol.app.entity.Device;
import top.eiyooooo.easycontrol.app.helper.PublicTools;

/**
 * 无线配对页面（Android 11+ 手机）。
 * 流程：自动搜索处于“配对码弹窗”的手机 → 用户只输入 6 位配对码 → 配对 → 自动找到无线调试端口 → 自动添加设备。
 */
public class PairActivity extends Activity {
  private ActivityPairBinding pairActivity;
  private volatile boolean alive = true;
  private volatile boolean pairingFound = false;
  private volatile boolean busy = false;

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    PublicTools.setStatusAndNavBar(this);
    PublicTools.setLocale(this);
    pairActivity = ActivityPairBinding.inflate(this.getLayoutInflater());
    setContentView(pairActivity.getRoot());
    pairActivity.backButton.setOnClickListener(v -> finish());

    pairActivity.manualToggle.setOnClickListener(v -> pairActivity.manualPanel.setVisibility(
      pairActivity.manualPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));

    // 准备配对证书（第一次生成需要一点时间）
    new Thread(() -> {
      String name;
      try {
        AdbPairManager.ensure();
        name = AdbPairManager.keyName;
      } catch (Exception e) {
        name = getString(R.string.pair_no_cert);
      }
      String finalName = name;
      runOnUiThread(() -> {
        pairActivity.certName.setText(finalName);
        pairActivity.certRegenerate.setClickable(true);
      });
    }).start();

    pairActivity.runPair.setOnClickListener(v -> runPair());
    pairActivity.runOpenPort.setOnClickListener(v -> runOpenPort());
    pairActivity.certRegenerate.setOnClickListener(v -> {
      pairActivity.certRegenerate.setClickable(false);
      pairActivity.certName.setText(R.string.pair_generating_cert);
      new Thread(() -> {
        String name;
        try {
          AdbPairManager.regenerateKey();
          name = AdbPairManager.keyName;
        } catch (Exception e) {
          name = getString(R.string.pair_no_cert);
        }
        String finalName = name;
        runOnUiThread(() -> {
          pairActivity.certName.setText(finalName);
          pairActivity.certRegenerate.setClickable(true);
        });
      }).start();
    });

    startSearching();
  }

  @Override
  protected void onDestroy() {
    alive = false;
    super.onDestroy();
  }

  // 后台循环搜索处于配对状态的手机，找到后自动填好 IP 和配对端口
  private void startSearching() {
    new Thread(() -> {
      boolean firstRound = true;
      while (alive && !pairingFound) {
        List<AdbMdns.Service> services = AdbMdns.discover(this, AdbMdns.TYPE_PAIRING, 3000);
        if (!alive) return;
        if (!services.isEmpty()) {
          AdbMdns.Service service = services.get(0);
          pairingFound = true;
          runOnUiThread(() -> {
            pairActivity.ip.setText(service.host);
            pairActivity.pairingPort.setText(String.valueOf(service.port));
            pairActivity.pairStatus.setText(getString(R.string.pair_found, service.address()));
            pairActivity.pairingCode.requestFocus();
          });
          return;
        }
        if (firstRound) {
          firstRound = false;
          runOnUiThread(() -> pairActivity.pairStatus.setText(R.string.pair_not_found));
        }
      }
    }).start();
  }

  private void showResult(String text) {
    runOnUiThread(() -> {
      pairActivity.pairResult.setVisibility(View.VISIBLE);
      pairActivity.pairResult.setText(text);
    });
  }

  private void runPair() {
    if (busy) return;
    String ip = String.valueOf(pairActivity.ip.getText()).trim();
    String pairingPort = String.valueOf(pairActivity.pairingPort.getText()).trim();
    String pairingCode = String.valueOf(pairActivity.pairingCode.getText()).trim();
    if (ip.isEmpty() || pairingPort.isEmpty()) {
      showResult(getString(R.string.pair_need_ip));
      pairActivity.manualPanel.setVisibility(View.VISIBLE);
      return;
    }
    if (pairingCode.length() != 6) {
      showResult(getString(R.string.pair_need_code));
      return;
    }
    busy = true;
    pairActivity.runPair.setEnabled(false);
    showResult(getString(R.string.pair_running));
    new Thread(() -> {
      try {
        // 1. 配对
        try {
          AdbPairManager.ensure().pair(ip, Integer.parseInt(pairingPort), pairingCode);
        } catch (Exception e) {
          showResult(getString(R.string.pair_failed_detail));
          return;
        }
        // 2. 找到无线调试（连接）端口
        showResult(getString(R.string.pair_finding_port));
        AdbMdns.Service connect = null;
        for (int i = 0; i < 3 && connect == null && alive; i++) {
          connect = AdbMdns.findConnectService(this, ip);
        }
        if (connect == null) {
          showResult(getString(R.string.pair_no_connect_port));
          return;
        }
        String address = ip + ":" + connect.port;
        // 3. 保存设备，并测试连接
        saveDevice(ip, address);
        try {
          new Adb(address, AppData.keyPair);
          showResult(getString(R.string.pair_added, address));
        } catch (Exception e) {
          showResult(getString(R.string.pair_added_warn, address, e.getMessage()));
        }
      } finally {
        busy = false;
        runOnUiThread(() -> pairActivity.runPair.setEnabled(true));
      }
    }).start();
  }

  // 同一个 IP 的设备只保留一个，已存在就更新端口
  private void saveDevice(String ip, String address) {
    for (Device device : AppData.dbHelper.getAll()) {
      if (device.isNormalDevice() && device.address != null && device.address.startsWith(ip + ":")) {
        device.address = address;
        AppData.dbHelper.update(device);
        return;
      }
    }
    Device device = Device.getDefaultDevice(UUID.randomUUID().toString(), Device.TYPE_NORMAL);
    device.name = getString(R.string.pair_device_name, ip);
    device.address = address;
    AppData.dbHelper.insert(device);
  }

  // 兼容模式：通过无线调试端口打开 5555 端口
  private void runOpenPort() {
    String ip = String.valueOf(pairActivity.ip.getText()).trim();
    String debugPort = String.valueOf(pairActivity.debugPort.getText()).trim();
    pairActivity.openingPort.setText(getString(R.string.pair_legacy) + " …");
    new Thread(() -> {
      boolean ok;
      try {
        if (ip.isEmpty() || debugPort.isEmpty()) throw new Exception();
        AdbPairManager manager = AdbPairManager.ensure();
        manager.connect(ip, Integer.parseInt(debugPort));
        manager.openStream("tcpip:5555");
        manager.disconnect();
        ok = true;
      } catch (Exception e) {
        ok = false;
      }
      String text = getString(R.string.pair_legacy) + " " + getString(ok ? R.string.pair_success : R.string.pair_failed);
      runOnUiThread(() -> pairActivity.openingPort.setText(text));
    }).start();
  }
}
