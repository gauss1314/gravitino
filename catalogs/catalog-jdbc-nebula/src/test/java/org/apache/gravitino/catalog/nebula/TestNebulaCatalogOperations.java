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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.apache.gravitino.Catalog;
import org.apache.gravitino.Namespace;
import org.apache.gravitino.catalog.jdbc.JdbcColumn;
import org.apache.gravitino.catalog.jdbc.config.JdbcConfig;
import org.apache.gravitino.catalog.jdbc.converter.JdbcColumnDefaultValueConverter;
import org.apache.gravitino.catalog.jdbc.converter.JdbcExceptionConverter;
import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.catalog.jdbc.operation.JdbcDatabaseOperations;
import org.apache.gravitino.catalog.jdbc.operation.JdbcTableOperations;
import org.apache.gravitino.catalog.nebula.converter.NebulaColumnDefaultValueConverter;
import org.apache.gravitino.catalog.nebula.converter.NebulaExceptionConverter;
import org.apache.gravitino.catalog.nebula.converter.NebulaTypeConverter;
import org.apache.gravitino.connector.CatalogInfo;
import org.apache.gravitino.rel.TableChange;
import org.apache.gravitino.rel.expressions.distributions.Distribution;
import org.apache.gravitino.rel.expressions.transforms.Transform;
import org.apache.gravitino.rel.indexes.Index;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaCatalogOperations {

  @Test
  public void testInitializeInjectNebulaSpecificConfig() {
    CapturingDatabaseOperations databaseOperations = new CapturingDatabaseOperations();
    CapturingTableOperations tableOperations = new CapturingTableOperations();

    NebulaCatalogOperations operations =
        new NebulaCatalogOperations(
            new NebulaExceptionConverter(),
            new NebulaTypeConverter(),
            databaseOperations,
            tableOperations,
            new NebulaColumnDefaultValueConverter());

    Map<String, String> conf = new HashMap<>();
    conf.put(JdbcConfig.JDBC_URL.getKey(), "jdbc:nebula://127.0.0.1:9669/default");
    conf.put(JdbcConfig.JDBC_DRIVER.getKey(), "com.vesoft.nebula.jdbc.NebulaDriver");
    conf.put(JdbcConfig.USERNAME.getKey(), "root");
    conf.put(JdbcConfig.PASSWORD.getKey(), "nebula");
    conf.put(JdbcConfig.JDBC_DATABASE.getKey(), "default");

    CatalogInfo catalogInfo =
        new CatalogInfo(
            1L,
            "nebula",
            Catalog.Type.RELATIONAL,
            "jdbc-nebula",
            "comment",
            Map.of(),
            null,
            Namespace.of("metalake"));

    operations.initialize(conf, catalogInfo, new NebulaCatalog());

    Assertions.assertEquals(
        "default", databaseOperations.capturedConf.get(NebulaConstants.NEBULA_GRAPHSPACE_KEY));
    Assertions.assertEquals(
        "false", databaseOperations.capturedConf.get(JdbcConfig.TEST_ON_BORROW.getKey()));
    Assertions.assertEquals(
        "default", tableOperations.capturedConf.get(NebulaConstants.NEBULA_GRAPHSPACE_KEY));
    Assertions.assertEquals(
        "false", tableOperations.capturedConf.get(JdbcConfig.TEST_ON_BORROW.getKey()));

    operations.close();
  }

  private static class CapturingDatabaseOperations extends JdbcDatabaseOperations {

    private Map<String, String> capturedConf;

    @Override
    public void initialize(
        DataSource dataSource, JdbcExceptionConverter exceptionMapper, Map<String, String> conf) {
      this.capturedConf = new HashMap<>(conf);
    }

    @Override
    protected boolean supportSchemaComment() {
      return false;
    }

    @Override
    protected Set<String> createSysDatabaseNameSet() {
      return Set.of();
    }
  }

  private static class CapturingTableOperations extends JdbcTableOperations {

    private Map<String, String> capturedConf;

    @Override
    public void initialize(
        DataSource dataSource,
        JdbcExceptionConverter exceptionMapper,
        JdbcTypeConverter jdbcTypeConverter,
        JdbcColumnDefaultValueConverter jdbcColumnDefaultValueConverter,
        Map<String, String> conf) {
      this.capturedConf = new HashMap<>(conf);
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
      return "";
    }

    @Override
    protected String generatePurgeTableSql(String tableName) {
      return "";
    }

    @Override
    protected String generateAlterTableSql(
        String databaseName, String tableName, TableChange... changes) {
      return "";
    }
  }
}
