package vn.cuahangdientu.storeapi;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class StoreApiApplication {
    private static final System.Logger LOGGER =
            System.getLogger(StoreApiApplication.class.getName());

    public static void main(String[] args) {
        ConfigurableApplicationContext context =
                SpringApplication.run(StoreApiApplication.class, args);
        openApiDocs(context);
    }

    private static void openApiDocs(ConfigurableApplicationContext context) {
        int port = context.getEnvironment().getProperty(
                "local.server.port",
                Integer.class,
                context.getEnvironment().getProperty("server.port", Integer.class, 8080)
        );
        String url = "http://localhost:" + port + "/swagger-ui/index.html";

        if (Desktop.isDesktopSupported()) {
            try {
                Desktop desktop = Desktop.getDesktop();
                if (desktop.isSupported(Desktop.Action.BROWSE)) {
                    desktop.browse(URI.create(url));
                    return;
                }
            } catch (IOException | UnsupportedOperationException exception) {
                LOGGER.log(System.Logger.Level.WARNING,
                        "Java Desktop không mở được trình duyệt; dùng trình mở URL của hệ điều hành.",
                        exception);
            }
        }

        try {
            openWithOperatingSystem(url);
            LOGGER.log(System.Logger.Level.INFO, "Đã yêu cầu mở Swagger UI: {0}", url);
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Không thể tự mở trình duyệt. Truy cập: " + url, exception);
        }
    }

    private static void openWithOperatingSystem(String url) throws IOException {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        ProcessBuilder processBuilder;

        if (os.startsWith("windows")) {
            processBuilder = new ProcessBuilder("cmd.exe", "/c", "start", "", url);
        } else if (os.contains("mac")) {
            processBuilder = new ProcessBuilder("open", url);
        } else {
            processBuilder = new ProcessBuilder("xdg-open", url);
        }

        processBuilder.start();
    }
}
