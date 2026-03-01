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

import static org.apache.gravitino.catalog.nebula.NebulaConstants.EDGE_TABLE_PREFIX;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.NEBULA_OBJECT_NAME_KEY;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.NEBULA_OBJECT_TYPE_EDGE;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.NEBULA_OBJECT_TYPE_KEY;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.NEBULA_OBJECT_TYPE_TAG;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.TAG_TABLE_PREFIX;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.catalog.jdbc.JdbcColumn;
import org.apache.gravitino.catalog.jdbc.JdbcTable;
import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.catalog.jdbc.operation.DatabaseOperation;
import org.apache.gravitino.catalog.jdbc.operation.JdbcTableOperations;
import org.apache.gravitino.catalog.jdbc.operation.RequireDatabaseOperation;
import org.apache.gravitino.exceptions.NoSuchSchemaException;
import org.apache.gravitino.exceptions.NoSuchTableException;
import org.apache.gravitino.exceptions.TableAlreadyExistsException;
import org.apache.gravitino.meta.AuditInfo;
import org.apache.gravitino.rel.TableChange;
import org.apache.gravitino.rel.expressions.distributions.Distribution;
import org.apache.gravitino.rel.expressions.sorts.SortOrder;
import org.apache.gravitino.rel.expressions.transforms.Transform;
import org.apache.gravitino.rel.indexes.Index;
import org.apache.gravitino.rel.types.Type;

public class NebulaTableOperations extends JdbcTableOperations implements RequireDatabaseOperation {

  private static final String SHOW_TAGS_SQL = "SHOW TAGS";
  private static final String SHOW_EDGES_SQL = "SHOW EDGES";

  private NebulaSchemaOperations schemaOperations;

  @Override
  public void setDatabaseOperation(DatabaseOperation databaseOperation) {
    this.schemaOperations = (NebulaSchemaOperations) databaseOperation;
  }

