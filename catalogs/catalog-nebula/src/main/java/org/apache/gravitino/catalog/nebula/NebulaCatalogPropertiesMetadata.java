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

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import org.apache.gravitino.connector.BaseCatalogPropertiesMetadata;
import org.apache.gravitino.connector.PropertyEntry;

public class NebulaCatalogPropertiesMetadata extends BaseCatalogPropertiesMetadata {

  public static final String HOSTS = "nebula.addresses";
  public static final String USER = "nebula.user";
  public static final String PASSWORD = "nebula.password";
  public static final String CONNECTION_TIMEOUT_MS = "nebula.connection-timeout-ms";
  public static final String ENABLE_SSL = "nebula.ssl.enable";
  public static final String SSL_MODE = "nebula.ssl.mode";
  public static final String SSL_CA_CERT_FILE = "nebula.ssl.ca-signed.ca-cert-file";
  public static final String SSL_CERT_FILE = "nebula.ssl.ca-signed.cert-file";
  public static final String SSL_KEY_FILE = "nebula.ssl.ca-signed.key-file";
  public static final String SSL_KEY_PASSWORD = "nebula.ssl.ca-signed.key-password";
  public static final String CA_SIGNED = "CA_SIGNED";

  private static final Map<String, PropertyEntry<?>> NEBULA_CATALOG_PROPERTIES =
      ImmutableMap.<String, PropertyEntry<?>>builder()
          .put(
              HOSTS,
              PropertyEntry.stringRequiredPropertyEntry(
                  HOSTS, "Nebula graphd addresses, format: ip1:port1,ip2:port2", false, false))
          .put(
              USER,
              PropertyEntry.stringRequiredPropertyEntry(
                  USER, "Nebula username used to create sessions", false, false))
          .put(
              PASSWORD,
              PropertyEntry.stringRequiredPropertyEntry(
                  PASSWORD, "Nebula password used to create sessions", false, true))
          .put(
              CONNECTION_TIMEOUT_MS,
              PropertyEntry.integerOptionalPropertyEntry(
                  CONNECTION_TIMEOUT_MS,
                  "Nebula client connection timeout in milliseconds",
                  false,
                  30000,
                  false))
          .put(
              ENABLE_SSL,
              PropertyEntry.booleanPropertyEntry(
                  ENABLE_SSL, "Whether Nebula SSL is enabled", false, false, true, false, false))
          .put(
              SSL_MODE,
              PropertyEntry.stringOptionalPropertyEntry(
                  SSL_MODE,
                  "Nebula SSL mode, only CA_SIGNED is supported",
                  false,
                  CA_SIGNED,
                  false))
          .put(
              SSL_CA_CERT_FILE,
              PropertyEntry.stringRequiredPropertyEntry(
                  SSL_CA_CERT_FILE, "CA certificate path for Nebula CA_SIGNED SSL", false, false))
          .put(
              SSL_CERT_FILE,
              PropertyEntry.stringOptionalPropertyEntry(
                  SSL_CERT_FILE,
                  "Client certificate path for Nebula CA_SIGNED SSL",
                  false,
                  null,
                  false))
          .put(
              SSL_KEY_FILE,
              PropertyEntry.stringOptionalPropertyEntry(
                  SSL_KEY_FILE, "Client key path for Nebula CA_SIGNED SSL", false, null, false))
          .put(
              SSL_KEY_PASSWORD,
              PropertyEntry.stringOptionalPropertyEntry(
                  SSL_KEY_PASSWORD,
                  "Client key password for Nebula CA_SIGNED SSL",
                  false,
                  null,
                  true))
          .build();

  @Override
  protected Map<String, PropertyEntry<?>> specificPropertyEntries() {
    return NEBULA_CATALOG_PROPERTIES;
  }
}
