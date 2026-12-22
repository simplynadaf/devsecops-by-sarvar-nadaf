package com.sarvarnadaf.devsecops.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.sarvarnadaf.devsecops.api.ContentController;
import com.sarvarnadaf.devsecops.content.ContentService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@EnableConfigurationProperties(com.sarvarnadaf.devsecops.web.SiteProperties.class)
@WebMvcTest({SpaController.class, ContentController.class})
class SiteWebTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ContentService content;

    @Test
    void deepLinksAreServedByTheSinglePageApp() {
        assertThat(mvc.get().uri("/tools/trivy")).hasForwardedUrl("/index.html");
        assertThat(mvc.get().uri("/parts/jenkins-on-aws")).hasForwardedUrl("/index.html");
        assertThat(mvc.get().uri("/curriculum")).hasForwardedUrl("/index.html");
    }

    @Test
    void everyResponseCarriesSecurityHeaders() {
        assertThat(mvc.get().uri("/curriculum"))
                .hasHeader("X-Content-Type-Options", "nosniff")
                .hasHeader("X-Frame-Options", "DENY")
                .hasHeader("Referrer-Policy", "strict-origin-when-cross-origin")
                .hasHeader("Content-Security-Policy", SecurityHeadersFilter.CSP);
    }

    @Test
    void cspBlocksFramingAndInlineScripts() {
        assertThat(SecurityHeadersFilter.CSP)
                .contains("frame-ancestors 'none'")
                .contains("script-src 'self'")
                .doesNotContain("unsafe-inline");
    }

    @Test
    void sitePropertiesFallBackWhenBlank() {
        SiteProperties props = new SiteProperties(" ", null, "", "https://example.com/");
        assertThat(props.environment()).isEqualTo("local");
        assertThat(props.version()).isEqualTo("dev");
        assertThat(props.commit()).isEqualTo("unknown");
        assertThat(props.baseUrl()).isEqualTo("https://example.com");
    }

    @Test
    void the404PageIsTheSameAppShellAsIndex() throws IOException {
        String index = new ClassPathResource("static/index.html").getContentAsString(StandardCharsets.UTF_8);
        String notFound = new ClassPathResource("static/error/404.html").getContentAsString(StandardCharsets.UTF_8);
        assertThat(notFound).as("copy static/index.html to static/error/404.html").isEqualTo(index);
    }
}
