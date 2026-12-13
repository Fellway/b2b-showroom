package pl.wizytowka.catalog.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase.DescribeCommand;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.adapter.in.web.ApiExceptionHandler;
import pl.wizytowka.shared.adapter.in.web.WebConfig;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ExternalServiceException;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminProductCopyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({WebConfig.class, ApiExceptionHandler.class})
class AdminProductCopyControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DraftProductCopyUseCase copy;

    @Test
    void tellsWhetherFeatureIsAvailable() throws Exception {
        when(copy.available()).thenReturn(true);
        mvc.perform(get("/api/v1/admin/product-copy")).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void returnsDraftsByLanguageCode() throws Exception {
        UUID category = UUID.randomUUID();
        when(copy.describe(new DescribeCommand("Klara", CategoryId.of(category), "midi, kopertowa", null)))
                .thenReturn(Map.of(CatalogLanguage.PL, new ProductTranslation("Klara", "Opis.", null),
                        CatalogLanguage.EN, new ProductTranslation("Klara", "Description.", null)));

        mvc.perform(post("/api/v1/admin/product-copy/describe").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Klara","categoryId":"%s","keywords":"midi, kopertowa"}""".formatted(category)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translations.pl.description").value("Opis."))
                .andExpect(jsonPath("$.translations.en.description").value("Description."));
    }

    @Test
    void rejectsMissingKeywords() throws Exception {
        mvc.perform(post("/api/v1/admin/product-copy/describe").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Klara\",\"keywords\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(copy);
    }

    @Test
    void mapsUnavailableServiceTo503() throws Exception {
        when(copy.translate(any())).thenThrow(new ExternalServiceException("catalog.copy.unavailable", "down"));
        mvc.perform(post("/api/v1/admin/product-copy/translate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Klara\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("catalog.copy.unavailable"));
    }
}
