package pl.wizytowka.catalog.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.wizytowka.catalog.application.port.in.ManageSizeChartsUseCase;
import pl.wizytowka.catalog.application.view.AdminSizeChartView;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeId;
import pl.wizytowka.shared.adapter.in.web.ApiExceptionHandler;
import pl.wizytowka.shared.adapter.in.web.WebConfig;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminSizeChartController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({WebConfig.class, ApiExceptionHandler.class})
class AdminSizeChartControllerTest {

    static final UUID CATEGORY = UUID.randomUUID();
    static final UUID SIZE = UUID.randomUUID();

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ManageSizeChartsUseCase charts;

    @Test
    @SuppressWarnings("unchecked")
    void createsChartAndReturnsStateAfterCommit() throws Exception {
        when(charts.sizeChart(CategoryId.of(CATEGORY))).thenReturn(Optional.of(new AdminSizeChartView(UUID.randomUUID(),
                CATEGORY, List.of(BodyMeasurement.BUST),
                List.of(new AdminSizeChartView.Row(SIZE, Map.of(BodyMeasurement.BUST,
                        new SizeChart.Range(new BigDecimal("84"), new BigDecimal("88"))))), 0)));

        mvc.perform(put("/api/v1/admin/size-charts/{categoryId}", CATEGORY).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"columns":["BUST","WAIST"],
                                 "rows":[{"sizeId":"%s","values":{"BUST":{"min":84,"max":88},"WAIST":{"min":66}}}]}"""
                                .formatted(SIZE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].values.BUST.min").value(84.0))
                .andExpect(jsonPath("$.version").value(0));

        ArgumentCaptor<Map<SizeId, Map<BodyMeasurement, SizeChart.Range>>> rows = ArgumentCaptor.forClass(Map.class);
        verify(charts).save(eq(CategoryId.of(CATEGORY)), isNull(), eq(List.of(BodyMeasurement.BUST, BodyMeasurement.WAIST)),
                rows.capture());
        assertThat(rows.getValue().get(SizeId.of(SIZE)).get(BodyMeasurement.WAIST).max()).isNull();
    }

    @Test
    void rejectsInvalidRangesAndUnknownMeasurements() throws Exception {
        mvc.perform(put("/api/v1/admin/size-charts/{categoryId}", CATEGORY).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"columns":["BUST"],"rows":[{"sizeId":"%s","values":{"BUST":{"min":90,"max":80}}}]}"""
                                .formatted(SIZE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("catalog.size-chart.range"));
        mvc.perform(put("/api/v1/admin/size-charts/{categoryId}", CATEGORY).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"columns":["NECK"],"rows":[]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/v1/admin/size-charts/{categoryId}", CATEGORY)).andExpect(status().isNoContent());
        verify(charts).delete(CategoryId.of(CATEGORY));
    }
}
