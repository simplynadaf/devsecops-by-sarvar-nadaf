package com.sarvarnadaf.devsecops.content;

import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import com.sarvarnadaf.devsecops.content.Models.Part;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Read-only queries over the course content, loaded once at start-up. */
@Service
public class ContentService {

    /** One search hit: what it is, its title, and the site route to open it. */
    public record SearchHit(String type, String title, String route) {
    }

    private final CourseContent content;

    @Autowired
    public ContentService(ContentLoader loader,
                          @Value("${course.content-location:classpath:content}") String location) {
        this(loader.load(location));
    }

    ContentService(CourseContent content) {
        this.content = content;
    }

    public CourseContent all() {
        return content;
    }

    public List<Part> parts() {
        return content.modules().stream().flatMap(m -> m.parts().stream()).toList();
    }

    public Optional<Part> part(String slug) {
        return parts().stream().filter(p -> p.slug().equals(slug)).findFirst();
    }

    public Optional<Tool> tool(String id) {
        return content.tools().stream().filter(t -> t.id().equals(id)).findFirst();
    }

    /** The parts that teach a tool, in course order. */
    public List<Part> partsUsing(String toolId) {
        return parts().stream().filter(p -> p.tools().contains(toolId)).toList();
    }

    /** Case-insensitive search across parts, tools and glossary terms. Needs 2+ characters. */
    public List<SearchHit> search(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.length() < 2) {
            return List.of();
        }
        List<SearchHit> hits = new ArrayList<>();
        content.tools().stream()
                .filter(t -> matches(q, t.name(), t.category(), t.what()))
                .forEach(t -> hits.add(new SearchHit("tool", t.name(), "/tools/" + t.id())));
        parts().stream()
                .filter(p -> matches(q, p.title(), p.summary()))
                .forEach(p -> hits.add(new SearchHit("part", p.title(), "/parts/" + p.slug())));
        content.glossary().stream()
                .filter(g -> matches(q, g.term(), g.definition()))
                .forEach(g -> hits.add(new SearchHit("term", g.term(), "/glossary")));
        return hits;
    }

    private static boolean matches(String q, String... fields) {
        for (String f : fields) {
            if (f != null && f.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }
}
