package dev.olli.web.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class OlliTest {

    private static final String EXAMPLE = "../examples/invoicing";

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private Olli.Result olli(String... args) {
        return Olli.run(args, new PrintStream(out, true), new PrintStream(err, true));
    }

    @Test
    void servesTheProjectOnThisMachineOnly() throws Exception {
        try (Olli.Result result = olli("serve", "--project", EXAMPLE, "--port", "0")) {
            assertThat(err.toString()).isEmpty();
            assertThat(result.exitCode()).isEmpty();
            Matcher url = Pattern.compile("http://localhost:\\d+/").matcher(out.toString());
            assertThat(url.find()).isTrue();
            var response = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create(url.group())).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(response.body()).contains("Late fee on overdue invoices");
            assertThat(result.environment("server.address")).isEqualTo("127.0.0.1");
        }
    }

    @Test
    void stillRunsTheOtherCommands() {
        assertThat(olli("check", "--project", EXAMPLE).exitCode()).hasValue(0);
        assertThat(out.toString()).contains("OK: 0 errors");
        assertThat(olli("trace", "INV-999", "--project", EXAMPLE).exitCode()).hasValue(1);
    }

    @Test
    void explainsWhatIsWrong() throws Exception {
        assertProblem("Usage:", "serve", "--port", "many");
        assertProblem("Usage:", "serve", "--port");
        assertProblem("Usage:", "serve", "--colour", "red");
        assertProblem("Usage:", "serve", "--port", "70000");
        assertProblem("olli.yaml not found", "serve", "--project", "src");
        try (ServerSocket busy = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            assertProblem("already in use", "serve", "--project", EXAMPLE, "--port", "" + busy.getLocalPort());
        }
    }

    private void assertProblem(String message, String... args) {
        err.reset();
        assertThat(olli(args).exitCode()).hasValue(2);
        assertThat(err.toString()).contains(message);
    }
}
