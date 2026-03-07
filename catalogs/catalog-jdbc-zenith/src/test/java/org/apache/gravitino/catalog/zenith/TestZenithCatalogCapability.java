/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.gravitino.catalog.zenith;

import org.apache.gravitino.connector.capability.Capability;
import org.apache.gravitino.connector.capability.CapabilityResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestZenithCatalogCapability {

  private final ZenithCatalogCapability capability = new ZenithCatalogCapability();

  @Test
  void testValidNames() {
    for (Capability.Scope scope : Capability.Scope.values()) {
      CapabilityResult result = capability.specificationOnName(scope, "test_table");
      Assertions.assertTrue(result.supported());

      result = capability.specificationOnName(scope, "_test_table");
      Assertions.assertTrue(result.supported());

      result = capability.specificationOnName(scope, "测试表");
      Assertions.assertTrue(result.supported());

      result = capability.specificationOnName(scope, "table-with$dollar/equals=");
      Assertions.assertTrue(result.supported());

      result = capability.specificationOnName(scope, "a".repeat(63));
      Assertions.assertTrue(result.supported());
    }
  }

  @Test
  void testInvalidNames() {
    for (Capability.Scope scope : Capability.Scope.values()) {
      CapabilityResult result = capability.specificationOnName(scope, "");
      Assertions.assertFalse(result.supported());

      result = capability.specificationOnName(scope, "a".repeat(64));
      Assertions.assertFalse(result.supported());

      result = capability.specificationOnName(scope, "123table");
      Assertions.assertFalse(result.supported());

      result = capability.specificationOnName(scope, "table with space");
      Assertions.assertFalse(result.supported());

      result = capability.specificationOnName(scope, "table@with@at");
      Assertions.assertFalse(result.supported());
    }
  }

  @Test
  void testReservedSchemaNames() {
    CapabilityResult result = capability.specificationOnName(Capability.Scope.SCHEMA, "pg_catalog");
    Assertions.assertFalse(result.supported());
    Assertions.assertTrue(result.unsupportedMessage().contains("reserved"));

    result = capability.specificationOnName(Capability.Scope.SCHEMA, "information_schema");
    Assertions.assertFalse(result.supported());
    Assertions.assertTrue(result.unsupportedMessage().contains("reserved"));

    result = capability.specificationOnName(Capability.Scope.COLUMN, "pg_catalog");
    Assertions.assertTrue(result.supported());
  }
}
