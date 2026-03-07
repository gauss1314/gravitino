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
import org.apache.gravitino.connector.BaseCatalogPropertiesMetadata;
import org.apache.gravitino.connector.PropertyEntry;

public class HBaseCatalogPropertiesMetadata extends BaseCatalogPropertiesMetadata {

  public static final String ZOOKEEPER_QUORUM = "hbase.zookeeper.quorum";
  public static final String ZOOKEEPER_CLIENT_PORT = "hbase.zookeeper.property.clientPort";
  public static final String ZOOKEEPER_ZNODE_PARENT = "zookeeper.znode.parent";
  public static final String RPC_TIMEOUT = "hbase.rpc.timeout";
  public static final String OPERATION_TIMEOUT = "hbase.client.operation.timeout";

  private static final Map<String, PropertyEntry<?>> HBASE_CATALOG_PROPERTIES =
      ImmutableMap.<String, PropertyEntry<?>>builder()
          .put(
              ZOOKEEPER_QUORUM,
              PropertyEntry.stringRequiredPropertyEntry(
                  ZOOKEEPER_QUORUM, "The ZooKeeper quorum list for HBase cluster.", false, false))
          .put(
              ZOOKEEPER_CLIENT_PORT,
              PropertyEntry.integerOptionalPropertyEntry(
                  ZOOKEEPER_CLIENT_PORT,
                  "The ZooKeeper client port for HBase cluster.",
                  false,
                  2181,
                  false))
          .put(
              ZOOKEEPER_ZNODE_PARENT,
              PropertyEntry.stringOptionalPropertyEntry(
                  ZOOKEEPER_ZNODE_PARENT,
                  "The ZooKeeper znode parent path for HBase cluster.",
                  false,
                  "/hbase",
                  false))
          .put(
              RPC_TIMEOUT,
              PropertyEntry.integerOptionalPropertyEntry(
                  RPC_TIMEOUT, "The HBase RPC timeout in milliseconds.", false, 60000, false))
          .put(
              OPERATION_TIMEOUT,
              PropertyEntry.integerOptionalPropertyEntry(
                  OPERATION_TIMEOUT,
                  "The HBase client operation timeout in milliseconds.",
                  false,
                  120000,
                  false))
          .build();

  @Override
  protected Map<String, PropertyEntry<?>> specificPropertyEntries() {
    return HBASE_CATALOG_PROPERTIES;
  }
}
