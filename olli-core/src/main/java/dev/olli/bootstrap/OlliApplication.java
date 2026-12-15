package dev.olli.bootstrap;

import dev.olli.adapter.cli.CliArguments;
import dev.olli.adapter.cli.CliArguments.Format;
import dev.olli.adapter.cli.CliRunner;
import dev.olli.adapter.cli.UsageException;
import dev.olli.adapter.report.ConsoleReportSink;
import dev.olli.adapter.report.JsonReportSink;
import dev.olli.application.CheckProject;
import dev.olli.application.port.out.ReportSink;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.springframework.beans.BeansException;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.io.FileSystemResource;

@SpringBootApplication
public class OlliApplication {

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    /** @return 0 if all is well, 1 if the check failed or nothing was found, 2 if Olli could not run */
    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            CliArguments arguments = CliArguments.parse(args);
            try (ConfigurableApplicationContext context = start(new ProjectDirectory(arguments.project()))) {
                ReportSink reports = arguments.format() == Format.JSON
                        ? new JsonReportSink(out) : new ConsoleReportSink(out);
                return new CliRunner(context.getBean(CheckProject.class), reports, err).run(arguments);
            }
        } catch (UsageException | ConfigurationProblem | UncheckedIOException e) {
            err.println(e.getMessage());
        } catch (BeansException e) {
            err.println("olli.yaml: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        }
        return CliRunner.PROBLEM;
    }

    private static ConfigurableApplicationContext start(ProjectDirectory project) {
        Path config = project.configFile();
        return new SpringApplicationBuilder(OlliApplication.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .properties("logging.level.root=OFF")
                .initializers(context -> {
                    load(config, context);
                    ((GenericApplicationContext) context).registerBean(ProjectDirectory.class, () -> project);
                })
                .run();
    }

    private static void load(Path config, ConfigurableApplicationContext context) {
        try {
            new YamlPropertySourceLoader().load("olli.yaml", new FileSystemResource(config))
                    .forEach(context.getEnvironment().getPropertySources()::addFirst);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
