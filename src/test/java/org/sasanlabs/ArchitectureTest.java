package org.sasanlabs;

import com.enofex.taikai.Taikai;
import org.junit.jupiter.api.Test;

/**
 * Enforces the architecture conventions that documentation alone cannot guarantee.
 *
 * <p>This is the executable counterpart of {@code AGENTS.md}. It runs as part of {@code ./gradlew
 * test}, so a violation fails the build for human and AI contributors alike. Rules that the legacy
 * code base does not satisfy yet are intentionally left out and can be enabled step by step.
 */
class ArchitectureTest {

    @Test
    void architectureFollowsTheDocumentedConventions() {
        Taikai.builder()
                .namespace("org.sasanlabs")
                .java(java -> java.noUsageOfSystemOutOrErr())
                .spring(
                        spring ->
                                spring.noAutowiredFields()
                                        .noInjectionIntoStaticFields()
                                        .boot(boot -> boot.applicationClassShouldResideInPackage())
                                        .configurations(
                                                configurations ->
                                                        configurations
                                                                .namesShouldEndWithConfiguration()))
                .test(
                        test ->
                                test.junit(
                                        junit ->
                                                junit.classesShouldEndWithTest()
                                                        .testsShouldBeExecutable()))
                .build()
                .checkAll();
    }
}
