---
title: "HBase catalog"
slug: /hbase-catalog
keywords:
- hbase
- nosql
- metadata
license: "This software is licensed under the Apache License version 2."
---

## Introduction

Apache Gravitino provides an HBase catalog for HBase metadata discovery with query-oriented catalog capabilities.

## Catalog

### Catalog capabilities

- Gravitino catalog type is `relational`.
- HBase `namespace` maps to Gravitino `schema`.
- HBase `table` maps to Gravitino `table`.
- HBase `column family` is exposed as Gravitino `column`.

### Catalog properties

Besides the [common catalog properties](./gravitino-server-config.md#apache-gravitino-catalog-properties-configuration), the HBase catalog supports:

| Configuration item | Description | Default value | Required | Since Version |
|--------------------|-------------|---------------|----------|---------------|
| `hbase.zookeeper.quorum` | The ZooKeeper quorum list for HBase cluster. | (none) | Yes | 1.0.0 |
| `hbase.zookeeper.property.clientPort` | The ZooKeeper client port for HBase cluster. | `2181` | No | 1.0.0 |
| `zookeeper.znode.parent` | The ZooKeeper znode parent path for HBase cluster. | `/hbase` | No | 1.0.0 |
| `hbase.rpc.timeout` | The HBase RPC timeout in milliseconds. | `60000` | No | 1.0.0 |
| `hbase.client.operation.timeout` | The HBase client operation timeout in milliseconds. | `120000` | No | 1.0.0 |

## Schema

### Schema capabilities

- Lists and loads schema metadata from HBase namespaces.
- Creating, altering, and dropping schema are not supported.

## Table

### Table capabilities

- Lists and loads table metadata from HBase tables.
- Exposes `_rowkey` and column families as table columns.
- Creating, altering, and dropping table are not supported.

### Table properties

- `hbase.table.namespace`: HBase namespace of the table.
- `hbase.table.name`: HBase table name.
- `hbase.table.qualified-name`: Full HBase table name.
