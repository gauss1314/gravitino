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

import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_PARTITION_NUM;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_REPLICA_FACTOR;
import static org.apache.gravitino.catalog.nebula.NebulaConstants.SCHEMA_PROP_VID_TYPE;

import com.google.common.collect.ImmutableSet;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.StringIdentifier;
import org.apache.gravitino.catalog.jdbc.JdbcSchema;
import org.apache.gravitino.catalog.jdbc.operation.JdbcDatabaseOperations;
import org.apache.gravitino.exceptions.NoSuchSchemaException;
import org.apache.gravitino.exceptions.NonEmptySchemaException;
import org.apache.gravitino.meta.AuditInfo;

public class NebulaSchemaOperations extends JdbcDatabaseOperations {

  private static final Set<String> SYSTEM_SPACES = ImmutableSet.of();

  private static final String SHOW_SPACES_SQL = "SHOW SPACES";
  private static final String SHOW_TAGS_SQL = "SHOW TAGS";
  private static final String SHOW_EDGES_SQL = "SHOW EDGES";

  @Override
  public List<String> listDatabases() {
    List<String> spaceNames = new ArrayList<>();
    try (Connection connection = getConnection();
        Statement statement = connection.createStatement();
        ResultSet resultSet = statement.executeQuery(SHOW_SPACES_SQL)) {
      while (resultSet.next()) {
        String spaceName = resultSet.getString(1);
        if (!isSystemDatabase(spaceName)) {
          spaceNames.add(spaceName);
        }
      }
      return spaceNames;
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  @Override
  public boolean exist(String databaseName) {
    return listDatabases().stream().anyMatch(databaseName::equals);
  }

  @Override
  public JdbcSchema load(String databaseName) throws NoSuchSchemaException {
    if (!exist(databaseName)) {
      throw new NoSuchSchemaException("Schema %s could not be found", databaseName);
    }

    return JdbcSchema.builder()
        .withName(databaseName)
        .withProperties(Collections.emptyMap())
        .withAuditInfo(AuditInfo.EMPTY)
        .build();
  }

  @Override
  public void create(String databaseName, String comment, Map<String, String> properties) {
    String originComment = StringIdentifier.removeIdFromComment(comment);
    if (StringUtils.isNotBlank(originComment)) {
      throw new UnsupportedOperationException("Nebula does not support schema comment");
    }

    String sql = generateCreateDatabaseSql(databaseName, comment, properties);
    try (Connection connection = getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute(sql);
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  @Override
  public boolean delete(String databaseName, boolean cascade) {
    if (!exist(databaseName)) {
      return false;
    }

    if (!cascade && !isSpaceEmpty(databaseName)) {
      throw new NonEmptySchemaException(
          "Schema %s is not empty, the value of cascade should be true.", databaseName);
    }

    try (Connection connection = getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute(generateDropDatabaseSql(databaseName, cascade));
      return true;
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  @Override
  protected String generateCreateDatabaseSql(
      String databaseName, String comment, Map<String, String> properties) {
    if (MapUtils.isEmpty(properties)) {
      throw new IllegalArgumentException(
          "Nebula schema properties must include partition_num, replica_factor and vid_type");
    }

    String partitionNum = requiredProperty(properties, SCHEMA_PROP_PARTITION_NUM);
    String replicaFactor = requiredProperty(properties, SCHEMA_PROP_REPLICA_FACTOR);
    String vidType = requiredProperty(properties, SCHEMA_PROP_VID_TYPE);

    Integer.parseInt(partitionNum);
    Integer.parseInt(replicaFactor);

    if (!vidType.matches("(?i)^(fixed_string\\(\\d+\\)|int64)$")) {
      throw new IllegalArgumentException(
          "vid_type must be FIXED_STRING(n) or INT64, actual value: " + vidType);
    }

    return String.format(
        "CREATE SPACE %s(partition_num=%s, replica_factor=%s, vid_type=%s)",
        quoteIdentifier(databaseName), partitionNum, replicaFactor, vidType);
  }

  @Override
  protected String generateDropDatabaseSql(String databaseName, boolean cascade) {
    return String.format("DROP SPACE %s", quoteIdentifier(databaseName));
  }

  @Override
  protected boolean supportSchemaComment() {
    return false;
  }

  @Override
  protected Set<String> createSysDatabaseNameSet() {
    return SYSTEM_SPACES;
  }

  private boolean isSpaceEmpty(String spaceName) {
    try (Connection connection = getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute("USE " + quoteIdentifier(spaceName));

      try (ResultSet tags = statement.executeQuery(SHOW_TAGS_SQL)) {
        if (tags.next()) {
          return false;
        }
      }

      try (ResultSet edges = statement.executeQuery(SHOW_EDGES_SQL)) {
        return !edges.next();
      }
    } catch (SQLException sqlException) {
      throw this.exceptionMapper.toGravitinoException(sqlException);
    }
  }

  private static String requiredProperty(Map<String, String> properties, String key) {
    String value = properties.get(key);
    if (StringUtils.isBlank(value)) {
      throw new IllegalArgumentException("Missing required schema property: " + key);
    }
    return value;
  }

  private static String quoteIdentifier(String identifier) {
    return "`" + identifier.replace("`", "``") + "`";
  }
}
