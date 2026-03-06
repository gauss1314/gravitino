# Apache Gravitino `catalog-nebula` 设计与实施计划

## 1. 项目功能梳理（面向本任务）

### 1.1 Gravitino 大体能力

* Gravitino 是统一元数据管理层，核心目标是跨多种数据源提供统一 catalog/schema/table 等元数据抽象与治理能力。

* 通过 `CatalogProvider` + `CatalogOperations` 插件机制扩展不同数据源 catalog。

* 服务端通过 `ServiceLoader` 按 provider `shortName` 动态加载 catalog 实现，不同 catalog 由各自模块独立打包并分发到 `distribution/package/catalogs/*`。

* 查询执行通常在计算引擎侧（Spark/Flink/Trino）完成，Gravitino 侧重点是元数据建模、连接管理、权限与治理。

### 1.2 与本任务直接相关的扩展点

* catalog 类型使用 `Catalog.Type.RELATIONAL`。

* 实现层需提供：

  * `CatalogOperations` 生命周期（初始化、连通性校验、关闭资源）。

  * `SupportsSchemas`（schema 管理）。

  * `TableCatalog`（table 管理）。

* 对于新 provider，需完成模块注册、服务发现文件、默认配置模板、构建打包链路接入。

## 2. 现有 Catalog 扩展代码理解（以 PostgreSQL 等为参考）

### 2.1 JDBC catalog（PostgreSQL/MySQL/Doris）共性

* 通过 `JdbcCatalog` 抽象统一了类型转换、schema/table 操作、异常映射、默认值转换。

* provider 主类负责装配 converter + operations + capability。

* `build.gradle.kts` 中定义 `runtimeJars`、`copyCatalogLibs`、`copyCatalogConfig`、`copyLibAndConfig`，用于发行包组装。

* `src/main/resources/META-INF/services/org.apache.gravitino.CatalogProvider` 注册 provider。

### 2.2 PostgreSQL 特性（对 Nebula 的启发）

* `schema` 在 Gravitino 中映射数据库 schema，`table` 映射关系表。

* 通过独立 capability 限定命名规则与支持能力。

* 在 `close()` 里做驱动/客户端清理，避免类加载器泄漏。

### 2.3 非 JDBC catalog（Kafka/Hive/Iceberg）可复用模式

* 对外部系统连接初始化通常放在 `CatalogOperations.initialize(...)`。

* 配置校验在初始化阶段完成，支持 `gravitino.bypass.*` 透传。

* `testConnection(...)` 做最小可行探测（如 list 调用）并包装为统一异常。

* 资源关闭在 `close()` 中显式释放。

## 3. Nebula Catalog 建模与范围定义

### 3.1 用户给定建模（落地为系统语义）

* catalog 类型：`RELATIONAL`。

* Nebula `space` ↔ Gravitino `schema`。

* Nebula `tag/edge` ↔ Gravitino `table`。

* Nebula `vertex/edge` 数据 ↔ Gravitino 表数据（仅查询，不做 Web UI 适配）。

### 3.2 连接与安全要求

* 客户端依赖：`com.vesoft:client:3.7.0`。

* 初始化参数必须包含：

  * 图地址（`ip:port`，支持多地址）。

  * 连接超时时间。

  * SSL（CA\_SIGNED 模式）参数。

* 在 catalog properties metadata 中定义必填项、默认值、合法性检查与错误提示。

### 3.3 查询能力边界（本期）

* 本期聚焦 Nebula Catalog 元数据能力 + 可用于图查询的对象暴露（space/tag/edge）。

* 不涉及 Web UI 适配。

* 不引入与本任务无关的治理/写入增强能力（如复杂 DDL 变更、索引高级管理）。

## 4. 详细实施步骤（执行阶段按此顺序）

### 步骤 1：创建新模块骨架 `catalogs/catalog-nebula`

1. 新建模块目录与 `build.gradle.kts`，复用 catalog 模块构建约定。
2. 新建 `src/main/java`、`src/main/resources`、`src/test/java` 结构。
3. 在 `settings.gradle.kts` 注册 `catalogs:catalog-nebula`。
4. 在根 `build.gradle.kts` 的 `copyCatalogLibAndConfigs` 增加 `:catalogs:catalog-nebula:copyLibAndConfig`。

### 步骤 2：实现 Provider 与能力声明

1. 新增 `NebulaCatalog`（provider `shortName` 建议：`nebula`）。
2. 新增 `NebulaCatalogCapability`，声明 schema/table 支持矩阵与命名规则。
3. 新增 `NebulaCatalogPropertiesMetadata`、`NebulaSchemaPropertiesMetadata`、`NebulaTablePropertiesMetadata`（如 schema/table 无扩展属性则显式声明不支持或空元数据）。

