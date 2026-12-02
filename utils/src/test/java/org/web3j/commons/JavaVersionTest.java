/*
 * Copyright 2026 Web3 Labs Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
 * an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations under the License.
 */
package org.web3j.commons;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JavaVersionTest {

    @Test
    public void testGetJavaVersion() {
        String version = JavaVersion.getJavaVersion();
        assertNotNull(version);
        assertEquals(System.getProperty("java.specification.version"), version);
    }

    @Test
    public void testGetJavaVersionAsDouble() {
        double versionDouble = JavaVersion.getJavaVersionAsDouble();
        assertTrue(versionDouble > 0.0);
        assertEquals(
                Double.parseDouble(System.getProperty("java.specification.version")),
                versionDouble);
    }

    @Test
    public void testInstantiation() {
        assertNotNull(new JavaVersion());
    }
}
