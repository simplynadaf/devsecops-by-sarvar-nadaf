package com.sarvarnadaf.devsecops.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** House style: the site never uses em dashes (U+2014) or en dashes (U+2013) in any text. */
class NoEmDashTest {

    @Test
    void contentAndFrontEndHaveNoEmOrEnDashes() throws IOException {
        var resolver = new PathMatchingResourcePatternResolver();
        List<String> offenders = new ArrayList<>();
        for (String pattern : List.of("classpath:content/*.json", "classpath:static/**/*.html",
                                      "classpath:static/**/*.js", "classpath:static/**/*.css")) {
            for (Resource r : resolver.getResources(pattern)) {
                String text = r.getContentAsString(StandardCharsets.UTF_8);
                if (text.contains("\u2014") || text.contains("\u2013") || text.contains("&mdash;") || text.contains("&ndash;")) {
                    offenders.add(r.getFilename());
                }
            }
        }
        assertThat(offenders).as("files containing an em or en dash").isEmpty();
    }
}
