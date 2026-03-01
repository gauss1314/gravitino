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

import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_PARTITION_NUM;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_REPLICA_FACTOR;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_VID_TYPE;
import static org.apache.gravitino.connector.PropertyEntry.integerPropertyEntry;
import static org.apache.gravitino.connector.PropertyEntry.stringPropertyEntry;

import java.util.Map;
import org.apache.gravitino.catalog.jdbc.JdbcSchemaPropertiesMetadata;
import org.apache.gravitino.connector.PropertyEntry;

public class NebulaSchemaPropertiesMetadata extends JdbcSchemaPropertiesMetadata {

  private static final Map<String, PropertyEntry<?>> PROPERTIES_METADATA =
      Map.of(
          SCHEMA_PROP_PARTITION_NUM,
          integerPropertyEntry(
              SCHEMA_PROP_PARTITION_NUM,
              "The number of partitions in Nebula graph space",
              true /* required */,
              false /* immutable */,
              null /* defaultValue */,
              false /* hidden */,
              false /* reserved */),
          SCHEMA_PROP_REPLICA_FACTOR,
          integerPropertyEntry(
              SCHEMA_PROP_REPLICA_FACTOR,
              "The replica factor in Nebula graph space",
              true /* required */,
              false /* immutable */,
              null /* defaultValue */,
              false /* hidden */,
              false /* reserved */),
          SCHEMA_PROP_VID_TYPE,
          stringPropertyEntry(
              SCHEMA_PROP_VID_TYPE,
              "The vid type in Nebula graph space, such as FIXED_STRING(32) or INT64",
              true /* required */,
              false /* immutable */,
              null /* defaultValue */,
              false /* hidden */,
              false /* reserved */));

  @Override
  protected Map<String, PropertyEntry<?>> specificPropertyEntries() {
    return PROPERTIES_METADATA;
  }
}
