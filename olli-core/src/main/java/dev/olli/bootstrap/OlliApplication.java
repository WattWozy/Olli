package dev.olli.bootstrap;

import dev.olli.adapter.cli.CliArguments;
import dev.olli.adapter.cli.CliArguments.Format;
import dev.olli.adapter.cli.CliRunner;
import dev.olli.adapter.report.ConsoleReportSink;
import dev.olli.adapter.report.JsonReportSink;
import dev.olli.application.CheckProject;
import dev.olli.application.CoverProject;
import dev.olli.application.ModelRouter;
import dev.olli.application.MutateProject;
import dev.olli.application.RedFirst;
import dev.olli.application.port.out.ReportSink;
import java.io.PrintStream;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** Every command except {@code serve}. */
public final class OlliApplication {

    private OlliApplication() {
    }

    /** @return 0 if all is well, 1 if the check failed or nothing was found, 2 if Olli could not run */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        return Problems.explain(err, CliRunner.PROBLEM, () -> {
            CliArguments arguments = CliArguments.parse(args);
            try (ConfigurableApplicationContext context = start(new OlliProject(arguments.project()))) {
                ReportSink reports = arguments.format() == Format.JSON
                        ? new JsonReportSink(out) : new ConsoleReportSink(out);
                return new CliRunner(context.getBean(CheckProject.class),
                        context.getBeanProvider(CoverProject.class)::getObject,
                        context.getBeanProvider(RedFirst.class)::getObject,
                        context.getBeanProvider(MutateProject.class)::getObject, context.getBean(ModelRouter.class),
                        reports, err).run(arguments);
            }
        });
    }

    private static ConfigurableApplicationContext start(OlliProject project) {
        return new SpringApplicationBuilder(OlliConfiguration.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .properties("logging.level.root=OFF")
                .initializers(project)
                .run();
    }
}
