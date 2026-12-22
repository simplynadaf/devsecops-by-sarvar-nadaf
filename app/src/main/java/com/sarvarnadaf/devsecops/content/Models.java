package com.sarvarnadaf.devsecops.content;

import java.util.List;

/**
 * The course content model. Every record maps 1:1 to the JSON files in
 * {@code src/main/resources/content}. Records are immutable, so content can be
 * shared safely across requests.
 */
public final class Models {

    private Models() {
    }

    public record Link(String label, String url) {
    }

    public record Instructor(String name, String role, String bio, List<Link> links) {
    }

    public record Course(String title, String tagline, String summary, List<String> outcomes,
                         List<String> audience, List<String> prerequisites, List<String> principles,
                         Instructor instructor) {
    }

    public record Part(String slug, int number, String title, String summary, String goal,
                       List<String> learn, List<String> tools, String breakIt, String cost,
                       String status, String videoUrl, String articleUrl, String codePath) {
    }

    public record Module(String id, String title, String summary, List<Part> parts) {
    }

    public record CodeSample(String lang, String file, String code) {
    }

    public record CommonError(String problem, String fix) {
    }

    public record Tool(String id, String name, String category, String stage, String licence,
                       String website, String what, String why, String gate, CodeSample config,
                       List<CommonError> errors) {
    }

    public record Stage(String id, int order, String name, String summary, String shiftLeft,
                        List<String> tools) {
    }

    public record EnvRow(String aspect, String dev, String preprod, String prod) {
    }

    public record Environments(String summary, List<EnvRow> rows, List<String> promotion) {
    }

    public record Term(String term, String definition) {
    }

    public record Faq(String question, String answer) {
    }

    /** Everything the site serves, loaded and validated once at start-up. */
    public record CourseContent(Course course, List<Module> modules, List<Tool> tools,
                                List<Stage> stages, Environments environments,
                                List<Term> glossary, List<Faq> faq) {
    }
}
