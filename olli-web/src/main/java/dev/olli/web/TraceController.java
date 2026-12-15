package dev.olli.web;

import dev.olli.application.port.in.BrowseTrace;
import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.TraceView;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The only page. A browser gets all of it and the project is read again; HTMX gets just the parts that
 * depend on selection and search, from the project as last read (ADR 0030).
 */
@Controller
class TraceController {

    private final BrowseTrace trace;

    TraceController(BrowseTrace trace) {
        this.trace = trace;
    }

    @GetMapping("/")
    String show(@RequestParam(defaultValue = "") List<String> select,
                @RequestParam(defaultValue = "") String specs,
                @RequestParam(defaultValue = "") String tests,
                @RequestParam(defaultValue = "") String code,
                @RequestHeader(name = "HX-Request", defaultValue = "false") boolean htmx,
                @RequestHeader(name = "HX-History-Restore-Request", defaultValue = "false") boolean restore,
                @RequestHeader(name = "HX-Trigger", defaultValue = "") String trigger,
                Model model, HttpServletResponse response) {
        boolean wholePage = !htmx || restore;
        if (wholePage) {
            trace.refresh();
            model.addAttribute("status", trace.status());
            model.addAttribute("only", ViewState.parse(List.of(), "", "", ""));
        }
        ViewState state = ViewState.parse(select, specs, tests, code);
        TraceView view = trace.browse(state.query());
        model.addAttribute("state", state);
        model.addAttribute("missing", view.missing());
        model.addAttribute("columns", List.of(ColumnModel.of(Column.SPEC, view.specs()),
                ColumnModel.of(Column.TEST, view.tests()), ColumnModel.of(Column.CODE, view.code())));

        // The same URL has two representations, so they must not be mixed up in a cache.
        response.addHeader(HttpHeaders.VARY, "HX-Request");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        if (!wholePage && trigger.startsWith("search-")) {
            response.setHeader("HX-Replace-Url", state.url());
        }
        return wholePage ? "page" : "parts";
    }
}
