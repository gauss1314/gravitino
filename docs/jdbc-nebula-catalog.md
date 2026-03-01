---
title: "Nebula catalog"
slug: /jdbc-nebula-catalog
keywords:
- jdbc
- Nebula
- metadata
license: "This software is licensed under the Apache License version 2."
---

## Introduction

Apache Gravitino provides the ability to manage Nebula Graph metadata through a JDBC catalog.

The Nebula catalog in this version is an MVP with these core mappings:

- Gravitino schema maps to Nebula `space`.
- Gravitino table maps to Nebula `tag` or `edge`.
- Nebula tags are exposed as tables named `tag__<name>`.
- Nebula edges are exposed as tables named `edge__<name>`.

## Catalog

### Catalog capabilities

- Catalog provider: `jdbc-nebula`.
- Supports metadata management for Nebula Graph 3.x.
- Supports schema DDL (`createSchema`, `dropSchema`, `listSchemas`, `loadSchema`).
- Supports read-only table metadata operations (`listTables`, `loadTable`).
- Does not support table DDL in this MVP.

### Catalog properties

Any property that isn't defined by Gravitino can pass to Nebula data source by adding `gravitino.bypass.` prefix as a catalog property.

If you use JDBC catalog, you must provide `jdbc-url`, `jdbc-driver`, `jdbc-database`, `jdbc-user` and `jdbc-password` in catalog properties.
Besides the [common catalog properties](./gravitino-server-config.md#apache-gravitino-catalog-properties-configuration), the Nebula catalog has the following properties:

| Configuration item      | Description                                                                                  | Default value | Required | Since Version |
|-------------------------|----------------------------------------------------------------------------------------------|---------------|----------|---------------|
| `jdbc-url`              | JDBC URL for connecting to Nebula. For example, `jdbc:nebula://localhost:9669/default`.    | (none)        | Yes      | 1.2.0         |
| `jdbc-driver`           | The driver of the JDBC connection. For example, `com.vesoft.nebula.jdbc.NebulaDriver`.     | (none)        | Yes      | 1.2.0         |
| `jdbc-database`         | Bootstrap graph space used for initial connection. For example, `default`.                 | (none)        | Yes      | 1.2.0         |
| `jdbc-user`             | The JDBC user name.                                                                          | (none)        | Yes      | 1.2.0         |
| `jdbc-password`         | The JDBC password.                                                                           | (none)        | Yes      | 1.2.0         |
| `jdbc.pool.min-size`    | The minimum number of connections in the pool.                                               | `2`           | No       | 1.2.0         |
| `jdbc.pool.max-size`    | The maximum number of connections in the pool.                                               | `10`          | No       | 1.2.0         |
| `jdbc.pool.max-wait-ms` | The maximum duration that the pool waits for a connection to be returned.                   | `30000`       | No       | 1.2.0         |

:::note
The Nebula catalog internally forces `jdbc.pool.test-on-borrow=false` to avoid incompatible validation SQL during connection checks.
:::

:::caution
You must download the corresponding Nebula JDBC driver to the `catalogs/jdbc-nebula/libs` directory.
:::

### Catalog operations

Please refer to [Manage Relational Metadata Using Gravitino](./manage-relational-metadata-using-gravitino.md#catalog-operations) for more details.

## Schema

### Schema capabilities

- Gravitino schema corresponds to Nebula `space`.
- Supports creating schema.
- Supports dropping schema.
- Supports cascade dropping schema.
- Does not support schema comments.

### Schema properties

Nebula schema creation requires these properties:

| Property name     | Description                                                     | Required |
|-------------------|-----------------------------------------------------------------|----------|
| `partition_num`   | Partition number in `CREATE SPACE`.                             | Yes      |
| `replica_factor`  | Replica factor in `CREATE SPACE`.                               | Yes      |
| `vid_type`        | VID type in `CREATE SPACE`, such as `FIXED_STRING(32)` or `INT64`. | Yes      |

### Schema operations

Please refer to [Manage Relational Metadata Using Gravitino](./manage-relational-metadata-using-gravitino.md#schema-operations) for more details.

## Table

### Table capabilities

- Gravitino table corresponds to Nebula `tag` or `edge`.
- Table name format is `tag__<name>` or `edge__<name>`.
- Supports read-only table metadata loading.
- Table write operations are not supported in this MVP (`create`, `alter`, `drop`, `rename`, `purge`).

### Table properties

Loaded tables include these read-only properties:

| Property name          | Description                           |
|------------------------|---------------------------------------|
| `nebula.object.type`   | Nebula object type: `tag` or `edge`. |
| `nebula.object.name`   | Original Nebula object name.          |

### Table column types

The Nebula catalog maps these common Nebula types to Gravitino built-in types:

| Nebula type                     | Gravitino type        |
|---------------------------------|-----------------------|
| `bool`                          | `Boolean`             |
| `int` / `int32`                 | `Integer`             |
| `int64`                         | `Long`                |
| `float`                         | `Float`               |
| `double`                        | `Double`              |
| `string`                        | `String`              |
| `fixed_string(n)`               | `VarChar(n)`          |
| `date`                          | `Date`                |
| `time`                          | `Time`                |
| `datetime` / `timestamp`        | `Timestamp`           |

Types not listed above are mapped to Gravitino [External Type](./manage-relational-metadata-using-gravitino.md#external-type), for example: `list`, `set`, `map`, `path`, `vertex`, `edge`, `geography`, `duration`.

### Table operations

Please refer to [Manage Relational Metadata Using Gravitino](./manage-relational-metadata-using-gravitino.md#table-operations) for more details.
