package com.sarvarnadaf.devsecops.pipeline;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Live pipeline status for the Release Radar page. Read-only, never exposes Jenkins credentials. */
@RestController
public class PipelineController {

    private final PipelineService pipeline;

    public PipelineController(PipelineService pipeline) {
        this.pipeline = pipeline;
    }

    @GetMapping("/api/pipeline/live")
    public ResponseEntity<PipelineService.Status> live() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(pipeline.status());
    }
}