### 步骤 3：实现 CatalogOperations（核心）

1. 新增 `NebulaCatalogOperations implements CatalogOperations, SupportsSchemas, TableCatalog`。
2. 在 `initialize(...)`：

   * 校验并解析连接参数（hosts、timeout、SSL CA\_SIGNED 参数）。

   * 创建 Nebula client/session pool（按 vesoft 3.7.0 推荐方式）。

   * 保存 catalog 上下文信息用于后续 namespace 映射。
3. 在 `testConnection(...)`：

   * 执行最小探测（例如 `SHOW SPACES` 或等价 API）。
4. 在 `close()`：

   * 显式关闭 client/session 资源。

### 步骤 4：实现 Nebula 与 Gravitino 的元数据映射

1. Schema 相关：

   * `listSchemas`：列举 Nebula spaces。

   * `loadSchema`：加载单个 space 元信息。

   * `createSchema/dropSchema/alterSchema`：按 Nebula 能力决定支持或抛出明确 `UnsupportedOperationException`（需与 capability 一致）。
2. Table 相关：

   * `listTables`：列举 space 下 tag + edge，统一映射为表列表。

   * `loadTable`：将 tag/edge 字段映射为 Gravitino `Column` 与 `Type`。

   * `createTable/alterTable/dropTable`：按本期“查询优先”策略，默认可先实现只读能力并对写操作抛出明确异常（或最小支持创建 tag/edge，二选一但需 capability 对齐）。
3. 类型映射：

   * 新增 `NebulaTypeConverter`（若实现上需要）将 Nebula 基础类型映射到 Gravitino 类型；不支持类型映射为 ExternalType。

### 步骤 5：资源与配置文件

1. 新增 `META-INF/services/org.apache.gravitino.CatalogProvider` 注册 `NebulaCatalog`。
2. 新增默认配置模板 `nebula.conf`，示例包含 hosts、timeout、SSL CA\_SIGNED。
3. 在模块打包任务里将 libs + conf 复制到 `distribution/package/catalogs/nebula/`。

### 步骤 6：文档与生态接入（最小必需）

1. 新增文档 `docs/nebula-catalog.md`（能力、配置、映射关系、限制）。
2. 更新 `docs/open-api/catalogs.yaml` provider 枚举（若当前接口有 provider 白名单）。
3. 视项目现状决定是否更新 CLI provider 别名表（若 CLI 对 provider 有静态枚举校验）。

### 步骤 7：测试与验证

1. 单元测试：

   * 配置校验（缺失参数、非法 hosts、SSL 参数组合错误）。

   * space/tag/edge 到 schema/table 的映射正确性。

   * 不支持操作抛错行为与 capability 一致性。
2. 集成测试：

   * 基于 Nebula 测试环境（Testcontainers 或可替代可重复环境）验证 `list/load` 基本链路。

   * 验证 `testConnection` 与资源关闭逻辑。
3. 构建验证：

   * `:catalogs:catalog-nebula:test`

   * `spotlessCheck`

   * 发行包任务检查 `distribution/package/catalogs/nebula/{libs,conf}` 产物完整。

## 5. 关键设计决策（执行阶段遵循）

* 决策 A：Nebula 采用独立 `catalog-nebula` 模块，不复用 `catalog-jdbc-common`。

  * 原因：用户指定客户端为 vesoft 原生 client，且 Nebula 语义为图数据库。

* 决策 B：优先实现“可查询所需元数据能力”，写入类 DDL 以 capability 显式约束。

  * 原因：任务目标是“支持图查询即可”，先保证稳定读链路。

* 决策 C：类型映射采用“可解析类型精确映射 + 不可解析降级 ExternalType”。

  * 原因：与现有 JDBC catalog 行为一致，兼容性更好。

## 6. 风险与应对

* 风险 1：Nebula Java client 3.7.0 的 SSL CA\_SIGNED 参数模型与项目配置抽象不一致。

  * 应对：先封装内部 `NebulaConnectionConfig`，对外保持稳定 catalog 属性命名。

* 风险 2：tag/edge 统一映射 table 后，部分表操作语义不对等。

  * 应对：在 capability 中声明限制，所有不支持操作统一抛明确信息。

* 风险 3：图查询落地依赖引擎侧 connector 能力。

  * 应对：本期先保证 catalog 侧元数据能力与查询前置条件，后续按引擎接入推进。

## 7. 交付物清单（执行阶段完成后应具备）

* 新模块：`catalogs/catalog-nebula`（含源码、资源、测试、构建脚本）。

* 根工程接入：`settings.gradle.kts`、根 `build.gradle.kts` 打包任务。

* 文档：`docs/nebula-catalog.md` 与必要的 OpenAPI/provider 枚举更新。

* 验证结果：模块测试通过、格式检查通过、发行包产物可见。

