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
package org.apache.gravitino.catalog.elasticsearch;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import org.apache.gravitino.connector.BaseCatalogPropertiesMetadata;
import org.apache.gravitino.connector.PropertyEntry;

public class ElasticsearchCatalogPropertiesMetadata extends BaseCatalogPropertiesMetadata {

  public static final String HOSTS = "elasticsearch.hosts";
  public static final String USERNAME = "elasticsearch.username";
  public static final String PASSWORD = "elasticsearch.password";
  public static final String CONNECTION_TIMEOUT_MS = "elasticsearch.connection-timeout-ms";
  public static final String SOCKET_TIMEOUT_MS = "elasticsearch.socket-timeout-ms";

  private static final Map<String, PropertyEntry<?>> ELASTICSEARCH_CATALOG_PROPERTIES =
      ImmutableMap.<String, PropertyEntry<?>>builder()
          .put(
              HOSTS,
              PropertyEntry.stringRequiredPropertyEntry(
                  HOSTS,
                  "Elasticsearch addresses, format: http://host1:9200,http://host2:9200",
                  false,
                  false))
          .put(
              USERNAME,
              PropertyEntry.stringOptionalPropertyEntry(
                  USERNAME, "Elasticsearch basic authentication username", false, null, false))
          .put(
              PASSWORD,
              PropertyEntry.stringOptionalPropertyEntry(
                  PASSWORD, "Elasticsearch basic authentication password", false, null, true))
          .put(
              CONNECTION_TIMEOUT_MS,
              PropertyEntry.integerOptionalPropertyEntry(
                  CONNECTION_TIMEOUT_MS,
                  "Elasticsearch connection timeout in milliseconds",
                  false,
                  5000,
                  false))
          .put(
              SOCKET_TIMEOUT_MS,
              PropertyEntry.integerOptionalPropertyEntry(
                  SOCKET_TIMEOUT_MS,
                  "Elasticsearch socket timeout in milliseconds",
                  false,
                  30000,
                  false))
          .build();

  @Override
  protected Map<String, PropertyEntry<?>> specificPropertyEntries() {
    return ELASTICSEARCH_CATALOG_PROPERTIES;
  }
}
