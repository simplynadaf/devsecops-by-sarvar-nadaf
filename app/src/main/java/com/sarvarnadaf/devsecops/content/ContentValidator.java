package com.sarvarnadaf.devsecops.content;

import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import com.sarvarnadaf.devsecops.content.Models.Part;
import com.sarvarnadaf.devsecops.content.Models.Stage;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Cross-checks the content files: unique ids, valid slugs, and every tool a part or
 * stage mentions really exists. Collects all problems and reports them together.
 */
@Component
public class ContentValidator {

    static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    static final Set<String> STATUSES = Set.of("planned", "recording", "published");

    public void validate(CourseContent content) {
        List<String> problems = new ArrayList<>();
        if (content.course() == null || isBlank(content.course().title())) {
            problems.add("course.json needs a title");
        }

        Set<String> toolIds = new HashSet<>();
        for (Tool tool : content.tools()) {
            if (!SLUG.matcher(nullToEmpty(tool.id())).matches()) {
                problems.add("Tool id is not a slug: '" + tool.id() + "'");
            }
            if (!toolIds.add(tool.id())) {
                problems.add("Duplicate tool id: " + tool.id());
            }
        }

        Set<String> slugs = new HashSet<>();
        Set<Integer> numbers = new HashSet<>();
        content.modules().forEach(module -> module.parts().forEach(part -> {
            checkPart(part, toolIds, problems);
            if (!slugs.add(part.slug())) {
                problems.add("Duplicate part slug: " + part.slug());
            }
            if (!numbers.add(part.number())) {
                problems.add("Duplicate part number: " + part.number());
            }
        }));

        for (Stage stage : content.stages()) {
            for (String tool : stage.tools()) {
                if (!toolIds.contains(tool)) {
                    problems.add("Stage '" + stage.id() + "' uses unknown tool '" + tool + "'");
                }
            }
        }

        if (!problems.isEmpty()) {
            throw new ContentValidationException("Content is invalid:\n - " + String.join("\n - ", problems));
        }
    }

    private void checkPart(Part part, Set<String> toolIds, List<String> problems) {
        if (!SLUG.matcher(nullToEmpty(part.slug())).matches()) {
            problems.add("Part slug is not a slug: '" + part.slug() + "'");
        }
        if (!STATUSES.contains(part.status())) {
            problems.add("Part '" + part.slug() + "' has unknown status '" + part.status() + "'");
        }
        for (String tool : part.tools()) {
            if (!toolIds.contains(tool)) {
                problems.add("Part '" + part.slug() + "' uses unknown tool '" + tool + "'");
            }
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
