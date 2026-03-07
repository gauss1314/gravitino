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
package org.apache.gravitino.catalog.zenith;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.util.Properties;
import org.apache.gravitino.catalog.zenith.converter.ZenithColumnDefaultValueConverter;
import org.apache.gravitino.catalog.zenith.converter.ZenithExceptionConverter;
import org.apache.gravitino.catalog.zenith.converter.ZenithTypeConverter;
import org.apache.gravitino.catalog.zenith.operation.ZenithSchemaOperations;
import org.apache.gravitino.catalog.zenith.operation.ZenithTableOperations;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestZenithCatalogOperations {

  private FakeZenithDriver registeredDriver;

  @AfterEach
  public void cleanup() throws SQLException {
    if (registeredDriver != null) {
      DriverManager.deregisterDriver(registeredDriver);
      registeredDriver = null;
    }
  }

  @Test
  public void testCloseUsesZenithUrlToResolveDriver() throws SQLException {
    registeredDriver = new FakeZenithDriver();
    DriverManager.registerDriver(registeredDriver);

    RecordingZenithCatalogOperations operations = new RecordingZenithCatalogOperations();
    operations.close();

    Assertions.assertSame(registeredDriver, operations.driverToDeregister);
  }

  @Test
  public void testCloseWithoutZenithDriverDoesNotThrow() {
    RecordingZenithCatalogOperations operations = new RecordingZenithCatalogOperations();
    Assertions.assertDoesNotThrow(operations::close);
    Assertions.assertNull(operations.driverToDeregister);
  }

  private static class RecordingZenithCatalogOperations extends ZenithCatalogOperations {
    private Driver driverToDeregister;

    private RecordingZenithCatalogOperations() {
      super(
          new ZenithExceptionConverter(),
          new ZenithTypeConverter(),
          new ZenithSchemaOperations(),
          new ZenithTableOperations(),
          new ZenithColumnDefaultValueConverter());
    }

    @Override
    public void deregisterDriver(Driver driver) {
      this.driverToDeregister = driver;
    }
  }

  private static class FakeZenithDriver implements Driver {
    @Override
    public Connection connect(String url, Properties info) {
      return null;
    }

    @Override
    public boolean acceptsURL(String url) {
      return url != null && url.startsWith("jdbc:zenith:");
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
      return new DriverPropertyInfo[0];
    }

    @Override
    public int getMajorVersion() {
      return 1;
    }

    @Override
    public int getMinorVersion() {
      return 0;
    }

    @Override
    public boolean jdbcCompliant() {
      return false;
    }

    @Override
    public java.util.logging.Logger getParentLogger() {
      return java.util.logging.Logger.getGlobal();
    }
  }
}
