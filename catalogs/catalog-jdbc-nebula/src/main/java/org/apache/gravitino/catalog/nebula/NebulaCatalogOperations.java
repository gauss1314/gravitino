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

import com.google.common.base.Preconditions;
import java.sql.Driver;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.catalog.jdbc.JdbcCatalogOperations;
import org.apache.gravitino.catalog.jdbc.config.JdbcConfig;
import org.apache.gravitino.catalog.jdbc.converter.JdbcColumnDefaultValueConverter;
import org.apache.gravitino.catalog.jdbc.converter.JdbcExceptionConverter;
import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.catalog.jdbc.operation.JdbcDatabaseOperations;
import org.apache.gravitino.catalog.jdbc.operation.JdbcTableOperations;
import org.apache.gravitino.connector.CatalogInfo;
import org.apache.gravitino.connector.HasPropertyMetadata;

public class NebulaCatalogOperations extends JdbcCatalogOperations {

  public NebulaCatalogOperations(
      JdbcExceptionConverter exceptionConverter,
      JdbcTypeConverter jdbcTypeConverter,
      JdbcDatabaseOperations databaseOperation,
      JdbcTableOperations tableOperation,
      JdbcColumnDefaultValueConverter columnDefaultValueConverter) {
    super(
        exceptionConverter,
        jdbcTypeConverter,
        databaseOperation,
        tableOperation,
        columnDefaultValueConverter);
  }

  @Override
  public void initialize(
      Map<String, String> conf, CatalogInfo info, HasPropertyMetadata propertiesMetadata)
      throws RuntimeException {
    Map<String, String> adjustedConf = new HashMap<>(conf);
    String graphSpace = adjustedConf.get(JdbcConfig.JDBC_DATABASE.getKey());
    Preconditions.checkArgument(
        StringUtils.isNotBlank(graphSpace),
        "The `jdbc-database` configuration item is mandatory in Nebula.");
    adjustedConf.put(NebulaConstants.NEBULA_GRAPHSPACE_BYPASS_KEY, graphSpace);
    adjustedConf.put(JdbcConfig.TEST_ON_BORROW.getKey(), Boolean.FALSE.toString());

    super.initialize(adjustedConf, info, propertiesMetadata);
  }

  @Override
  public void close() {
    super.close();
    try {
      Driver nebulaDriver = DriverManager.getDriver("jdbc:nebula://dummy:9669/default");
      deregisterDriver(nebulaDriver);
    } catch (Exception e) {
      LOG.warn("Failed to deregister Nebula JDBC driver", e);
    }
  }
}
