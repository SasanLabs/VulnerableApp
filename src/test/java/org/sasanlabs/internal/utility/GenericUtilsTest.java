/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.internal.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GenericUtilsTest {

    @Test
    void immutableCopyReturnsEmptyListForNull() {
        assertEquals(List.of(), GenericUtils.immutableCopy(null));
    }

    @Test
    void immutableCopyIsReadOnlyAndIndependentOfTheOriginal() {
        List<Integer> original = new ArrayList<>(List.of(89));

        List<Integer> copy = GenericUtils.immutableCopy(original);
        original.add(79);

        assertEquals(List.of(89), copy);
        assertThrows(UnsupportedOperationException.class, () -> copy.add(79));
    }
}
