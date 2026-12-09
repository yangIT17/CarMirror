package top.eiyooooo.easycontrol.app.adb;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;

import javax.net.ssl.SSLSocket;

public class TcpChannel implements AdbChannel {
  private final Socket socket = new Socket();
  private final String host;
  private final int port;
  private SSLSocket sslSocket;
  private InputStream inputStream;
  private OutputStream outputStream;

  public TcpChannel(String host, int port, boolean test) throws IOException {
    this.host = host;
    this.port = port;
    socket.setTcpNoDelay(true);
    socket.connect(new InetSocketAddress(host, port), 5000);
    if (test) socket.setSoTimeout(2200);
    inputStream = socket.getInputStream();
    outputStream = socket.getOutputStream();
  }

  // 收到 STLS 后，把当前连接升级为 TLS（Android 11+ 无线调试端口）
  public void upgradeToTls() throws Exception {
    sslSocket = AdbTls.wrap(socket, host, port);
    inputStream = sslSocket.getInputStream();
    outputStream = sslSocket.getOutputStream();
  }

  public boolean isTls() {
    return sslSocket != null;
  }

  @Override
  public void write(ByteBuffer data) throws IOException {
    outputStream.write(data.array());
  }

  @Override
  public void flush() throws IOException {
    outputStream.flush();
  }

  @Override
  public ByteBuffer read(int size) throws IOException {
    byte[] buffer = new byte[size];
    int bytesRead = 0;
    while (bytesRead < size) {
      int bytesRemaining = size - bytesRead;
      int read = inputStream.read(buffer, bytesRead, bytesRemaining);
      if (read == -1) break;
      bytesRead += read;
    }
    return ByteBuffer.wrap(buffer);
  }

  @Override
  public void close() {
    try {
      if (sslSocket != null) sslSocket.close();
    } catch (Exception ignored) {
    }
    try {
      outputStream.close();
      inputStream.close();
      socket.close();
    } catch (Exception ignored) {
    }
  }
}
