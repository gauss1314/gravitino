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

import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogCapability.ELASTICSEARCH_SCHEMA_NAME;
import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogPropertiesMetadata.CONNECTION_TIMEOUT_MS;
import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogPropertiesMetadata.HOSTS;
import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogPropertiesMetadata.PASSWORD;
import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogPropertiesMetadata.SOCKET_TIMEOUT_MS;
import static org.apache.gravitino.catalog.elasticsearch.ElasticsearchCatalogPropertiesMetadata.USERNAME;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.mapping.Property;
import co.elastic.clients.elasticsearch.indices.GetIndexResponse;
import co.elastic.clients.elasticsearch.indices.IndexState;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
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
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ElasticsearchCatalogOperations
    implements CatalogOperations, SupportsSchemas, TableCatalog {

  private static final Logger LOG = LoggerFactory.getLogger(ElasticsearchCatalogOperations.class);

  private final ElasticsearchTypeConverter typeConverter = new ElasticsearchTypeConverter();
  private CatalogInfo info;
  private RestClient restClient;
  private RestClientTransport transport;
  private ElasticsearchClient client;

  @Override
  public void initialize(
      Map<String, String> config, CatalogInfo info, HasPropertyMetadata propertiesMetadata)
      throws RuntimeException {
    this.info = info;
    this.restClient = createRestClient(config);
    this.transport = new RestClientTransport(restClient, new JacksonJsonpMapper());
    this.client = new ElasticsearchClient(transport);
  }

  @Override
  public void testConnection(
      NameIdentifier catalogIdent,
      Catalog.Type type,
      String provider,
      String comment,
      Map<String, String> properties) {
    try {
      client.cluster().health();
    } catch (Exception e) {
      throw new ConnectionFailedException(
          e, "Failed to connect Elasticsearch cluster: %s", e.getMessage());
    }
  }

  @Override
  public NameIdentifier[] listSchemas(Namespace namespace) throws NoSuchCatalogException {
    assertCatalog(namespace);
    return new NameIdentifier[] {NameIdentifier.of(namespace, ELASTICSEARCH_SCHEMA_NAME)};
  }

  @Override
  public Schema createSchema(NameIdentifier ident, String comment, Map<String, String> properties)
      throws NoSuchCatalogException, SchemaAlreadyExistsException {
    throw new UnsupportedOperationException(
        "Elasticsearch catalog does not support create schema.");
  }

  @Override
  public Schema loadSchema(NameIdentifier ident) throws NoSuchSchemaException {
    assertCatalog(ident.namespace());
    assertDefaultSchema(ident.name());
    return ElasticsearchSchema.builder()
        .withName(ELASTICSEARCH_SCHEMA_NAME)
        .withComment(null)
        .withProperties(Collections.emptyMap())
        .withAuditInfo(AuditInfo.EMPTY)
        .build();
  }

  @Override
  public Schema alterSchema(NameIdentifier ident, SchemaChange... changes)
      throws NoSuchSchemaException {
    throw new UnsupportedOperationException("Elasticsearch catalog does not support alter schema.");
  }

  @Override
  public boolean dropSchema(NameIdentifier ident, boolean cascade) throws NonEmptySchemaException {
    throw new UnsupportedOperationException("Elasticsearch catalog does not support drop schema.");
  }

  @Override
  public NameIdentifier[] listTables(Namespace namespace) throws NoSuchSchemaException {
    assertCatalogWithSchema(namespace);
    try {
      GetIndexResponse response = client.indices().get(r -> r.index("*"));
      return response.result().keySet().stream()
          .filter(name -> !name.startsWith("."))
          .sorted()
          .map(name -> NameIdentifier.of(namespace, name))
          .toArray(NameIdentifier[]::new);
    } catch (Exception e) {
      throw new RuntimeException("Failed to list Elasticsearch indexes under schema default", e);
    }
  }

  @Override
  public boolean tableExists(NameIdentifier ident) {
    assertCatalogWithSchema(ident.namespace());
    try {
      BooleanResponse response = client.indices().exists(r -> r.index(ident.name()));
      return response.value();
    } catch (Exception e) {
      throw new RuntimeException("Failed to check if Elasticsearch index exists: " + ident, e);
    }
  }

  @Override
  public Table loadTable(NameIdentifier ident) throws NoSuchTableException {
    assertCatalogWithSchema(ident.namespace());
    if (!tableExists(ident)) {
      throw new NoSuchTableException("No such table: %s", ident);
    }

    try {
      GetIndexResponse response = client.indices().get(r -> r.index(ident.name()));
      IndexState indexState = response.result().get(ident.name());
      if (indexState == null) {
        throw new NoSuchTableException("No such table: %s", ident);
      }
      Map<String, Property> properties =
          indexState.mappings() == null || indexState.mappings().properties() == null
              ? Collections.emptyMap()
              : indexState.mappings().properties();
      Column[] columns = convertColumns(properties);

      return ElasticsearchTable.builder()
          .withName(ident.name())
          .withColumns(columns)
          .withComment(null)
          .withProperties(
              ImmutableMap.of(
                  ElasticsearchTablePropertiesMetadata.ELASTICSEARCH_INDEX, ident.name()))
          .withPartitioning(new Transform[0])
          .withSortOrders(new SortOrder[0])
          .withDistribution(Distributions.NONE)
          .withIndexes(new Index[0])
          .withAuditInfo(
              AuditInfo.builder().withCreator(currentUser()).withCreateTime(Instant.now()).build())
          .build();
    } catch (NoSuchTableException e) {
      throw e;
    } catch (Exception e) {
      throw new RuntimeException("Failed to load Elasticsearch index: " + ident, e);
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
    throw new UnsupportedOperationException("Elasticsearch catalog does not support create table.");
  }

  @Override
  public Table alterTable(NameIdentifier ident, TableChange... changes)
      throws NoSuchTableException, IllegalArgumentException {
    throw new UnsupportedOperationException("Elasticsearch catalog does not support alter table.");
  }

  @Override
  public boolean dropTable(NameIdentifier ident) {
    throw new UnsupportedOperationException("Elasticsearch catalog does not support drop table.");
  }

  @Override
  public void close() {
    if (transport != null) {
      try {
        transport.close();
      } catch (Exception e) {
        LOG.warn("Failed to close Elasticsearch transport", e);
      } finally {
        transport = null;
      }
    }
    if (restClient != null) {
      try {
        restClient.close();
      } catch (IOException e) {
        LOG.warn("Failed to close Elasticsearch RestClient", e);
      } finally {
        restClient = null;
      }
    }
  }

  static List<HttpHost> parseHosts(String hosts) {
    Preconditions.checkArgument(
        hosts != null && !hosts.trim().isEmpty(), "Missing config: %s", HOSTS);
    List<String> endpoints =
        Arrays.stream(hosts.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toList());
    Preconditions.checkArgument(
        !endpoints.isEmpty(), "No valid Elasticsearch endpoints in %s", HOSTS);
    List<HttpHost> result = new ArrayList<>(endpoints.size());
    for (String endpoint : endpoints) {
      String normalized = endpoint.contains("://") ? endpoint : "http://" + endpoint;
      URI uri = URI.create(normalized);
      Preconditions.checkArgument(
          uri.getHost() != null, "Invalid Elasticsearch endpoint: %s", endpoint);
      Preconditions.checkArgument(
          uri.getPort() > 0, "Invalid Elasticsearch endpoint: %s", endpoint);
      result.add(new HttpHost(uri.getHost(), uri.getPort(), uri.getScheme()));
    }
    return result;
  }

  private Column[] convertColumns(Map<String, Property> properties) {
    if (properties.isEmpty()) {
      return new Column[0];
    }
    List<Column> columns = new ArrayList<>();
    appendColumns("", properties, columns);
    return columns.toArray(new Column[0]);
  }

  private void appendColumns(
      String prefix, Map<String, Property> properties, List<Column> columns) {
    properties.entrySet().stream()
        .sorted(Comparator.comparing(Map.Entry::getKey))
        .forEach(
            entry -> {
              String columnName = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
              Property property = entry.getValue();
              Map<String, Property> nestedProperties = nestedProperties(property);
              if (!nestedProperties.isEmpty()) {
                appendColumns(columnName, nestedProperties, columns);
              } else {
                columns.add(Column.of(columnName, typeConverter.fromProperty(property), null));
              }
            });
  }

  private Map<String, Property> nestedProperties(Property property) {
    if (property == null || property._kind() == null) {
      return Collections.emptyMap();
    }
    switch (property._kind()) {
      case Object:
        return property.object().properties() == null
            ? Collections.emptyMap()
            : property.object().properties();
      case Nested:
        return property.nested().properties() == null
            ? Collections.emptyMap()
            : property.nested().properties();
      default:
        return Collections.emptyMap();
    }
  }

  private RestClient createRestClient(Map<String, String> config) {
    Preconditions.checkArgument(config.containsKey(HOSTS), "Missing required config: %s", HOSTS);
    int connectTimeout =
        parseTimeout(config.get(CONNECTION_TIMEOUT_MS), CONNECTION_TIMEOUT_MS, 5000);
    int socketTimeout = parseTimeout(config.get(SOCKET_TIMEOUT_MS), SOCKET_TIMEOUT_MS, 30000);

    RestClientBuilder builder =
        RestClient.builder(parseHosts(config.get(HOSTS)).toArray(new HttpHost[0]))
            .setRequestConfigCallback(
                requestConfigBuilder ->
                    requestConfigBuilder
                        .setConnectTimeout(connectTimeout)
                        .setSocketTimeout(socketTimeout));

    String username = trimToNull(config.get(USERNAME));
    String password = trimToNull(config.get(PASSWORD));
    Preconditions.checkArgument(
        !(username == null && password != null),
        "Missing required config: %s when %s is provided",
        USERNAME,
        PASSWORD);
    if (username != null && password != null) {
      CredentialsProvider credentialsProvider = new BasicCredentialsProvider();
      credentialsProvider.setCredentials(
          AuthScope.ANY, new UsernamePasswordCredentials(username, password));
      builder.setHttpClientConfigCallback(
          httpClientBuilder ->
              httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider));
    }
    return builder.build();
  }

  private int parseTimeout(String rawValue, String key, int defaultValue) {
    if (rawValue == null || rawValue.trim().isEmpty()) {
      return defaultValue;
    }
    int timeout = Integer.parseInt(rawValue.trim());
    Preconditions.checkArgument(timeout > 0, "%s must be > 0", key);
    return timeout;
  }

  private void assertCatalog(Namespace namespace) {
    String[] levels = namespace.levels();
    Preconditions.checkArgument(levels.length >= 2, "Invalid namespace: %s", namespace);
    String catalogName = levels[levels.length - 1];
    if (!Objects.equals(catalogName, info.name())) {
      throw new NoSuchCatalogException("No such catalog: %s", catalogName);
    }
  }

  private void assertCatalogWithSchema(Namespace namespace) throws NoSuchSchemaException {
    String[] levels = namespace.levels();
    Preconditions.checkArgument(levels.length >= 3, "Invalid namespace: %s", namespace);
    String catalogName = levels[levels.length - 2];
    if (!Objects.equals(catalogName, info.name())) {
      throw new NoSuchCatalogException("No such catalog: %s", catalogName);
    }
    assertDefaultSchema(levels[levels.length - 1]);
  }

  private void assertDefaultSchema(String schemaName) throws NoSuchSchemaException {
    if (!ELASTICSEARCH_SCHEMA_NAME.equals(schemaName)) {
      throw new NoSuchSchemaException("No such schema: %s", schemaName);
    }
  }

  private String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private String currentUser() {
    return PrincipalUtils.getCurrentPrincipal().getName();
  }
}
