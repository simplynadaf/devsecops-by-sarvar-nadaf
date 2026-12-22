package com.sarvarnadaf.devsecops.content;

import com.sarvarnadaf.devsecops.content.Models.Course;
import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import com.sarvarnadaf.devsecops.content.Models.Environments;
import com.sarvarnadaf.devsecops.content.Models.Faq;
import com.sarvarnadaf.devsecops.content.Models.Module;
import com.sarvarnadaf.devsecops.content.Models.Stage;
import com.sarvarnadaf.devsecops.content.Models.Term;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Reads the JSON content files from the classpath and validates them. */
@Component
public class ContentLoader {

    private final ResourceLoader resources;
    private final JsonMapper json;
    private final ContentValidator validator;

    public ContentLoader(ResourceLoader resources, JsonMapper json, ContentValidator validator) {
        this.resources = resources;
        this.json = json;
        this.validator = validator;
    }

    public CourseContent load(String baseLocation) {
        CourseContent content = new CourseContent(
                read(baseLocation, "course.json", new TypeReference<Course>() { }),
                read(baseLocation, "modules.json", new TypeReference<List<Module>>() { }),
                read(baseLocation, "tools.json", new TypeReference<List<Tool>>() { }),
                read(baseLocation, "stages.json", new TypeReference<List<Stage>>() { }),
                read(baseLocation, "environments.json", new TypeReference<Environments>() { }),
                read(baseLocation, "glossary.json", new TypeReference<List<Term>>() { }),
                read(baseLocation, "faq.json", new TypeReference<List<Faq>>() { }));
        validator.validate(content);
        return content;
    }

    private <T> T read(String base, String file, TypeReference<T> type) {
        Resource resource = resources.getResource(base + "/" + file);
        if (!resource.exists()) {
            throw new ContentValidationException("Missing content file: " + file);
        }
        try (InputStream in = resource.getInputStream()) {
            return json.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }
}
