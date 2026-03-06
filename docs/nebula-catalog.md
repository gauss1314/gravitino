---
title: "Nebula catalog"
slug: /nebula-catalog
keywords:
- nebula
- graph
- metadata
license: "This software is licensed under the Apache License version 2."
---

## Introduction

Apache Gravitino provides a Nebula catalog for graph metadata management.

## Catalog

### Catalog capabilities

- Gravitino catalog type is `relational`.
- Nebula `space` maps to Gravitino `schema`.
- Nebula `tag` and `edge` map to Gravitino `table`.
- Focuses on graph query related metadata discovery.

### Catalog properties

Besides the [common catalog properties](./gravitino-server-config.md#apache-gravitino-catalog-properties-configuration), the Nebula catalog supports:

| Configuration item | Description | Default value | Required | Since Version |
|--------------------|-------------|---------------|----------|---------------|
| `nebula.addresses` | Nebula graphd addresses, format: `ip1:port1,ip2:port2` | (none) | Yes | 1.0.0 |
| `nebula.user` | Nebula username used to create sessions | (none) | Yes | 1.0.0 |
| `nebula.password` | Nebula password used to create sessions | (none) | Yes | 1.0.0 |
| `nebula.connection-timeout-ms` | Nebula client connection timeout in milliseconds | `30000` | No | 1.0.0 |
| `nebula.ssl.enable` | Whether Nebula SSL is enabled | `true` | No | 1.0.0 |
| `nebula.ssl.mode` | Nebula SSL mode, only `CA_SIGNED` is supported | `CA_SIGNED` | No | 1.0.0 |
| `nebula.ssl.ca-signed.ca-cert-file` | CA certificate path for Nebula CA_SIGNED SSL | (none) | Yes | 1.0.0 |
| `nebula.ssl.ca-signed.cert-file` | Client certificate path for Nebula CA_SIGNED SSL | (none) | No | 1.0.0 |
| `nebula.ssl.ca-signed.key-file` | Client key path for Nebula CA_SIGNED SSL | (none) | No | 1.0.0 |
| `nebula.ssl.ca-signed.key-password` | Client key password for Nebula CA_SIGNED SSL | (none) | No | 1.0.0 |

## Schema

### Schema capabilities

- Lists and loads schema metadata from Nebula spaces.
- Creating, altering, and dropping schema are not supported.

## Table

### Table capabilities

- Lists table metadata from Nebula tags and edges.
- Loads table columns by describing the target Nebula tag or edge.
- Creating, altering, and dropping table are not supported.

### Table properties

- `nebula.table.kind`: `tag` or `edge`.
