package dev.olli.web.bootstrap;

import dev.olli.bootstrap.OlliConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = "dev.olli.web")
@Import(OlliConfiguration.class)
public class OlliWebApplication {
}
