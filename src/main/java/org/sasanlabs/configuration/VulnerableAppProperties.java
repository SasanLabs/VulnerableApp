/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.configuration;

import java.util.Properties;

/**
 * This class contains all the properties related to vulnerableApp. This bean is registered through
 * {@link VulnerableAppConfiguration}. In case in future we want to add new properties to
 * vulnerableApp please use this bean.
 *
 * @author KSASAN preetkaran20@gmail.com
 */
public class VulnerableAppProperties {

    /** Contains all the properties present in {@code attackvectors/*.properties} */
    private final Properties attackVectorProperties;

    public VulnerableAppProperties(Properties attackVectorProperties) {
        super();
        this.attackVectorProperties = attackVectorProperties;
    }

    /**
     * @param propertyKey requires property key
     * @return property value by reading {@code attackvectors/*.properties} files.
     */
    public String getAttackVectorProperty(String propertyKey) {
        return attackVectorProperties.getProperty(propertyKey);
    }
}
