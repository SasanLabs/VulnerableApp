/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import jakarta.servlet.MultipartConfigElement;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

class VulnerableAppConfigurationTest {

    // UnrestrictedFileUpload LEVEL_9 is the denial-of-service level: it must accept uploads of any
    // size, while every other path keeps Spring Boot's default limits.
    @Test
    void unlimitedUploadDispatcherServlet_servesOnlyLevel9WithNoMultipartLimits() {
        ServletRegistrationBean<DispatcherServlet> registration =
                new VulnerableAppConfiguration()
                        .unlimitedUploadDispatcherServlet(mock(WebApplicationContext.class));

        assertThat(registration.getUrlMappings())
                .containsExactly("/UnrestrictedFileUpload/LEVEL_9");
        assertThat(registration.getServletName()).isEqualTo("unlimitedUploadDispatcherServlet");

        MultipartConfigElement multipart = registration.getMultipartConfig();
        assertThat(multipart.getMaxFileSize()).isEqualTo(-1);
        assertThat(multipart.getMaxRequestSize()).isEqualTo(-1);
    }
}
