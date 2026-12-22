package com.sarvarnadaf.devsecops.content;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sarvarnadaf.devsecops.content.Models.Course;
import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import com.sarvarnadaf.devsecops.content.Models.Environments;
import com.sarvarnadaf.devsecops.content.Models.Module;
import com.sarvarnadaf.devsecops.content.Models.Part;
import com.sarvarnadaf.devsecops.content.Models.Stage;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContentValidatorTest {

    private final ContentValidator validator = new ContentValidator();

    private static Tool tool(String id) {
        return new Tool(id, id, "cat", "stage", "MIT", "https://x", "what", "why", "gate", null, List.of());
    }

    private static Part part(String slug, int number, String status, String... tools) {
        return new Part(slug, number, "t", "s", "g", List.of(), List.of(tools), "b", "c", status, "", "", "");
    }

    private static CourseContent content(String title, List<Tool> tools, List<Part> parts, List<Stage> stages) {
        return new CourseContent(new Course(title, "", "", List.of(), List.of(), List.of(), List.of(), null),
                List.of(new Module("m", "M", "", parts)), tools, stages,
                new Environments("", List.of(), List.of()), List.of(), List.of());
    }

    @Test
    void acceptsConsistentContent() {
        var c = content("Course", List.of(tool("trivy")), List.of(part("scan", 0, "planned", "trivy")),
                List.of(new Stage("scan", 1, "Scan", "", "", List.of("trivy"))));
        assertThatCode(() -> validator.validate(c)).doesNotThrowAnyException();
    }

    @Test
    void acceptsTheRealContent() {
        assertThatCode(TestContent::real).doesNotThrowAnyException();
    }

    @Test
    void reportsEveryProblemAtOnce() {
        var c = content(" ",
                List.of(tool("trivy"), tool("trivy"), tool("Bad Id")),
                List.of(part("scan", 0, "planned", "nope"), part("scan", 0, "someday"), part("Bad Slug", 2, "planned")),
                List.of(new Stage("scan", 1, "Scan", "", "", List.of("ghost"))));

        assertThatThrownBy(() -> validator.validate(c))
                .isInstanceOf(ContentValidationException.class)
                .hasMessageContaining("course.json needs a title")
                .hasMessageContaining("Duplicate tool id: trivy")
                .hasMessageContaining("Tool id is not a slug: 'Bad Id'")
                .hasMessageContaining("Part 'scan' uses unknown tool 'nope'")
                .hasMessageContaining("Duplicate part slug: scan")
                .hasMessageContaining("Duplicate part number: 0")
                .hasMessageContaining("unknown status 'someday'")
                .hasMessageContaining("Part slug is not a slug: 'Bad Slug'")
                .hasMessageContaining("Stage 'scan' uses unknown tool 'ghost'");
    }
}
