---
title: "Elasticsearch catalog"
slug: /elasticsearch-catalog
date: 2026-3-7
keyword: elasticsearch catalog
license: "This software is licensed under the Apache License version 2."
---

## Introduction

Elasticsearch catalog is a relational catalog that provides read-only metadata mapping for Elasticsearch indexes.
One Elasticsearch catalog corresponds to one Elasticsearch cluster.

## Catalog

### Catalog properties

Besides the [common catalog properties](./gravitino-server-config.md#apache-gravitino-catalog-properties-configuration), the Elasticsearch catalog has the following properties:

| Property Name | Description | Default Value | Required | Since Version |
|---------------|-------------|---------------|----------|---------------|
| `elasticsearch.hosts` | Elasticsearch endpoints, comma-separated, for example `http://host1:9200,http://host2:9200`. | (none) | Yes | 1.0.0 |
| `elasticsearch.username` | Elasticsearch basic authentication username. | (none) | No | 1.0.0 |
| `elasticsearch.password` | Elasticsearch basic authentication password. | (none) | No | 1.0.0 |
| `elasticsearch.connection-timeout-ms` | Elasticsearch connection timeout in milliseconds. | `5000` | No | 1.0.0 |
| `elasticsearch.socket-timeout-ms` | Elasticsearch socket timeout in milliseconds. | `30000` | No | 1.0.0 |

### Catalog operations

Refer to [Catalog operations](./manage-relational-metadata-using-gravitino.md#catalog-operations) for more details.

## Schema

The Elasticsearch catalog exposes one read-only schema named `default`.

### Schema capabilities

- The `default` schema supports load and list operations.
- Create, alter, and drop schema operations are not supported.

### Schema properties

None.

### Schema operations

Refer to [Schema operations](./manage-relational-metadata-using-gravitino.md#schema-operations) for more details.

## Table

Each Elasticsearch index is mapped to one Gravitino table under the `default` schema.

### Table capabilities

- The catalog supports listing tables, checking table existence, and loading table metadata.
- Create, alter, and drop table operations are not supported.

### Table properties

| Property Name | Description | Default Value | Required | Since Version |
|---------------|-------------|---------------|----------|---------------|
| `elasticsearch.index` | The Elasticsearch index name. | (none) | No | 1.0.0 |

### Type mapping

Elasticsearch field mappings are converted to Gravitino column types:

- Primitive mappings such as `boolean`, `integer`, `long`, `float`, `double`, `date`, `binary`, `text`, and `keyword` map to corresponding Gravitino primitive types.
- `object` and `nested` mappings are flattened by dot path for column names.
- Unsupported mappings are represented as `ExternalType` to preserve compatibility.
