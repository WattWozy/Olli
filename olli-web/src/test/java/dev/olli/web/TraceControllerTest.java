package dev.olli.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.bootstrap.OlliProject;
import dev.olli.web.bootstrap.OlliWebApplication;
import java.nio.file.Path;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest(classes = OlliWebApplication.class)
@ContextConfiguration(initializers = TraceControllerTest.Project.class)
@AutoConfigureMockMvc
class TraceControllerTest {

    static final class Project implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            new OlliProject(Path.of("src/test/resources/project")).initialize(context);
        }
    }

    private static final String BILLING = "code:shop.MonthlyBillingUseCase";

    @Autowired
    private MockMvc mvc;

    private MockHttpServletResponse get(String url, String... headers) throws Exception {
        var request = MockMvcRequestBuilders.get(java.net.URI.create(url));
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        return response;
    }

    private Document page(String url, String... headers) throws Exception {
        return Jsoup.parse(get(url, headers).getContentAsString());
    }

    private static List<String> titles(Document page, String column) {
        return page.select("#list-" + column + " .title").eachText();
    }

    @Test
    void showsThreeColumnsWithSearchListAndDetail() throws Exception {
        Document page = page("/");

        assertThat(page.select(".column h2").eachText()).containsExactly("Spec", "Tests", "Code");
        for (String column : List.of("spec", "test", "code")) {
            assertThat(page.select("#column-" + column + " > *").eachAttr("data-part"))
                    .containsExactly("search", "list", "detail");
        }
        assertThat(titles(page, "spec")).hasSize(5);
        assertThat(titles(page, "test")).contains("Late fee on overdue invoices", "Invoice table", "Forgotten");
        assertThat(titles(page, "code")).containsExactly("Monthly billing", "Send reminder");
    }

    @Test
    void showsTitleFirstThenTheIdAndAHealthBadge() throws Exception {
        Document page = page("/");
        var late = page.getElementById("item-spec-INV-001");

        assertThat(late.text()).isEqualTo("● Late fee on overdue invoices INV-001");
        assertThat(late.selectFirst(".id").text()).isEqualTo("INV-001");
        assertThat(page.select("#item-spec-INV-003 .badge").text()).isEqualTo("○");
        assertThat(page.select("#item-spec-INV-002 .badge").text()).isEqualTo("▲");
        assertThat(page.select("#item-spec-INV-002 .badge").attr("aria-label")).isEqualTo("problem");
        assertThat(page.getElementById("item-code-shop.MonthlyBillingUseCase").text()).contains("→ 3 specs");
        assertThat(page.getElementById("item-code-shop.SendReminderUseCase").text()).contains("→ 1 spec")
                .doesNotContain("1 specs");
    }

    @Test
    void selectingAUseCaseFiltersTheOtherColumns() throws Exception {
        Document page = page("/?select=" + BILLING);

        assertThat(titles(page, "spec")).containsExactly(
                "Disputed invoices wait", "Late fee on overdue invoices", "Paid invoices are left alone");
        assertThat(titles(page, "test")).containsExactly("Late fee on overdue invoices", "Paid invoices");
        assertThat(titles(page, "code")).hasSize(2);
        assertThat(page.select("#list-code [aria-current=true] .title").text()).isEqualTo("Monthly billing");
        assertThat(page.select("#detail-code .source").text()).contains("public final class MonthlyBillingUseCase");
    }

    @Test
    void selectingASpecShowsTheWholeUseCaseAndTheTest() throws Exception {
        Document page = page("/?select=spec:INV-004");

        assertThat(titles(page, "test")).containsExactly("Reminder");
        assertThat(page.select("#detail-test .cases").text()).contains("Sends one reminder");
        assertThat(page.select("#detail-code .source li")).hasSize(13);
        assertThat(page.select("#detail-spec").text()).contains("it falls due").contains("workshop");
    }

    @Test
    void linksExtendTheSelection() throws Exception {
        Document page = page("/?select=" + BILLING + "&specs=paid");

        assertThat(page.getElementById("item-spec-INV-002").attr("href"))
                .isEqualTo("/?select=" + BILLING + "&select=spec:INV-002&specs=paid");
        assertThat(page.selectFirst("#clear a").attr("href")).isEqualTo("/?specs=paid");
    }

    @Test
    void searchesEachColumn() throws Exception {
        assertThat(titles(page("/?specs=settled"), "spec"))
                .containsExactly("Paid invoices are left alone", "Paid invoices get their fees back");
        assertThat(titles(page("/?tests=once%20paid"), "test")).containsExactly("Paid invoices");
        assertThat(titles(page("/?code=remindCustomer"), "code")).containsExactly("Send reminder");
        Document none = page("/?specs=unicorn");
        assertThat(titles(none, "spec")).isEmpty();
        assertThat(none.select("#list-spec").text()).contains("No specs match");
        assertThat(none.select("#search-spec").val()).isEqualTo("unicorn");
    }

    @Test
    void escapesProjectText() throws Exception {
        String html = get("/?select=spec:INV-004&specs=%22%3E%3Cscript%3E").getContentAsString();

        assertThat(html).contains("is &lt;b&gt;due&lt;/b&gt;").doesNotContain("<b>due").doesNotContain("\"><script>");
    }

    @Test
    void htmxRequestsGetOnlyTheChangingParts() throws Exception {
        MockHttpServletResponse response = get("/?select=spec:INV-001", "HX-Request", "true");
        String html = response.getContentAsString();

        assertThat(html).contains("id=\"list-test\"").contains("id=\"detail-code\"").contains("id=\"path\"")
                .doesNotContain("<html").doesNotContain("id=\"drawer\"").doesNotContain("id=\"search-spec\"");
        assertThat(response.getHeader("Vary")).contains("HX-Request");
        assertThat(response.getHeader("HX-Replace-Url")).isNull();
    }

    @Test
    void pageUpdatesExactlyThePartsThatTheFragmentContains() throws Exception {
        String[] swapped = page("/").selectFirst("[hx-select-oob]").attr("hx-select-oob").split(",");
        Document fragment = page("/?select=spec:INV-001", "HX-Request", "true");

        assertThat(fragment.body().children().eachAttr("id").stream().map(id -> "#" + id))
                .containsExactlyInAnyOrder(swapped);
    }

    @Test
    void goingBackLoadsAFullPage() throws Exception {
        assertThat(get("/", "HX-Request", "true", "HX-History-Restore-Request", "true").getContentAsString())
                .contains("<html").contains("id=\"drawer\"");
    }

    @Test
    void searchingKeepsTheAddressTidy() throws Exception {
        assertThat(get("/?specs=paid&tests=&code=", "HX-Request", "true", "HX-Trigger", "search-spec")
                .getHeader("HX-Replace-Url")).isEqualTo("/?specs=paid");
    }

    @Test
    void drawerShowsCheckResultsLinkedToTheirItems() throws Exception {
        Document page = page("/");
        var drawer = page.getElementById("drawer");

        assertThat(drawer.tagName()).isEqualTo("details");
        assertThat(drawer.select("summary").text()).contains("Check failed").contains("1 error");
        assertThat(drawer.select("h3").eachText()).containsExactly("Contradictions", "Orphans and links", "Other checks");
        assertThat(drawer.select(".contradictions").text()).contains("INV-005 contradicts INV-002 on invoice.fees");
        assertThat(drawer.select(".contradictions a").eachAttr("href"))
                .containsExactly("/?select=spec:INV-005", "/?select=spec:INV-002");
        assertThat(drawer.select(".orphans").text()).contains("orphan test: shop.ForgottenTest has no spec ID");
    }

    @Test
    void showsWhatIsWrongWithTheSelectedItem() throws Exception {
        assertThat(page("/?select=test:shop.ForgottenTest").select("#detail-test .problems").text())
                .contains("orphan test");
        assertThat(page("/?select=test:shop.InvoiceTableTest").select("#detail-test").text())
                .contains("database mapping");
    }

    @Test
    void aWarningOnAHealthyItemIsNotShownAsAProblem() throws Exception {
        assertThat(page("/?select=" + BILLING).select("#detail-code .notes").hasClass("problems")).isFalse();
        assertThat(page("/?select=" + BILLING).select("#detail-code .notes").text()).contains("linked to draft spec INV-003");
    }

    @Test
    void saysWhenABookmarkedItemIsGone() throws Exception {
        assertThat(page("/?select=spec:INV-999").select("#notice").text()).isEqualTo("INV-999 no longer exists.");
        assertThat(page("/").select("#notice").text()).isEmpty();
    }

    @Test
    void sourceLinesAndStepsAreReadyForLinks() throws Exception {
        Document page = page("/?select=spec:INV-001");

        assertThat(page.select("#detail-spec [data-step]").eachAttr("data-links")).containsExactly("");
        assertThat(page.getElementById("code-line-1").text()).isEqualTo("package shop;");
        assertThat(page.getElementById("test-line-1")).isNotNull();
    }

    @Test
    void servesItsOwnAssets() throws Exception {
        for (String src : page("/").select("script[src]").eachAttr("src")) {
            assertThat(get(src).getContentAsByteArray()).isNotEmpty();
        }
        assertThat(page("/").select("script[src], link[href]").eachAttr("src")).noneMatch(src -> src.startsWith("http"));
        get("/olli.css");
    }
}
