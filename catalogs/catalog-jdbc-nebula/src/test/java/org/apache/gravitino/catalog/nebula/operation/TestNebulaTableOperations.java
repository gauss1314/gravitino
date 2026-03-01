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
package org.apache.gravitino.catalog.nebula.operation;

import org.apache.gravitino.exceptions.NoSuchTableException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaTableOperations {

  @Test
  public void testWriteOperationsUnsupported() {
    NebulaTableOperations operations = new NebulaTableOperations();

    Assertions.assertThrows(
        UnsupportedOperationException.class, () -> operations.drop("schema", "tag__person"));
    Assertions.assertThrows(
        UnsupportedOperationException.class, () -> operations.purge("schema", "tag__person"));
    Assertions.assertThrows(
        UnsupportedOperationException.class,
        () -> operations.rename("schema", "tag__person", "tag__person2"));
  }

  @Test
  public void testLoadWithInvalidTablePrefix() {
    NebulaTableOperations operations = new NebulaTableOperations();
    operations.setDatabaseOperation(
        new NebulaSchemaOperations() {
          @Override
          public boolean exist(String databaseName) {
            return true;
          }
        });

    Assertions.assertThrows(NoSuchTableException.class, () -> operations.load("schema", "person"));
  }
}
