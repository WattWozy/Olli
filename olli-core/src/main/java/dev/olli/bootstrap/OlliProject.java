package dev.olli.bootstrap;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.FileSystemResource;

/** Points an application context at a managed project and its {@code olli.yaml}. */
public final class OlliProject implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private final ProjectDirectory directory;
    private final Path config;

    /** @throws ConfigurationProblem if the directory has no {@code olli.yaml} */
    public OlliProject(Path directory) {
        this.directory = new ProjectDirectory(directory);
        this.config = this.directory.configFile();
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        try {
            new YamlPropertySourceLoader().load("olli.yaml", new FileSystemResource(config))
                    .forEach(context.getEnvironment().getPropertySources()::addFirst);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ((GenericApplicationContext) context).registerBean(ProjectDirectory.class, () -> directory);
    }
}
