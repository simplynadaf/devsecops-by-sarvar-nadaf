package com.sarvarnadaf.devsecops.api;

import com.sarvarnadaf.devsecops.content.ContentService;
import com.sarvarnadaf.devsecops.content.ContentService.SearchHit;
import com.sarvarnadaf.devsecops.content.Models.Course;
import com.sarvarnadaf.devsecops.content.Models.Environments;
import com.sarvarnadaf.devsecops.content.Models.Faq;
import com.sarvarnadaf.devsecops.content.Models.Module;
import com.sarvarnadaf.devsecops.content.Models.Part;
import com.sarvarnadaf.devsecops.content.Models.Stage;
import com.sarvarnadaf.devsecops.content.Models.Term;
import com.sarvarnadaf.devsecops.content.Models.Tool;
import com.sarvarnadaf.devsecops.web.SiteProperties;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only JSON API that the front end renders from. */
@RestController
@RequestMapping("/api")
public class ContentController {

    /** A tool page: the tool plus the parts that teach it. */
    public record ToolDetail(Tool tool, List<Part> parts) {
    }

    private final ContentService content;
    private final SiteProperties site;

    public ContentController(ContentService content, SiteProperties site) {
        this.content = content;
        this.site = site;
    }

    @GetMapping("/site")
    public SiteProperties site() {
        return site;
    }

    @GetMapping("/course")
    public Course course() {
        return content.all().course();
    }

    @GetMapping("/modules")
    public List<Module> modules() {
        return content.all().modules();
    }

    @GetMapping("/parts/{slug}")
    public ResponseEntity<Part> part(@PathVariable String slug) {
        return content.part(slug).map(ContentController::cached).orElseThrow(() -> new NotFoundException("part", slug));
    }

    @GetMapping("/tools")
    public List<Tool> tools() {
        return content.all().tools();
    }

    @GetMapping("/tools/{id}")
    public ResponseEntity<ToolDetail> tool(@PathVariable String id) {
        return content.tool(id)
                .map(t -> cached(new ToolDetail(t, content.partsUsing(id))))
                .orElseThrow(() -> new NotFoundException("tool", id));
    }

    @GetMapping("/stages")
    public List<Stage> stages() {
        return content.all().stages();
    }

    @GetMapping("/environments")
    public Environments environments() {
        return content.all().environments();
    }

    @GetMapping("/glossary")
    public List<Term> glossary() {
        return content.all().glossary();
    }

    @GetMapping("/faq")
    public List<Faq> faq() {
        return content.all().faq();
    }

    @GetMapping("/search")
    public List<SearchHit> search(@RequestParam(name = "q", defaultValue = "") String query) {
        return content.search(query);
    }

    private static <T> ResponseEntity<T> cached(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofMinutes(5))).body(body);
    }
}
