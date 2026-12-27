package com.sarvarnadaf.devsecops.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sarvarnadaf.devsecops.content.ContentService;
import com.sarvarnadaf.devsecops.content.Models.CourseContent;
import com.sarvarnadaf.devsecops.content.Models.Faq;
import com.sarvarnadaf.devsecops.content.Models.Term;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** A plain unit test: no Spring, no web server. Mockito stands in for the ContentService. */
@ExtendWith(MockitoExtension.class)
class ContentControllerUnitTest {

    @Mock
    private ContentService content;

    private final Term sast = new Term("SAST", "Scanning source code for security bugs");
    private final Faq free = new Faq("Is it free?", "Yes, every tool is open source");

    @Test
    void glossaryAndFaqComeFromTheContent() {
        when(content.all()).thenReturn(new CourseContent(null, List.of(), List.of(), List.of(), null,
                List.of(sast), List.of(free)));
        ContentController api = new ContentController(content, null);

        assertThat(api.glossary()).containsExactly(sast);
        assertThat(api.faq()).containsExactly(free);
        verify(content, times(2)).all();
    }
}
