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
package org.apache.gravitino.catalog.hbase;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import org.apache.gravitino.connector.BasePropertiesMetadata;
import org.apache.gravitino.connector.PropertyEntry;

public class HBaseTablePropertiesMetadata extends BasePropertiesMetadata {

  public static final String HBASE_TABLE_NAMESPACE = "hbase.table.namespace";
  public static final String HBASE_TABLE_NAME = "hbase.table.name";
  public static final String HBASE_TABLE_QUALIFIED_NAME = "hbase.table.qualified-name";
  public static final String ROW_KEY_COLUMN = "_rowkey";

  private static final Map<String, PropertyEntry<?>> HBASE_TABLE_PROPERTIES =
      ImmutableMap.<String, PropertyEntry<?>>builder()
          .put(
              HBASE_TABLE_NAMESPACE,
              PropertyEntry.stringOptionalPropertyEntry(
                  HBASE_TABLE_NAMESPACE, "The namespace of HBase table.", false, null, false))
          .put(
              HBASE_TABLE_NAME,
              PropertyEntry.stringOptionalPropertyEntry(
                  HBASE_TABLE_NAME, "The table name in HBase.", false, null, false))
          .put(
              HBASE_TABLE_QUALIFIED_NAME,
              PropertyEntry.stringOptionalPropertyEntry(
                  HBASE_TABLE_QUALIFIED_NAME,
                  "The qualified table name in HBase.",
                  false,
                  null,
                  false))
          .build();

  @Override
  protected Map<String, PropertyEntry<?>> specificPropertyEntries() {
    return HBASE_TABLE_PROPERTIES;
  }
}
