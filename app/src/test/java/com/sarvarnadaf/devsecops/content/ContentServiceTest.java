package com.sarvarnadaf.devsecops.content;

import static org.assertj.core.api.Assertions.assertThat;

import com.sarvarnadaf.devsecops.content.ContentService.SearchHit;
import org.junit.jupiter.api.Test;

class ContentServiceTest {

    private final ContentService service = new ContentService(TestContent.real());

    @Test
    void findsPartBySlug() {
        assertThat(service.part("jenkins-on-aws")).hasValueSatisfying(p -> assertThat(p.number()).isEqualTo(1));
        assertThat(service.part("no-such-part")).isEmpty();
    }

    @Test
    void findsToolById() {
        assertThat(service.tool("trivy")).hasValueSatisfying(t -> assertThat(t.name()).isEqualTo("Trivy"));
        assertThat(service.tool("no-such-tool")).isEmpty();
    }

    @Test
    void listsPartsThatTeachATool() {
        assertThat(service.partsUsing("trivy")).extracting(Models.Part::slug)
                .contains("trivy-image-scanning", "full-pipeline-demo");
    }

    @Test
    void searchMatchesToolsPartsAndTerms() {
        assertThat(service.search("Trivy")).extracting(SearchHit::type).contains("tool", "part");
        assertThat(service.search("canary")).extracting(SearchHit::type).contains("term");
        assertThat(service.search("trivy")).first().satisfies(h -> assertThat(h.route()).startsWith("/"));
    }

    @Test
    void searchIgnoresVeryShortOrEmptyQueries() {
        assertThat(service.search(null)).isEmpty();
        assertThat(service.search(" a ")).isEmpty();
    }
}
