package org.sasanlabs.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.UrlHandlerFilter;

class TrailingSlashConfigurationTest {

    // Spring 5 matched /LEVEL_1/ to /LEVEL_1; scanners rely on that, so the slash is stripped.
    @Test
    void trailingSlashFilter_stripsTheSlashBeforeTheHandler() throws Exception {
        UrlHandlerFilter filter =
                new TrailingSlashConfiguration().trailingSlashFilter().getFilter();
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/VulnerableApp/CommandInjection/LEVEL_1/");
        request.setContextPath("/VulnerableApp");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(((jakarta.servlet.http.HttpServletRequest) chain.getRequest()).getRequestURI())
                .isEqualTo("/VulnerableApp/CommandInjection/LEVEL_1");
    }
}
