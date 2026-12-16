/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.configuration;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.UrlHandlerFilter;

/**
 * Spring 6 stopped matching {@code /LEVEL_1/} to a handler mapped at {@code /LEVEL_1}, so every
 * vulnerability URL with a trailing slash started answering 404. Scanners and crawlers often add
 * that slash, so the filter strips it before the request reaches Spring MVC, which restores the
 * Spring 5 behaviour.
 */
@Configuration
public class TrailingSlashConfiguration {

    @Bean
    public FilterRegistrationBean<UrlHandlerFilter> trailingSlashFilter() {
        FilterRegistrationBean<UrlHandlerFilter> registration =
                new FilterRegistrationBean<>(
                        UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
