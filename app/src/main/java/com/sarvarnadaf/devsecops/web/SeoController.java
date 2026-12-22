package com.sarvarnadaf.devsecops.web;

import com.sarvarnadaf.devsecops.content.ContentService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** robots.txt and sitemap.xml, generated from the content so they never go stale. */
@RestController
public class SeoController {

    private static final List<String> PAGES = List.of("/", "/curriculum", "/pipeline", "/tools", "/environments",
            "/glossary", "/about");

    private final ContentService content;
    private final SiteProperties site;

    public SeoController(ContentService content, SiteProperties site) {
        this.content = content;
        this.site = site;
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public String robots() {
        // Only prod should be indexed; dev and preprod tell crawlers to stay away.
        if (!"prod".equals(site.environment())) {
            return "User-agent: *\nDisallow: /\n";
        }
        return "User-agent: *\nAllow: /\nDisallow: /api/\nDisallow: /actuator/\n\nSitemap: " + site.baseUrl() + "/sitemap.xml\n";
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String sitemap() {
        List<String> paths = new ArrayList<>(PAGES);
        content.parts().forEach(p -> paths.add("/parts/" + p.slug()));
        content.all().tools().forEach(t -> paths.add("/tools/" + t.id()));

        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        paths.forEach(p -> xml.append("  <url><loc>").append(site.baseUrl()).append(p).append("</loc></url>\n"));
        return xml.append("</urlset>\n").toString();
    }
}
