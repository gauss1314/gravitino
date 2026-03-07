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

import static org.apache.gravitino.catalog.hbase.HBaseCatalogPropertiesMetadata.OPERATION_TIMEOUT;
import static org.apache.gravitino.catalog.hbase.HBaseCatalogPropertiesMetadata.RPC_TIMEOUT;
import static org.apache.gravitino.catalog.hbase.HBaseCatalogPropertiesMetadata.ZOOKEEPER_CLIENT_PORT;
import static org.apache.gravitino.catalog.hbase.HBaseCatalogPropertiesMetadata.ZOOKEEPER_QUORUM;
import static org.apache.gravitino.catalog.hbase.HBaseCatalogPropertiesMetadata.ZOOKEEPER_ZNODE_PARENT;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.Catalog;
import org.apache.gravitino.NameIdentifier;
import org.apache.gravitino.Namespace;
import org.apache.gravitino.Schema;
import org.apache.gravitino.SchemaChange;
import org.apache.gravitino.connector.CatalogInfo;
import org.apache.gravitino.connector.CatalogOperations;
import org.apache.gravitino.connector.HasPropertyMetadata;
import org.apache.gravitino.connector.SupportsSchemas;
import org.apache.gravitino.exceptions.ConnectionFailedException;
import org.apache.gravitino.exceptions.NoSuchCatalogException;
import org.apache.gravitino.exceptions.NoSuchSchemaException;
import org.apache.gravitino.exceptions.NoSuchTableException;
import org.apache.gravitino.exceptions.NonEmptySchemaException;
import org.apache.gravitino.exceptions.SchemaAlreadyExistsException;
import org.apache.gravitino.exceptions.TableAlreadyExistsException;
import org.apache.gravitino.meta.AuditInfo;
import org.apache.gravitino.rel.Column;
import org.apache.gravitino.rel.Table;
import org.apache.gravitino.rel.TableCatalog;
import org.apache.gravitino.rel.TableChange;
import org.apache.gravitino.rel.expressions.distributions.Distribution;
import org.apache.gravitino.rel.expressions.distributions.Distributions;
import org.apache.gravitino.rel.expressions.sorts.SortOrder;
import org.apache.gravitino.rel.expressions.transforms.Transform;
import org.apache.gravitino.rel.indexes.Index;
import org.apache.gravitino.utils.PrincipalUtils;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.NamespaceDescriptor;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Admin;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.TableDescriptor;
import org.apache.hadoop.hbase.util.Bytes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HBaseCatalogOperations implements CatalogOperations, SupportsSchemas, TableCatalog {

  private static final Logger LOG = LoggerFactory.getLogger(HBaseCatalogOperations.class);

  private static final String DEFAULT_ZOOKEEPER_CLIENT_PORT = "2181";
  private static final String DEFAULT_ZOOKEEPER_ZNODE_PARENT = "/hbase";
  private static final String DEFAULT_RPC_TIMEOUT = "60000";
  private static final String DEFAULT_OPERATION_TIMEOUT = "120000";

  private CatalogInfo info;
  private Connection connection;
  private Admin admin;
  private final HBaseTypeConverter typeConverter = new HBaseTypeConverter();

  @Override
  public void initialize(
      Map<String, String> config, CatalogInfo info, HasPropertyMetadata propertiesMetadata)
      throws RuntimeException {
    this.info = info;
    Configuration hbaseConfig = createConfiguration(config);
    try {
      this.connection = ConnectionFactory.createConnection(hbaseConfig);
      this.admin = connection.getAdmin();
    } catch (IOException e) {
      throw new RuntimeException("Failed to initialize HBase client", e);
    }
  }

  @Override
  public void testConnection(
      NameIdentifier catalogIdent,
      Catalog.Type type,
      String provider,
      String comment,
      Map<String, String> properties) {
    Configuration hbaseConfig = createConfiguration(properties);
    try (Connection testConn = ConnectionFactory.createConnection(hbaseConfig);
        Admin testAdmin = testConn.getAdmin()) {
      testAdmin.listNamespaceDescriptors();
    } catch (Exception e) {
      throw new ConnectionFailedException(e, "Failed to connect HBase: %s", e.getMessage());
    }
  }

  @Override
  public NameIdentifier[] listSchemas(Namespace namespace) throws NoSuchCatalogException {
    assertCatalog(namespace);
    try {
      return Arrays.stream(admin.listNamespaceDescriptors())
          .map(NamespaceDescriptor::getName)
          .map(name -> NameIdentifier.of(namespace, name))
          .toArray(NameIdentifier[]::new);
    } catch (IOException e) {
      throw new RuntimeException("Failed to list HBase namespaces", e);
    }
  }

  @Override
  public Schema createSchema(NameIdentifier ident, String comment, Map<String, String> properties)
      throws NoSuchCatalogException, SchemaAlreadyExistsException {
    throw new UnsupportedOperationException("HBase catalog does not support create schema.");
  }

  @Override
  public Schema loadSchema(NameIdentifier ident) throws NoSuchSchemaException {
    String schemaName = ident.name();
    try {
      admin.getNamespaceDescriptor(schemaName);
      return HBaseSchema.builder()
          .withName(schemaName)
          .withComment(null)
          .withProperties(Collections.emptyMap())
          .withAuditInfo(AuditInfo.EMPTY)
          .build();
    } catch (IOException e) {
      throw new NoSuchSchemaException(e, "No such schema: %s", ident);
    }
  }

  @Override
  public Schema alterSchema(NameIdentifier ident, SchemaChange... changes)
      throws NoSuchSchemaException {
    throw new UnsupportedOperationException("HBase catalog does not support alter schema.");
  }

  @Override
  public boolean dropSchema(NameIdentifier ident, boolean cascade) throws NonEmptySchemaException {
    throw new UnsupportedOperationException("HBase catalog does not support drop schema.");
  }

  @Override
  public NameIdentifier[] listTables(Namespace namespace) throws NoSuchSchemaException {
    String schema = NameIdentifier.of(namespace.levels()).name();
    ensureSchemaExists(schema);
    try {
      return Arrays.stream(admin.listTableNamesByNamespace(schema))
          .map(TableName::getQualifierAsString)
          .map(name -> NameIdentifier.of(namespace, name))
          .toArray(NameIdentifier[]::new);
    } catch (IOException e) {
      throw new RuntimeException("Failed to list HBase tables in namespace " + schema, e);
    }
  }

  @Override
  public boolean tableExists(NameIdentifier ident) {
    String schema = NameIdentifier.of(ident.namespace().levels()).name();
    TableName tableName = TableName.valueOf(schema, ident.name());
    try {
      return admin.tableExists(tableName);
    } catch (IOException e) {
      throw new RuntimeException("Failed to check if HBase table exists: " + ident, e);
    }
  }

  @Override
  public Table loadTable(NameIdentifier ident) throws NoSuchTableException {
    String schema = NameIdentifier.of(ident.namespace().levels()).name();
    ensureSchemaExists(schema);
    TableName tableName = TableName.valueOf(schema, ident.name());
    try {
      if (!admin.tableExists(tableName)) {
        throw new NoSuchTableException("No such table: %s", ident);
      }
      TableDescriptor descriptor = admin.getDescriptor(tableName);
      return HBaseTable.builder()
          .withName(ident.name())
          .withColumns(fromTableDescriptor(descriptor, typeConverter))
          .withComment(null)
          .withProperties(
              ImmutableMap.of(
                  HBaseTablePropertiesMetadata.HBASE_TABLE_NAMESPACE,
                  schema,
                  HBaseTablePropertiesMetadata.HBASE_TABLE_NAME,
                  ident.name(),
                  HBaseTablePropertiesMetadata.HBASE_TABLE_QUALIFIED_NAME,
                  tableName.getNameAsString()))
          .withPartitioning(new Transform[0])
          .withSortOrders(new SortOrder[0])
          .withDistribution(Distributions.NONE)
          .withIndexes(new Index[0])
          .withAuditInfo(
              AuditInfo.builder().withCreator(currentUser()).withCreateTime(Instant.now()).build())
          .build();
    } catch (NoSuchTableException e) {
      throw e;
    } catch (IOException e) {
      throw new RuntimeException("Failed to load HBase table: " + ident, e);
    }
  }

  @Override
  public Table createTable(
      NameIdentifier ident,
      Column[] columns,
      String comment,
      Map<String, String> properties,
      Transform[] partitions,
      Distribution distribution,
      SortOrder[] sortOrders,
      Index[] indexes)
      throws NoSuchSchemaException, TableAlreadyExistsException {
    throw new UnsupportedOperationException("HBase catalog does not support create table.");
  }

  @Override
  public Table alterTable(NameIdentifier ident, TableChange... changes)
      throws NoSuchTableException, IllegalArgumentException {
    throw new UnsupportedOperationException("HBase catalog does not support alter table.");
  }

  @Override
  public boolean dropTable(NameIdentifier ident) {
    throw new UnsupportedOperationException("HBase catalog does not support drop table.");
  }

  @Override
  public void close() {
    if (admin != null) {
      try {
        admin.close();
      } catch (IOException e) {
        LOG.warn("Failed to close HBase admin", e);
      } finally {
        admin = null;
      }
    }

    if (connection != null) {
      try {
        connection.close();
      } catch (IOException e) {
        LOG.warn("Failed to close HBase connection", e);
      } finally {
        connection = null;
      }
    }
  }

  static Configuration createConfiguration(Map<String, String> config) {
    Preconditions.checkArgument(config != null, "HBase catalog properties cannot be null.");
    String quorum = StringUtils.trimToNull(config.get(ZOOKEEPER_QUORUM));
    Preconditions.checkArgument(
        StringUtils.isNotBlank(quorum), "Missing required config: %s", ZOOKEEPER_QUORUM);

    Configuration hbaseConfig = new Configuration(false);
    hbaseConfig.set(ZOOKEEPER_QUORUM, quorum);
    hbaseConfig.set(
        ZOOKEEPER_CLIENT_PORT,
        config.getOrDefault(ZOOKEEPER_CLIENT_PORT, DEFAULT_ZOOKEEPER_CLIENT_PORT));
    hbaseConfig.set(
        ZOOKEEPER_ZNODE_PARENT,
        config.getOrDefault(ZOOKEEPER_ZNODE_PARENT, DEFAULT_ZOOKEEPER_ZNODE_PARENT));
    hbaseConfig.set(RPC_TIMEOUT, config.getOrDefault(RPC_TIMEOUT, DEFAULT_RPC_TIMEOUT));
    hbaseConfig.set(
        OPERATION_TIMEOUT, config.getOrDefault(OPERATION_TIMEOUT, DEFAULT_OPERATION_TIMEOUT));

    config.entrySet().stream()
        .filter(entry -> entry.getKey().startsWith("hbase."))
        .forEach(entry -> hbaseConfig.set(entry.getKey(), entry.getValue()));
    return hbaseConfig;
  }

  static Column[] fromTableDescriptor(
      TableDescriptor descriptor, HBaseTypeConverter typeConverter) {
    List<Column> columns = new ArrayList<>();
    columns.add(
        Column.of(
            HBaseTablePropertiesMetadata.ROW_KEY_COLUMN,
            typeConverter.rowKeyType(),
            "HBase row key"));

    Arrays.stream(descriptor.getColumnFamilies())
        .sorted(Comparator.comparing(family -> Bytes.toString(family.getName())))
        .forEach(
            family ->
                columns.add(
                    Column.of(
                        Bytes.toString(family.getName()),
                        typeConverter.fromColumnFamily(Bytes.toString(family.getName())),
                        "HBase column family")));
    return columns.toArray(new Column[0]);
  }

  private void assertCatalog(Namespace namespace) {
    String catalogName = NameIdentifier.of(namespace.levels()).name();
    if (!catalogName.equals(info.name())) {
      throw new NoSuchCatalogException("No such catalog: %s", catalogName);
    }
  }

  private void ensureSchemaExists(String schemaName) throws NoSuchSchemaException {
    try {
      admin.getNamespaceDescriptor(schemaName);
    } catch (IOException e) {
      throw new NoSuchSchemaException(e, "No such schema: %s", schemaName);
    }
  }

  private String currentUser() {
    return PrincipalUtils.getCurrentPrincipal().getName();
  }
}
