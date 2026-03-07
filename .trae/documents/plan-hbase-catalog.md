# Apache Gravitino `catalog-hbase` 实施计划（仅 Catalog 能力，支持查询）

## 1. 目标与范围

- 目标：在 Apache Gravitino 中新增 `catalog-hbase`，提供 HBase 数据源的 Catalog 扩展能力。
- 范围：仅实现 HBase Catalog 侧能力（元数据建模、连接、schema/table 发现与加载、查询前置能力）；不做 Web UI 适配。
- 成果导向：优先满足“可查询”所需最小能力，写入类 DDL 能力按 capability 明确限制。

## 2. 项目与扩展机制梳理（与本任务直接相关）

### 2.1 Gravitino 大体功能

- Gravitino 是统一元数据管理层，抽象层级为 `metalake -> catalog -> schema -> table`，屏蔽异构数据源差异。
- Catalog 通过插件机制扩展：`CatalogProvider`（shortName）+ `BaseCatalog` + `CatalogOperations`。
- 服务端通过 `ServiceLoader` 按 provider 动态加载模块，catalog 模块在发行包中独立分发到 `distribution/package/catalogs/<provider>/`。
- 查询执行通常由 Spark/Flink/Trino 等引擎完成，Gravitino 侧负责查询所需的元数据暴露与连接治理。

### 2.2 现有 catalog 扩展模式

- `catalog-hive`：展示了非 JDBC 外部系统 catalog 的完整套路（provider、operations、properties metadata、服务注册、构建拷贝、单测/集测）。
- `catalog-jdbc-*`：展示了关系型 catalog 的标准能力边界、可配置项管理、类型映射与测试策略。
- `catalog-nebula`：展示了“非传统关系模型但归于 RELATIONAL 分类”的建模与只读能力约束方式。

### 2.3 当前 HBase 现状

- 仓库内暂无 `catalog-hbase` 模块与 provider 注册。
- 无 HBase catalog 文档、OpenAPI provider 枚举、CLI provider 映射。
- 无 HBase 测试容器基础设施，需要先落地单测，集成测试按能力分阶段补齐。

## 3. HBase Catalog 建模方案（MVP）

### 3.1 Catalog 类型与对象映射

- catalog 类型：`Catalog.Type.RELATIONAL`（复用现有 schema/table 抽象与连接器链路）。
- HBase `namespace` -> Gravitino `schema`。
- HBase `table` -> Gravitino `table`。
- HBase `column family/qualifier` -> Gravitino `column`（MVP 先保证可加载表结构与列信息，复杂动态列用降级策略）。

### 3.2 查询优先能力边界

- MVP 必备：`listSchemas`、`schemaExists`、`loadSchema`、`listTables`、`tableExists`、`loadTable`、`testConnection`。
- 非 MVP（先不实现或显式不支持）：`create/alter/drop schema`、`create/alter/drop table`、复杂分区与索引能力。
- 对不支持操作统一抛 `UnsupportedOperationException`，并与 capability 声明严格一致。

### 3.3 类型与列建模策略

- 优先映射：`rowkey`（保留字段）+ 各 column family（必要时包含 qualifier 展开策略）。
- HBase 原生弱结构特性与 Gravitino 强结构抽象存在差异，采用“可解析精确映射 + 不可解析降级 ExternalType/UnparsedType”。
- 在文档中明确此映射限制，确保用户对“可查询”的语义预期一致。

## 4. 详细实施步骤（执行阶段按顺序）

### 步骤 1：创建模块与工程接入

1. 新增模块目录：`catalogs/catalog-hbase`（main/test/resources 标准结构）。
2. 新增 `catalogs/catalog-hbase/build.gradle.kts`，对齐 `catalog-hive`/`catalog-nebula` 的打包与依赖风格。
3. 在 `settings.gradle.kts` 注册 `catalogs:catalog-hbase`。
4. 在根构建聚合任务中接入 `:catalogs:catalog-hbase:copyLibAndConfig`，确保发行包可产出 libs/conf。

### 步骤 2：实现 Provider 与能力声明

