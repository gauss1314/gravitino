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
package org.apache.gravitino.catalog.nebula;

import org.apache.gravitino.connector.capability.Capability;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaCatalogCapability {

  private final NebulaCatalogCapability capability = new NebulaCatalogCapability();

  @Test
  public void testValidName() {
    Assertions.assertTrue(
        capability.specificationOnName(Capability.Scope.SCHEMA, "space_1").supported());
    Assertions.assertTrue(
        capability.specificationOnName(Capability.Scope.TABLE, "tag__person").supported());
  }

  @Test
  public void testInvalidName() {
    Assertions.assertFalse(
        capability.specificationOnName(Capability.Scope.SCHEMA, "space.with.dot").supported());
    Assertions.assertFalse(
        capability.specificationOnName(Capability.Scope.TABLE, "1invalid").supported());
  }
}
