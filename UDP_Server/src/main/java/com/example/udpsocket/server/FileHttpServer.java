package com.example.udpsocket.server;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public class FileHttpServer {
    private final int port;


    private final File storageDir;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public FileHttpServer(int port, String storagePath) throws IOException {
        this.port = port;
        this.storageDir = new File(storagePath);

        if (!storageDir.exists()) storageDir.mkdirs();

        ServerSocket server = new ServerSocket(port);
        System.out.printf("FileHttpServer listening on " + port + " -> " + storagePath);

        executor.submit(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    executor.submit(() ->handle(s));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        });
    }

    private void handle(Socket socket) {
        try (InputStream in = socket.getInputStream(); OutputStream out = socket.getOutputStream(); BufferedReader br = new BufferedReader(new InputStreamReader(socket.getInputStream()));) {

            String requestLine = br.readLine();
            if (requestLine == null) return;
            String[] rl = requestLine.split(" ");
            if (rl.length < 2) return;

            String method = rl[0];
            String path = rl[1];

            Map<String, String> headers = new HashMap<>();
            String line;
            while (!(line = br.readLine()).isEmpty()) {
                int index = line.indexOf(":");
                if (index > 0)
                    headers.put(line.substring(0, index).trim().toLowerCase(), line.substring(index + 1).trim());
            }

            if ("POST".equalsIgnoreCase(method) && path.startsWith("/upload")) {
                String qs = path.contains("?") ? path.substring(path.indexOf("?") + 1) : "";
                Map<String, String> q = Arrays.stream(qs.split("&")).filter(s -> s.contains("=")).map(s -> s.split("=", 2)).collect(Collectors.toMap(a -> urlDecode(a[0]), a -> urlDecode(a[1])));

                String originalName = q.getOrDefault("name", "file.bin");
                String from = q.getOrDefault("from", "unknown");
                String to = q.getOrDefault("to", "");

                int contentLength = headers.containsKey("Content-Length") ? Integer.parseInt(headers.get("Content-Length")) : -1;

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                if (contentLength > 0) {
                    byte[] buf = new byte[8192];
                    int remaining = contentLength;
                    while (remaining > 0) {
                        int r = in.read(buf, 0, Math.min(buf.length, remaining));
                        if (r == -1) break;
                        baos.write(buf, 0, r);
                        remaining -= r;

                    }
                } else {
                    byte[] buf = new byte[8192];
                    int r;
                    while (in.available() > 0 && (r = in.read(buf)) != -1) {
                        baos.write(buf, 0, r);
                    }
                }
                byte[] data = baos.toByteArray();
                String uuid = UUID.randomUUID().toString();
                File outFile = new File(storageDir, uuid);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(data);
                    fos.flush();
                }
            } else if ("GET".equalsIgnoreCase(method) && path.startsWith("/download")) {
                String id = path.substring("/download/".length());
                File f = new File(storageDir, id);

                if (!f.exists()) {
                    String not = "HTTP/1.1 404 Not Found\r\nContent-Length:0\r\n\r\n";
                    out.write(not.getBytes());
                    out.flush();
                    return;
                }
                String disposition = "attachment; filename=\"" + id + "\"";
                String header = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: " + f.length() + "\r\nContent-Disposition: " + disposition + "\r\n\r\n";
                out.write(header.getBytes());
                try (FileInputStream fis = new FileInputStream(f)) {
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = fis.read(buf)) != -1) out.write(buf, 0, r);
                }
                out.flush();
            } else {
                String resp = "HTTP/1.1 400 Bad Request\r\nContent-Length:0\r\n\r\n";
                out.write(resp.getBytes());
                out.flush();
            }


        } catch (Exception ex) {
            ex.printStackTrace();
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    private static String urlDecode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

}