1. 新增 `HBaseCatalog`（`shortName()` 返回 `hbase`）。
2. 新增 `HBaseCatalogCapability`，声明 schema/table 的支持矩阵与不支持能力。
3. 新增 `HBaseCatalogPropertiesMetadata`（可选补充 schema/table metadata），定义必填项、默认值与校验规则。

### 步骤 3：实现核心 Operations

1. 新增 `HBaseCatalogOperations`，实现 `CatalogOperations`、`SupportsSchemas`、`TableCatalog`。
2. 在 `initialize(...)` 解析并校验连接参数，初始化 HBase client（连接池/配置对象）。
3. 在 `testConnection(...)` 执行最小探测（如列举 namespace/table）并统一异常转换。
4. 在 `close()` 正确释放客户端资源，避免类加载器与连接泄漏。

### 步骤 4：实现元数据映射

1. Schema 侧：实现 namespace 的列举、存在性检查、加载。
2. Table 侧：实现 table 的列举、存在性检查、加载。
3. Column 侧：从 table descriptor 提取 family/qualifier 信息，构建 Gravitino `Column[]`。
4. 类型转换：新增或内聚 `HBaseTypeConverter`，统一处理基础类型与降级类型。

### 步骤 5：资源与服务注册

1. 新增 `src/main/resources/META-INF/services/org.apache.gravitino.CatalogProvider` 注册 `HBaseCatalog`。
2. 新增默认配置模板 `hbase.conf`（如 zk quorum、client port、znode parent、可选认证键）。
3. 校验发行目录产物：`distribution/package/catalogs/hbase/{libs,conf}`。

### 步骤 6：生态与文档接入（不含 Web UI）

1. 新增用户文档 `docs/hbase-catalog.md`（配置、映射、能力边界、限制、示例）。
2. 更新 `docs/gravitino-server-config.md` 的 provider 列表，纳入 `hbase`。
3. 更新 `docs/open-api/catalogs.yaml` 的 provider 枚举（如有枚举约束）。
4. 更新 CLI provider 映射（如 `clients/cli` 存在静态 provider 列表）。

### 步骤 7：测试与验证

1. 单元测试：
   - `TestHBaseCatalog`（provider/capability/metadata 行为）。
   - `TestHBaseCatalogOperations`（初始化、连接探测、schema/table 映射、异常处理、关闭资源）。
2. 先行保证模块级测试通过：`./gradlew :catalogs:catalog-hbase:test`。
3. 运行格式与静态检查：`./gradlew spotlessCheck`（必要时 `spotlessApply`）。
4. 验证打包：检查 `copyLibAndConfig` 产物是否完整。
5. 若仓库已有可复用 HBase 容器方案则补 IT；若无，先提交单测与可扩展 IT 预留点。

## 5. 关键设计决策

- 决策 A：独立 `catalog-hbase` 模块，不复用 `catalog-jdbc-common`。
  - 原因：HBase 非 JDBC 模型，连接与元数据读取路径与 JDBC catalog 差异大。
- 决策 B：先交付查询所需只读链路，再评估 DDL 扩展。
  - 原因：符合“能支持查询即可”的目标，降低首版复杂度与风险。
- 决策 C：采用“结构化优先 + 降级兜底”列/类型策略。
  - 原因：兼顾 HBase 灵活模型与 Gravitino 统一抽象，避免错误强约束。

## 6. 风险与应对

- 风险 1：HBase 动态列与 Gravitino 固定列模型天然不匹配。
  - 应对：MVP 先以 descriptor 可见结构建模，动态列用降级类型并在文档说明。
- 风险 2：HBase 依赖版本与现有模块依赖冲突。
  - 应对：在 `catalog-hbase` 内做最小依赖集和必要的依赖排除，保持模块隔离。
- 风险 3：缺少现成 HBase 集成测试容器导致端到端验证不足。
  - 应对：先完善高覆盖单测并设计可插拔 IT 基础，后续增量补齐容器化 IT。

## 7. 交付清单（执行完成后应具备）

- 新模块：`catalogs/catalog-hbase`（源码、resources、测试、构建脚本）。
- 工程接入：`settings.gradle.kts` 与打包链路接入完成。
- 文档接入：`docs/hbase-catalog.md` + server config/OpenAPI/CLI 相关更新。
- 质量结果：模块测试通过、格式检查通过、发行包目录可见 hbase libs/conf。
