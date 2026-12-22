package com.sarvarnadaf.devsecops.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.sarvarnadaf.devsecops.content.ContentService;
import com.sarvarnadaf.devsecops.content.ContentService.SearchHit;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@EnableConfigurationProperties(com.sarvarnadaf.devsecops.web.SiteProperties.class)
@WebMvcTest(ContentController.class)
class ContentControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ContentService content;

    private static final Tool TRIVY = new Tool("trivy", "Trivy", "Image scanning", "scan", "Apache-2.0",
            "https://trivy.dev", "what", "why", "gate", null, List.of());

    @Test
    void returnsAToolWithThePartsThatTeachIt() {
        given(content.tool("trivy")).willReturn(Optional.of(TRIVY));
        given(content.partsUsing("trivy")).willReturn(List.of());

        assertThat(mvc.get().uri("/api/tools/trivy"))
                .hasStatusOk()
                .hasHeader("Cache-Control", "max-age=300")
                .bodyJson().extractingPath("$.tool.name").isEqualTo("Trivy");
    }

    @Test
    void unknownToolIsAProblemDetail404() {
        given(content.tool("nope")).willReturn(Optional.empty());

        assertThat(mvc.get().uri("/api/tools/nope"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("No tool named 'nope'");
    }

    @Test
    void unknownPartIs404() {
        given(content.part("nope")).willReturn(Optional.empty());

        assertThat(mvc.get().uri("/api/parts/nope")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchPassesTheQueryThrough() {
        given(content.search("zap")).willReturn(List.of(new SearchHit("tool", "OWASP ZAP", "/tools/zap")));

        assertThat(mvc.get().uri("/api/search").param("q", "zap"))
                .hasStatusOk()
                .bodyJson().extractingPath("$[0].route").isEqualTo("/tools/zap");
    }

    @Test
    void reportsTheEnvironmentItRunsIn() {
        assertThat(mvc.get().uri("/api/site"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.environment").isEqualTo("local");
    }
}
