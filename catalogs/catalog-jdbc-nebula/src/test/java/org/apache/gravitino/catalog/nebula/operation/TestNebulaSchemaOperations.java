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

import java.util.Map;
import org.apache.gravitino.catalog.nebula.NebulaConstants;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaSchemaOperations {

  private final NebulaSchemaOperations operations = new NebulaSchemaOperations();

  @Test
  public void testGenerateCreateSpaceSql() {
    String sql =
        operations.generateCreateDatabaseSql(
            "space_name",
            null,
            Map.of(
                NebulaConstants.SCHEMA_PROP_PARTITION_NUM,
                "10",
                NebulaConstants.SCHEMA_PROP_REPLICA_FACTOR,
                "1",
                NebulaConstants.SCHEMA_PROP_VID_TYPE,
                "FIXED_STRING(32)"));

    Assertions.assertEquals(
        "CREATE SPACE `space_name`(partition_num=10, replica_factor=1, vid_type=FIXED_STRING(32))",
        sql);
  }

  @Test
  public void testGenerateCreateSpaceSqlWithoutRequiredProperties() {
    Assertions.assertThrows(
        IllegalArgumentException.class,
        () -> operations.generateCreateDatabaseSql("space_name", null, Map.of()));
  }

  @Test
  public void testGenerateCreateSpaceSqlWithInvalidVidType() {
    Assertions.assertThrows(
        IllegalArgumentException.class,
        () ->
            operations.generateCreateDatabaseSql(
                "space_name",
                null,
                Map.of(
                    NebulaConstants.SCHEMA_PROP_PARTITION_NUM,
                    "10",
                    NebulaConstants.SCHEMA_PROP_REPLICA_FACTOR,
                    "1",
                    NebulaConstants.SCHEMA_PROP_VID_TYPE,
                    "string")));
  }
}
