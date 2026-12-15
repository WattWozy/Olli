package dev.olli.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TitlesTest {

    @ParameterizedTest
    @CsvSource({
            "com.example.LateFeeOnOverdueInvoicesTest, Late fee on overdue invoices",
            "MonthlyBillingUseCase, Monthly billing", "PDFExportTests, PDF export", "a.Outer.Inner, Inner",
            "addsNothingOnDay30, Adds nothing on day30", "adds_a_fee, Adds a fee", "Test, Test", "run, Run"})
    void readsNamesAsSentences(String name, String title) {
        assertThat(Titles.of(name)).isEqualTo(title);
    }
}
