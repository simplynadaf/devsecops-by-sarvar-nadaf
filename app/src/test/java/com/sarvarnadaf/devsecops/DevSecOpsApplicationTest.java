package com.sarvarnadaf.devsecops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Boots the whole app with the real content, like production does. */
@SpringBootTest(properties = "site.environment=test")
@AutoConfigureMockMvc
class DevSecOpsApplicationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void startsAndIsHealthy() {
        assertThat(mvc.get().uri("/actuator/health")).hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void servesRealContentEndToEnd() {
        assertThat(mvc.get().uri("/api/tools/jenkins")).hasStatusOk()
                .bodyJson().extractingPath("$.parts[0].slug").isEqualTo("jenkins-on-aws");
        assertThat(mvc.get().uri("/api/site")).bodyJson().extractingPath("$.environment").isEqualTo("test");
    }

    @Test
    void servesTheFrontEnd() {
        assertThat(mvc.get().uri("/index.html")).hasStatusOk();
    }

    @Test
    void sitemapListsEveryPartAndTool() {
        assertThat(mvc.get().uri("/sitemap.xml")).hasStatusOk().bodyText()
                .contains("<loc>https://devsecops.sarvarnadaf.com/parts/jenkins-on-aws</loc>")
                .contains("<loc>https://devsecops.sarvarnadaf.com/tools/trivy</loc>");
    }

    @Test
    void nonProdEnvironmentsAreHiddenFromSearchEngines() {
        assertThat(mvc.get().uri("/robots.txt")).hasStatusOk().bodyText().contains("Disallow: /");
    }
}
