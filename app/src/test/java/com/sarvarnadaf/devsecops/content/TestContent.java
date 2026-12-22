package com.sarvarnadaf.devsecops.content;

import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import org.springframework.core.io.DefaultResourceLoader;
import tools.jackson.databind.json.JsonMapper;

/** Loads the real content files once, so tests check the content that actually ships. */
final class TestContent {

    private TestContent() {
    }

    static ContentLoader loader() {
        return new ContentLoader(new DefaultResourceLoader(), JsonMapper.builder().build(), new ContentValidator());
    }

    static CourseContent real() {
        return loader().load("classpath:content");
    }
}
