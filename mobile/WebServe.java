import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** 手机版用的小服务器：把 WordFlash 目录挂出来，手机在同一个 Wi-Fi 下就能开。 */
public class WebServe {

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8899;
        Path root = Paths.get(args.length > 1 ? args[1] : ".").toAbsolutePath().normalize();

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", ex -> {
            try {
                String raw = ex.getRequestURI().getPath();
                String path = java.net.URLDecoder.decode(raw, StandardCharsets.UTF_8);
                if (path.equals("/")) path = "/mobile/index.html";
                if (path.endsWith("/")) path = path + "index.html";
                Path file = root.resolve(path.substring(1)).normalize();

                if (!file.startsWith(root) || !Files.isRegularFile(file)) {
                    byte[] msg = "404".getBytes(StandardCharsets.UTF_8);
                    ex.sendResponseHeaders(404, msg.length);
                    try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
                    return;
                }
                long size = Files.size(file);
                ex.getResponseHeaders().set("Content-Type", mime(file.toString()));
                ex.getResponseHeaders().set("Cache-Control", "no-cache");
                ex.sendResponseHeaders(200, size);
                try (OutputStream os = ex.getResponseBody()) {
                    Files.copy(file, os);
                }
            } catch (Exception e) {
                byte[] msg = ("500 " + e).getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(500, msg.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
            }
        });
        server.setExecutor(null);
        server.start();
        System.out.println("serving " + root + " on http://0.0.0.0:" + port + "/");
    }

    private static String mime(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html") || n.endsWith(".htm")) return "text/html; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".txt")) return "text/plain; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}
