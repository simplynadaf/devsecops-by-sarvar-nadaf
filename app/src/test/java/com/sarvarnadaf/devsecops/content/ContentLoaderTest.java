package com.sarvarnadaf.devsecops.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import org.junit.jupiter.api.Test;

class ContentLoaderTest {

    @Test
    void loadsEveryContentFile() {
        CourseContent content = TestContent.real();

        assertThat(content.course().title()).isEqualTo("DevSecOps by Sarvar Nadaf");
        assertThat(content.modules()).isNotEmpty();
        assertThat(content.tools()).hasSizeGreaterThan(20);
        assertThat(content.stages()).isSortedAccordingTo((a, b) -> Integer.compare(a.order(), b.order()));
        assertThat(content.environments().rows()).isNotEmpty();
        assertThat(content.glossary()).isNotEmpty();
        assertThat(content.faq()).isNotEmpty();
    }

    @Test
    void partsAreNumberedWithoutGaps() {
        var numbers = TestContent.real().modules().stream()
                .flatMap(m -> m.parts().stream()).map(Models.Part::number).toList();

        for (int i = 0; i < numbers.size(); i++) {
            assertThat(numbers.get(i)).as("part at position %d", i).isEqualTo(i);
        }
    }

    @Test
    void everyToolHasTheFieldsItsPageNeeds() {
        TestContent.real().tools().forEach(tool -> {
            assertThat(tool.what()).as(tool.id() + ".what").isNotBlank();
            assertThat(tool.why()).as(tool.id() + ".why").isNotBlank();
            assertThat(tool.website()).as(tool.id() + ".website").startsWith("https://");
            assertThat(tool.config().code()).as(tool.id() + ".config").isNotBlank();
        });
    }

    @Test
    void missingFileFailsFast() {
        assertThatThrownBy(() -> TestContent.loader().load("classpath:does-not-exist"))
                .isInstanceOf(ContentValidationException.class)
                .hasMessageContaining("course.json");
    }
}
