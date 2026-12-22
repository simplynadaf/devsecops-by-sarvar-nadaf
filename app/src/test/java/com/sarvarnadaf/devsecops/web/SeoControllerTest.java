package com.sarvarnadaf.devsecops.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.sarvarnadaf.devsecops.content.ContentService;
import org.junit.jupiter.api.Test;

class SeoControllerTest {

    private final ContentService content = mock(ContentService.class);

    @Test
    void prodAllowsCrawlingAndPointsToTheSitemap() {
        var seo = new SeoController(content, new SiteProperties("prod", "1.0.0", "abc", "https://devsecops.sarvarnadaf.com"));

        assertThat(seo.robots())
                .contains("Allow: /")
                .contains("Disallow: /api/")
                .contains("Sitemap: https://devsecops.sarvarnadaf.com/sitemap.xml");
    }

    @Test
    void devAndPreprodBlockAllCrawlers() {
        for (String env : new String[] {"dev", "preprod", "local"}) {
            var seo = new SeoController(content, new SiteProperties(env, null, null, null));
            assertThat(seo.robots()).as(env).isEqualTo("User-agent: *\nDisallow: /\n");
        }
    }
}
