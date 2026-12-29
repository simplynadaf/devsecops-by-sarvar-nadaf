package com.sarvarnadaf.devsecops.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class PipelineControllerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void withoutJenkinsTheViewFallsBack() {
        assertThat(mvc.get().uri("/api/pipeline/live")).hasStatusOk()
                .bodyJson().extractingPath("$.configured").isEqualTo(false);
    }
}
