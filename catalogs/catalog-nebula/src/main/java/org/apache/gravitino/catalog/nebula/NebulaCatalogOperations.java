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

import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.CA_SIGNED;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.CONNECTION_TIMEOUT_MS;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.ENABLE_SSL;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.HOSTS;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.PASSWORD;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.SSL_CA_CERT_FILE;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.SSL_CERT_FILE;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.SSL_KEY_FILE;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.SSL_KEY_PASSWORD;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.SSL_MODE;
import static org.apache.gravitino.catalog.nebula.NebulaCatalogPropertiesMetadata.USER;
import static org.apache.gravitino.catalog.nebula.NebulaTablePropertiesMetadata.EDGE;
import static org.apache.gravitino.catalog.nebula.NebulaTablePropertiesMetadata.NEBULA_TABLE_KIND;
import static org.apache.gravitino.catalog.nebula.NebulaTablePropertiesMetadata.TAG;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Lists;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NebulaCatalogOperations implements CatalogOperations, SupportsSchemas, TableCatalog {

  private static final Logger LOG = LoggerFactory.getLogger(NebulaCatalogOperations.class);

  private static final String HOST_ADDRESS_CLASS =
      "com.vesoft.nebula.client.graph.data.HostAddress";
  private static final String CA_SIGNED_SSL_CLASS =
      "com.vesoft.nebula.client.graph.data.CASignedSSLParam";
  private static final String NEBULA_POOL_CLASS = "com.vesoft.nebula.client.graph.net.NebulaPool";
  private static final String NEBULA_POOL_CONFIG_CLASS =
      "com.vesoft.nebula.client.graph.NebulaPoolConfig";
  private static final String METHOD_EXECUTE = "execute";

  private final NebulaTypeConverter typeConverter = new NebulaTypeConverter();

  private CatalogInfo info;
  private String user;
  private String password;
  private Object nebulaPool;

  @Override
  public void initialize(
      Map<String, String> config, CatalogInfo info, HasPropertyMetadata propertiesMetadata)
      throws RuntimeException {
    this.info = info;
    validateConfig(config);
    this.user = config.get(USER);
    this.password = config.get(PASSWORD);
    this.nebulaPool = initPool(config);
  }

  @Override
  public void testConnection(
      NameIdentifier catalogIdent,
      Catalog.Type type,
      String provider,
      String comment,
      Map<String, String> properties) {
    try {
      executeQuery("SHOW SPACES");
    } catch (Exception e) {
      throw new ConnectionFailedException(e, "Failed to connect Nebula: %s", e.getMessage());
    }
  }

  @Override
  public NameIdentifier[] listSchemas(Namespace namespace) throws NoSuchCatalogException {
    assertCatalog(namespace);
    List<List<String>> rows = executeQuery("SHOW SPACES");
    return rows.stream()
        .filter(row -> !row.isEmpty())
        .map(row -> NameIdentifier.of(namespace, normalizeIdentifier(row.get(0))))
        .toArray(NameIdentifier[]::new);
  }

  @Override
  public Schema createSchema(NameIdentifier ident, String comment, Map<String, String> properties)
      throws NoSuchCatalogException, SchemaAlreadyExistsException {
    throw new UnsupportedOperationException("Nebula catalog does not support create schema.");
  }

  @Override
  public Schema loadSchema(NameIdentifier ident) throws NoSuchSchemaException {
    String schemaName = ident.name();
    if (!spaceExists(schemaName)) {
      throw new NoSuchSchemaException("No such schema: %s", ident);
    }
    return NebulaSchema.builder()
        .withName(schemaName)
        .withComment(null)
        .withProperties(Collections.emptyMap())
        .withAuditInfo(AuditInfo.EMPTY)
        .build();
  }

  @Override
  public Schema alterSchema(NameIdentifier ident, SchemaChange... changes)
      throws NoSuchSchemaException {
    throw new UnsupportedOperationException("Nebula catalog does not support alter schema.");
  }

  @Override
  public boolean dropSchema(NameIdentifier ident, boolean cascade) throws NonEmptySchemaException {
    throw new UnsupportedOperationException("Nebula catalog does not support drop schema.");
  }

  @Override
  public NameIdentifier[] listTables(Namespace namespace) throws NoSuchSchemaException {
    String schema = NameIdentifier.of(namespace.levels()).name();
    if (!spaceExists(schema)) {
      throw new NoSuchSchemaException("No such schema: %s", schema);
    }

    List<String> tagTables = queryObjectsInSpace(schema, "SHOW TAGS");
    List<String> edgeTables = queryObjectsInSpace(schema, "SHOW EDGES");
    List<NameIdentifier> tables = new ArrayList<>(tagTables.size() + edgeTables.size());
    tagTables.forEach(t -> tables.add(NameIdentifier.of(namespace, t)));
    edgeTables.forEach(t -> tables.add(NameIdentifier.of(namespace, t)));
    return tables.toArray(new NameIdentifier[0]);
  }

  @Override
  public Table loadTable(NameIdentifier ident) throws NoSuchTableException {
    String schema = NameIdentifier.of(ident.namespace().levels()).name();
    if (!spaceExists(schema)) {
      throw new NoSuchTableException("No such table: %s", ident);
    }

    String table = ident.name();
    Set<String> tags =
        queryObjectsInSpace(schema, "SHOW TAGS").stream().collect(Collectors.toSet());
    String kind = TAG;
    if (!tags.contains(table)) {
      Set<String> edges =
          queryObjectsInSpace(schema, "SHOW EDGES").stream().collect(Collectors.toSet());
      if (!edges.contains(table)) {
        throw new NoSuchTableException("No such table: %s", ident);
      }
      kind = EDGE;
    }

    List<List<String>> columnRows =
        queryRowsInSpace(
            schema, String.format("DESCRIBE %s `%s`", kind.toUpperCase(Locale.ROOT), table));

    Column[] columns =
        columnRows.stream()
            .filter(row -> row.size() >= 2)
            .map(
                row ->
                    Column.of(
                        normalizeIdentifier(row.get(0)),
                        typeConverter.fromNebulaType(row.get(1)),
                        null))
            .toArray(Column[]::new);

    return NebulaTable.builder()
        .withName(table)
        .withColumns(columns)
        .withComment(null)
        .withProperties(ImmutableMap.of(NEBULA_TABLE_KIND, kind))
        .withPartitioning(new Transform[0])
        .withSortOrders(new SortOrder[0])
        .withDistribution(Distributions.NONE)
        .withIndexes(new Index[0])
        .withAuditInfo(
            AuditInfo.builder().withCreator(currentUser()).withCreateTime(Instant.now()).build())
        .build();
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
    throw new UnsupportedOperationException("Nebula catalog does not support create table.");
  }

  @Override
  public Table alterTable(NameIdentifier ident, TableChange... changes)
      throws NoSuchTableException, IllegalArgumentException {
    throw new UnsupportedOperationException("Nebula catalog does not support alter table.");
  }

  @Override
  public boolean dropTable(NameIdentifier ident) {
    throw new UnsupportedOperationException("Nebula catalog does not support drop table.");
  }

  @Override
  public void close() {
    if (nebulaPool != null) {
      try {
        Method closeMethod = nebulaPool.getClass().getMethod("close");
        closeMethod.invoke(nebulaPool);
      } catch (Exception e) {
        LOG.warn("Failed to close Nebula pool", e);
      } finally {
        nebulaPool = null;
      }
    }
  }

  static List<HostPort> parseHostPorts(String hostList) {
    Preconditions.checkArgument(
        StringUtils.isNotBlank(hostList), "Missing required config: %s", HOSTS);
    List<String> hosts =
        Arrays.stream(hostList.split(","))
            .map(String::trim)
            .filter(StringUtils::isNotBlank)
            .collect(Collectors.toList());
    Preconditions.checkArgument(!hosts.isEmpty(), "No valid Nebula addresses found in %s", HOSTS);

    List<HostPort> result = Lists.newArrayListWithCapacity(hosts.size());
    for (String host : hosts) {
      String[] parts = host.split(":");
      Preconditions.checkArgument(parts.length == 2, "Invalid Nebula address: %s", host);
      String ip = parts[0].trim();
      String port = parts[1].trim();
      Preconditions.checkArgument(StringUtils.isNotBlank(ip), "Invalid Nebula host: %s", host);
      int parsedPort = Integer.parseInt(port);
      Preconditions.checkArgument(
          parsedPort > 0 && parsedPort <= 65535, "Invalid Nebula port: %s", host);
      result.add(new HostPort(ip, parsedPort));
    }
    return result;
  }

  static String normalizeIdentifier(String raw) {
    if (raw == null) {
      return null;
    }
    String value = raw.trim();
    if (value.length() >= 2) {
      if ((value.startsWith("\"") && value.endsWith("\""))
          || (value.startsWith("`") && value.endsWith("`"))
          || (value.startsWith("'") && value.endsWith("'"))) {
        return value.substring(1, value.length() - 1);
      }
    }
    return value;
  }

  private void validateConfig(Map<String, String> config) {
    Preconditions.checkArgument(config.containsKey(HOSTS), "Missing required config: %s", HOSTS);
    Preconditions.checkArgument(config.containsKey(USER), "Missing required config: %s", USER);
    Preconditions.checkArgument(
        config.containsKey(PASSWORD), "Missing required config: %s", PASSWORD);

    int timeout =
        Integer.parseInt(
            Optional.ofNullable(config.get(CONNECTION_TIMEOUT_MS)).orElse(String.valueOf(30000)));
    Preconditions.checkArgument(timeout > 0, "%s must be > 0", CONNECTION_TIMEOUT_MS);

    String sslMode = Optional.ofNullable(config.get(SSL_MODE)).orElse(CA_SIGNED);
    Preconditions.checkArgument(
        CA_SIGNED.equalsIgnoreCase(sslMode), "Nebula SSL mode only supports %s", CA_SIGNED);

    boolean enableSsl =
        Boolean.parseBoolean(Optional.ofNullable(config.get(ENABLE_SSL)).orElse("true"));
    Preconditions.checkArgument(enableSsl, "%s must be true for Nebula CA_SIGNED mode", ENABLE_SSL);
    Preconditions.checkArgument(
        StringUtils.isNotBlank(config.get(SSL_CA_CERT_FILE)),
        "Missing required config for CA_SIGNED SSL: %s",
        SSL_CA_CERT_FILE);
  }

  private Object initPool(Map<String, String> config) {
    try {
      int timeout =
          Integer.parseInt(
              Optional.ofNullable(config.get(CONNECTION_TIMEOUT_MS)).orElse(String.valueOf(30000)));
      Class<?> poolConfigClass = Class.forName(NEBULA_POOL_CONFIG_CLASS);
      Object poolConfig = poolConfigClass.getDeclaredConstructor().newInstance();
      invokeIfPresent(poolConfig, "setMaxConnSize", Integer.class, 10);
      invokeIfPresent(poolConfig, "setConnectionTimeout", Integer.class, timeout);
      invokeIfPresent(poolConfig, "setTimeout", Integer.class, timeout);
      invokeIfPresent(poolConfig, "setEnableSsl", Boolean.class, true);
      invokeIfPresent(poolConfig, "setEnableSsl", boolean.class, true);
      Object sslParam = buildCaSignedSslParam(config);
      if (sslParam != null) {
        invokeIfPresent(poolConfig, "setSslParam", sslParam.getClass(), sslParam);
      }

      Class<?> poolClass = Class.forName(NEBULA_POOL_CLASS);
      Object pool = poolClass.getDeclaredConstructor().newInstance();

      Class<?> hostAddressClass = Class.forName(HOST_ADDRESS_CLASS);
      Constructor<?> hostCtor = hostAddressClass.getConstructor(String.class, int.class);
      List<Object> hosts = new ArrayList<>();
      for (HostPort host : parseHostPorts(config.get(HOSTS))) {
        hosts.add(hostCtor.newInstance(host.host, host.port));
      }

      Method initMethod = poolClass.getMethod("init", List.class, poolConfigClass);
      initMethod.invoke(pool, hosts, poolConfig);
      return pool;
    } catch (Exception e) {
      throw new RuntimeException("Failed to initialize Nebula client pool", e);
    }
  }

  private Object buildCaSignedSslParam(Map<String, String> config) {
    try {
      Class<?> sslClass = Class.forName(CA_SIGNED_SSL_CLASS);
      String ca = config.get(SSL_CA_CERT_FILE);
      String cert = config.get(SSL_CERT_FILE);
      String key = config.get(SSL_KEY_FILE);
      String keyPassword = config.get(SSL_KEY_PASSWORD);
      for (Constructor<?> constructor : sslClass.getConstructors()) {
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        if (Arrays.stream(parameterTypes).allMatch(p -> Objects.equals(p, String.class))) {
          Object[] args = buildSslCtorArgs(parameterTypes.length, ca, cert, key, keyPassword);
          if (args != null) {
            return constructor.newInstance(args);
          }
        }
      }
      throw new IllegalArgumentException("Unsupported CASignedSSLParam constructor.");
    } catch (Exception e) {
      throw new RuntimeException("Failed to build Nebula CA_SIGNED SSL param", e);
    }
  }

  private Object[] buildSslCtorArgs(
      int argSize, String ca, String cert, String key, String keyPassword) {
    if (argSize == 1) {
      return new Object[] {ca};
    }
    if (argSize == 2 && StringUtils.isNotBlank(cert)) {
      return new Object[] {ca, cert};
    }
    if (argSize == 3 && StringUtils.isNotBlank(cert) && StringUtils.isNotBlank(key)) {
      return new Object[] {ca, cert, key};
    }
    if (argSize == 4
        && StringUtils.isNotBlank(cert)
        && StringUtils.isNotBlank(key)
        && StringUtils.isNotBlank(keyPassword)) {
      return new Object[] {ca, cert, key, keyPassword};
    }
    return null;
  }

  private void assertCatalog(Namespace namespace) {
    String catalogName = NameIdentifier.of(namespace.levels()).name();
    if (!catalogName.equals(info.name())) {
      throw new NoSuchCatalogException("No such catalog: %s", catalogName);
    }
  }

  private boolean spaceExists(String space) {
    return executeQuery("SHOW SPACES").stream()
        .filter(row -> !row.isEmpty())
        .map(row -> normalizeIdentifier(row.get(0)))
        .anyMatch(space::equals);
  }

  private List<String> queryObjectsInSpace(String space, String statement) {
    return queryRowsInSpace(space, statement).stream()
        .filter(row -> !row.isEmpty())
        .map(row -> normalizeIdentifier(row.get(0)))
        .collect(Collectors.toList());
  }

  private List<List<String>> queryRowsInSpace(String space, String statement) {
    String query = String.format("USE `%s`; %s", space, statement);
    return executeQuery(query);
  }

  private List<List<String>> executeQuery(String nGql) {
    Object session = null;
    try {
      session = acquireSession();
      Object resultSet =
          session.getClass().getMethod(METHOD_EXECUTE, String.class).invoke(session, nGql);
      assertQuerySucceeded(resultSet, nGql);
      return extractRows(resultSet);
    } catch (Exception e) {
      throw new RuntimeException("Failed to execute Nebula query: " + nGql, e);
    } finally {
      releaseSession(session);
    }
  }

  private Object acquireSession() throws Exception {
    Method getSession =
        nebulaPool.getClass().getMethod("getSession", String.class, String.class, boolean.class);
    return getSession.invoke(nebulaPool, user, password, false);
  }

  private void releaseSession(Object session) {
    if (session == null) {
      return;
    }
    try {
      Method release = session.getClass().getMethod("release");
      release.invoke(session);
    } catch (Exception e) {
      LOG.warn("Failed to release Nebula session", e);
    }
  }

  private void assertQuerySucceeded(Object resultSet, String nGql) throws Exception {
    Method isSucceeded = resultSet.getClass().getMethod("isSucceeded");
    boolean success = (boolean) isSucceeded.invoke(resultSet);
    if (!success) {
      String error = invokeString(resultSet, "getErrorMessage").orElse("unknown");
      throw new RuntimeException(String.format("Nebula query failed: %s, error: %s", nGql, error));
    }
  }

  private List<List<String>> extractRows(Object resultSet) throws Exception {
    Method rowsSizeMethod = resultSet.getClass().getMethod("rowsSize");
    Method rowValuesMethod = resultSet.getClass().getMethod("rowValues", int.class);
    int rows = (int) rowsSizeMethod.invoke(resultSet);
    List<List<String>> result = new ArrayList<>(rows);
    for (int i = 0; i < rows; i++) {
      Object record = rowValuesMethod.invoke(resultSet, i);
      Iterable<?> values = resolveValues(record);
      List<String> row = new ArrayList<>();
      for (Object value : values) {
        row.add(normalizeIdentifier(convertValue(value)));
      }
      result.add(row);
    }
    return result;
  }

  private Iterable<?> resolveValues(Object record) {
    if (record == null) {
      return Collections.emptyList();
    }
    try {
      Method values = record.getClass().getMethod("values");
      Object valueObject = values.invoke(record);
      if (valueObject instanceof Iterable) {
        return (Iterable<?>) valueObject;
      }
    } catch (Exception e) {
      return Collections.emptyList();
    }
    if (record instanceof Iterable) {
      return (Iterable<?>) record;
    }
    return Collections.emptyList();
  }

  private String convertValue(Object value) {
    if (value == null) {
      return null;
    }
    for (String methodName :
        Arrays.asList(
            "asString", "asLong", "asBoolean", "asDouble", "asDate", "asTime", "asDateTime")) {
      try {
        Method method = value.getClass().getMethod(methodName);
        Object result = method.invoke(value);
        if (result != null) {
          return String.valueOf(result);
        }
      } catch (Exception e) {
        LOG.debug("Failed to convert Nebula value with method {}", methodName, e);
      }
    }
    return String.valueOf(value);
  }

  private Optional<String> invokeString(Object target, String method) {
    try {
      Method m = target.getClass().getMethod(method);
      Object value = m.invoke(target);
      return Optional.ofNullable(value).map(String::valueOf);
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  private void invokeIfPresent(Object target, String methodName, Class<?> paramType, Object value) {
    try {
      Method method = target.getClass().getMethod(methodName, paramType);
      method.invoke(target, value);
    } catch (Exception e) {
      LOG.debug("Nebula client config method {} is not available", methodName, e);
    }
  }

  private String currentUser() {
    return PrincipalUtils.getCurrentPrincipal().getName();
  }

  static class HostPort {
    final String host;
    final int port;

    HostPort(String host, int port) {
      this.host = host;
      this.port = port;
    }
  }
}
