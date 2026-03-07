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

import java.util.HashMap;
import java.util.Map;
import org.apache.gravitino.rel.Column;
import org.apache.gravitino.rel.types.Types;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.ColumnFamilyDescriptorBuilder;
import org.apache.hadoop.hbase.client.TableDescriptor;
import org.apache.hadoop.hbase.client.TableDescriptorBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestHBaseCatalogOperations {

  @Test
  public void testCreateConfiguration() {
    Map<String, String> properties = new HashMap<>();
    properties.put(HBaseCatalogPropertiesMetadata.ZOOKEEPER_QUORUM, "127.0.0.1");
    properties.put(HBaseCatalogPropertiesMetadata.ZOOKEEPER_CLIENT_PORT, "2182");
    properties.put(HBaseCatalogPropertiesMetadata.ZOOKEEPER_ZNODE_PARENT, "/hbase-secure");
    properties.put(HBaseCatalogPropertiesMetadata.RPC_TIMEOUT, "10000");
    properties.put(HBaseCatalogPropertiesMetadata.OPERATION_TIMEOUT, "20000");

    org.apache.hadoop.conf.Configuration config =
        HBaseCatalogOperations.createConfiguration(properties);
    Assertions.assertEquals(
        "127.0.0.1", config.get(HBaseCatalogPropertiesMetadata.ZOOKEEPER_QUORUM));
    Assertions.assertEquals(
        "2182", config.get(HBaseCatalogPropertiesMetadata.ZOOKEEPER_CLIENT_PORT));
    Assertions.assertEquals(
        "/hbase-secure", config.get(HBaseCatalogPropertiesMetadata.ZOOKEEPER_ZNODE_PARENT));
    Assertions.assertEquals("10000", config.get(HBaseCatalogPropertiesMetadata.RPC_TIMEOUT));
    Assertions.assertEquals("20000", config.get(HBaseCatalogPropertiesMetadata.OPERATION_TIMEOUT));
  }

  @Test
  public void testCreateConfigurationWithoutRequiredProperty() {
    Assertions.assertThrows(
        IllegalArgumentException.class,
        () -> HBaseCatalogOperations.createConfiguration(new HashMap<>()));
  }

  @Test
  public void testFromTableDescriptor() {
    TableDescriptor descriptor =
        TableDescriptorBuilder.newBuilder(TableName.valueOf("ns", "tb"))
            .setColumnFamily(ColumnFamilyDescriptorBuilder.of("cfb"))
            .setColumnFamily(ColumnFamilyDescriptorBuilder.of("cfa"))
            .build();

    Column[] columns =
        HBaseCatalogOperations.fromTableDescriptor(descriptor, new HBaseTypeConverter());
    Assertions.assertEquals(3, columns.length);
    Assertions.assertEquals(HBaseTablePropertiesMetadata.ROW_KEY_COLUMN, columns[0].name());
    Assertions.assertEquals(Types.StringType.get(), columns[0].dataType());
    Assertions.assertEquals("cfa", columns[1].name());
    Assertions.assertEquals("cfb", columns[2].name());
  }
}
