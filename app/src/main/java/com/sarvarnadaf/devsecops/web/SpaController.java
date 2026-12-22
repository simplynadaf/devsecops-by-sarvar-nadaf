package com.sarvarnadaf.devsecops.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The site is a single-page app with clean URLs. Deep links such as /tools/trivy are
 * served index.html, and the front-end router renders the right page.
 */
@Controller
public class SpaController {

    @GetMapping({"/curriculum", "/pipeline", "/tools", "/environments", "/glossary", "/about",
                 "/parts/{slug}", "/tools/{id}"})
    public String app() {
        return "forward:/index.html";
    }
}
