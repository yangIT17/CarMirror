package top.eiyooooo.easycontrol.app.adb;

import android.annotation.SuppressLint;

import java.net.Socket;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509TrustManager;

/**
 * Android 11+ 无线调试使用 TLS 1.3 连接，客户端用“配对时使用的证书”证明身份。
 * 优先使用 App 自带的 Conscrypt（老车机系统也支持 TLS 1.3），失败时退回系统自带实现。
 */
public final class AdbTls {
  private static final String ALIAS = "adb";

  private AdbTls() {
  }

  public static SSLSocket wrap(Socket raw, String host, int port) throws Exception {
    AdbPairManager manager = AdbPairManager.ensure();
    PrivateKey key = manager.pairPrivateKey();
    X509Certificate cert = manager.pairCertificate();

    SSLContext context = newContext();
    context.init(new KeyManager[]{new FixedKeyManager(key, cert)}, new TrustManager[]{new TrustAllManager()}, new SecureRandom());
    SSLSocket socket = (SSLSocket) context.getSocketFactory().createSocket(raw, host, port, true);
    socket.setUseClientMode(true);
    socket.startHandshake();
    return socket;
  }

  private static SSLContext newContext() throws Exception {
    Provider provider = null;
    try {
      provider = org.conscrypt.Conscrypt.newProvider();
    } catch (Throwable ignored) {
    }
    if (provider != null) {
      try {
        return SSLContext.getInstance("TLSv1.3", provider);
      } catch (Exception ignored) {
      }
    }
    return SSLContext.getInstance("TLSv1.3");
  }

  private static final class FixedKeyManager extends X509ExtendedKeyManager {
    private final PrivateKey key;
    private final X509Certificate cert;

    FixedKeyManager(PrivateKey key, X509Certificate cert) {
      this.key = key;
      this.cert = cert;
    }

    @Override
    public String[] getClientAliases(String keyType, Principal[] issuers) {
      return new String[]{ALIAS};
    }

    @Override
    public String chooseClientAlias(String[] keyType, Principal[] issuers, Socket socket) {
      return ALIAS;
    }

    @Override
    public String chooseEngineClientAlias(String[] keyType, Principal[] issuers, SSLEngine engine) {
      return ALIAS;
    }

    @Override
    public String[] getServerAliases(String keyType, Principal[] issuers) {
      return null;
    }

    @Override
    public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
      return null;
    }

    @Override
    public X509Certificate[] getCertificateChain(String alias) {
      return new X509Certificate[]{cert};
    }

    @Override
    public PrivateKey getPrivateKey(String alias) {
      return key;
    }
  }

  // adbd 使用自签名证书，身份已通过配对确认，这里不校验服务端证书
  @SuppressLint({"CustomX509TrustManager", "TrustAllX509TrustManager"})
  private static final class TrustAllManager implements X509TrustManager {
    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
      return new X509Certificate[0];
    }
  }
}
