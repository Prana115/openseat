package io.github.prana115.openseat.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** The browser router owns these paths, so a refresh on any of them must load the page. */
@Controller
class SinglePageApp {

    @GetMapping({"/events/{id}", "/t/{token}", "/organizer", "/organizer/**"})
    String page() {
        return "forward:/index.html";
    }
}
