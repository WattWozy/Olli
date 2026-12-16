package dev.olli.application.port.out;

import dev.olli.application.CheckReport;
import dev.olli.application.CoverReport;
import dev.olli.application.MutationReport;
import dev.olli.application.RedReport;
import dev.olli.application.RoleStatus;
import dev.olli.domain.mutation.UngatedUseCase;
import dev.olli.domain.trace.TraceRow;
import java.util.List;

public interface ReportSink {

    void check(CheckReport report);

    void trace(List<TraceRow> rows);

    void cover(CoverReport report);

    void red(RedReport report);

    void mutate(MutationReport report);

    void models(List<RoleStatus> roles);

    void ungated(List<UngatedUseCase> useCases);
}