  @Override
  public List<String> listTables(String databaseName) throws NoSuchSchemaException {
    ensureSchemaExists(databaseName);
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      useSpace(statement, databaseName);

      List<String> names = new ArrayList<>();
      names.addAll(readPrefixedTableNames(statement, SHOW_TAGS_SQL, TAG_TABLE_PREFIX));
      names.addAll(readPrefixedTableNames(statement, SHOW_EDGES_SQL, EDGE_TABLE_PREFIX));
      return names;
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  @Override
  public JdbcTable load(String databaseName, String tableName) throws NoSuchTableException {
    ensureSchemaExists(databaseName);

    NebulaObjectIdentifier objectIdentifier = parseTableName(tableName);
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      useSpace(statement, databaseName);

      String descSql =
          objectIdentifier.type.equals(NEBULA_OBJECT_TYPE_TAG)
              ? String.format("DESC TAG %s", quoteIdentifier(objectIdentifier.objectName))
              : String.format("DESC EDGE %s", quoteIdentifier(objectIdentifier.objectName));

      List<JdbcColumn> columns = new ArrayList<>();
      try (ResultSet resultSet = statement.executeQuery(descSql)) {
        ResultSetMetaData metaData = resultSet.getMetaData();
        while (resultSet.next()) {
          String columnName = resultSet.getString(1);
          String typeName = resultSet.getString(2);
          boolean nullable = resolveNullable(metaData, resultSet);
          String defaultValue = metaData.getColumnCount() >= 4 ? resultSet.getString(4) : null;
          String comment = metaData.getColumnCount() >= 5 ? resultSet.getString(5) : null;

          JdbcTypeConverter.JdbcTypeBean typeBean = new JdbcTypeConverter.JdbcTypeBean(typeName);
          Type type = typeConverter.toGravitino(typeBean);
          columns.add(
              JdbcColumn.builder()
                  .withName(columnName)
                  .withType(type)
                  .withNullable(nullable)
                  .withComment(StringUtils.isBlank(comment) ? null : comment)
                  .withDefaultValue(
                      columnDefaultValueConverter.toGravitino(
                          typeBean, defaultValue, false, nullable))
                  .withAutoIncrement(false)
                  .build());
        }
      }

      Map<String, String> properties = new HashMap<>();
      properties.put(NEBULA_OBJECT_TYPE_KEY, objectIdentifier.type);
      properties.put(NEBULA_OBJECT_NAME_KEY, objectIdentifier.objectName);

      return JdbcTable.builder()
          .withName(tableName)
          .withComment(null)
          .withColumns(columns.toArray(new JdbcColumn[0]))
          .withProperties(properties)
          .withAuditInfo(AuditInfo.EMPTY)
          .withDatabaseName(databaseName)
          .withTableOperation(this)
          .build();
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  @Override
  public void create(
      String databaseName,
      String tableName,
      JdbcColumn[] columns,
      String comment,
      Map<String, String> properties,
      Transform[] partitioning,
      Distribution distribution,
      Index[] indexes)
      throws TableAlreadyExistsException {
    throw unsupportedWriteOperation();
  }

  @Override
  public void create(
      String databaseName,
      String tableName,
      JdbcColumn[] columns,
      String comment,
      Map<String, String> properties,
      Transform[] partitioning,
      Distribution distribution,
      Index[] indexes,
      SortOrder[] sortOrders)
      throws TableAlreadyExistsException {
    throw unsupportedWriteOperation();
  }

  @Override
  public boolean drop(String databaseName, String tableName) {
    throw unsupportedWriteOperation();
  }

  @Override
  public void rename(String databaseName, String oldTableName, String newTableName)
      throws NoSuchTableException {
    throw unsupportedWriteOperation();
  }

  @Override
  public void alterTable(String databaseName, String tableName, TableChange... changes)
      throws NoSuchTableException {
    throw unsupportedWriteOperation();
  }

  @Override
  public boolean purge(String databaseName, String tableName) {
    throw unsupportedWriteOperation();
  }

  @Override
  protected String generateCreateTableSql(
      String tableName,
      JdbcColumn[] columns,
      String comment,
      Map<String, String> properties,
      Transform[] partitioning,
      Distribution distribution,
      Index[] indexes) {
    throw unsupportedWriteOperation();
  }

  @Override
  protected String generatePurgeTableSql(String tableName) {
    throw unsupportedWriteOperation();
  }

  @Override
  protected String generateAlterTableSql(
      String databaseName, String tableName, TableChange... changes) {
    throw unsupportedWriteOperation();
  }

  private List<String> readPrefixedTableNames(
      Statement statement, String sql, String tableNamePrefix) throws SQLException {
    List<String> names = new ArrayList<>();
    try (ResultSet resultSet = statement.executeQuery(sql)) {
      while (resultSet.next()) {
        names.add(tableNamePrefix + resultSet.getString(1));
      }
    }
    return names;
  }

  private void ensureSchemaExists(String databaseName) throws NoSuchSchemaException {
    if (schemaOperations == null || !schemaOperations.exist(databaseName)) {
      throw new NoSuchSchemaException("Schema %s does not exist.", databaseName);
    }
  }

  private void useSpace(Statement statement, String spaceName) throws SQLException {
    statement.execute("USE " + quoteIdentifier(spaceName));
  }

  private static boolean resolveNullable(ResultSetMetaData metaData, ResultSet resultSet)
      throws SQLException {
    if (metaData.getColumnCount() < 3) {
      return true;
    }
    String nullableRaw = resultSet.getString(3);
    if (StringUtils.isBlank(nullableRaw)) {
      return true;
    }
    String normalized = nullableRaw.trim().toLowerCase(Locale.ROOT);
    return normalized.equals("yes") || normalized.equals("true") || normalized.equals("null");
  }

  private static NebulaObjectIdentifier parseTableName(String tableName) {
    if (tableName.startsWith(TAG_TABLE_PREFIX)) {
      return new NebulaObjectIdentifier(
          NEBULA_OBJECT_TYPE_TAG, tableName.substring(TAG_TABLE_PREFIX.length()));
    }

    if (tableName.startsWith(EDGE_TABLE_PREFIX)) {
      return new NebulaObjectIdentifier(
          NEBULA_OBJECT_TYPE_EDGE, tableName.substring(EDGE_TABLE_PREFIX.length()));
    }

    throw new NoSuchTableException(
        "Invalid Nebula table name %s, expected prefix %s or %s",
        tableName, TAG_TABLE_PREFIX, EDGE_TABLE_PREFIX);
  }

  private static UnsupportedOperationException unsupportedWriteOperation() {
    return new UnsupportedOperationException(
        "Nebula catalog MVP only supports read-only table metadata operations");
  }

  @Override
  protected String quoteIdentifier(String identifier) {
    return "`" + identifier.replace("`", "``") + "`";
  }

  private static final class NebulaObjectIdentifier {
    private final String type;
    private final String objectName;

    private NebulaObjectIdentifier(String type, String objectName) {
      this.type = type;
      this.objectName = objectName;
    }
  }
}
