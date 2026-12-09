package top.eiyooooo.easycontrol.app.adb;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 通过 mDNS 自动发现局域网里开启了“无线调试”的手机（Android 11+）。
 * 手机会广播两种服务：配对服务（打开“使用配对码配对设备”时）和连接服务（无线调试开启时）。
 * 注意：这些方法会阻塞几秒，不能在主线程调用。
 */
public final class AdbMdns {
  public static final String TYPE_CONNECT = "_adb-tls-connect._tcp";
  public static final String TYPE_PAIRING = "_adb-tls-pairing._tcp";

  public static final class Service {
    public final String name;
    public final String host;
    public final int port;

    Service(String name, String host, int port) {
      this.name = name;
      this.host = host;
      this.port = port;
    }

    public String address() {
      return host + ":" + port;
    }
  }

  private AdbMdns() {
  }

  public static List<Service> discover(Context context, String type, long timeoutMs) {
    List<Service> result = new ArrayList<>();
    NsdManager nsd = (NsdManager) context.getApplicationContext().getSystemService(Context.NSD_SERVICE);
    if (nsd == null) return result;

    List<NsdServiceInfo> found = Collections.synchronizedList(new ArrayList<>());
    NsdManager.DiscoveryListener listener = new NsdManager.DiscoveryListener() {
      @Override
      public void onStartDiscoveryFailed(String serviceType, int errorCode) {
      }

      @Override
      public void onStopDiscoveryFailed(String serviceType, int errorCode) {
      }

      @Override
      public void onDiscoveryStarted(String serviceType) {
      }

      @Override
      public void onDiscoveryStopped(String serviceType) {
      }

      @Override
      public void onServiceFound(NsdServiceInfo serviceInfo) {
        found.add(serviceInfo);
      }

      @Override
      public void onServiceLost(NsdServiceInfo serviceInfo) {
      }
    };

    try {
      nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener);
    } catch (Exception e) {
      return result;
    }
    try {
      Thread.sleep(timeoutMs);
    } catch (InterruptedException ignored) {
    }
    try {
      nsd.stopServiceDiscovery(listener);
    } catch (Exception ignored) {
    }

    List<NsdServiceInfo> snapshot;
    synchronized (found) {
      snapshot = new ArrayList<>(found);
    }
    Set<String> seen = new HashSet<>();
    // 老版本系统不能同时解析多个服务，所以逐个解析
    for (NsdServiceInfo info : snapshot) {
      if (!seen.add(info.getServiceName())) continue;
      CountDownLatch latch = new CountDownLatch(1);
      try {
        nsd.resolveService(info, new NsdManager.ResolveListener() {
          @Override
          public void onResolveFailed(NsdServiceInfo serviceInfo, int errorCode) {
            latch.countDown();
          }

          @Override
          public void onServiceResolved(NsdServiceInfo serviceInfo) {
            InetAddress host = serviceInfo.getHost();
            if (host instanceof Inet4Address) {
              synchronized (result) {
                result.add(new Service(serviceInfo.getServiceName(), host.getHostAddress(), serviceInfo.getPort()));
              }
            }
            latch.countDown();
          }
        });
        latch.await(3, TimeUnit.SECONDS);
      } catch (Exception ignored) {
      }
    }
    synchronized (result) {
      return new ArrayList<>(result);
    }
  }

  /**
   * 根据 IP 找到这台手机当前的无线调试端口（端口每次开关无线调试都会变化）。
   * 连接本机（127.0.0.1）时，如果只找到一台设备就用它的端口。
   */
  public static Service findConnectService(Context context, String ip) {
    List<Service> services = discover(context, TYPE_CONNECT, 2500);
    for (Service service : services) {
      if (service.host.equals(ip)) return service;
    }
    boolean loopback = "127.0.0.1".equals(ip) || "localhost".equalsIgnoreCase(ip);
    if (loopback && services.size() == 1) return services.get(0);
    return null;
  }
}
