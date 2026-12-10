# FastDDD Framework Reference

[English](FASTDDD_REFERENCE.md) | **简体中文**

> 本文档是 FastDDD 的**按需 API 与设计参考**。新业务系统不要先全文加载：先阅读
> [新业务系统开发规范](guides/NEW_BUSINESS_SYSTEM_DEVELOPMENT_GUIDE.zh-CN.md)，遇到具体 API、SPI 或配置问题时再检索本文。

## 框架概述

FastDDD 是基于 Spring Boot 3.x 的企业级 DDD 开发框架。提供标准化的分层架构、代码生成、事件驱动、多端安全认证等能力。

**当前坐标**: `io.github.gallop.fastddd:fastddd-bom:1.0.0`（内部 v1.0，2026-09-10 发布，tag `v1.0.0`；业务项目通过 import
[`fastddd-bom`](UPGRADE_GUIDE.zh-CN.md#2-升级-fastddd-依赖import-fastddd-bom) 统一管理版本）
**Java 版本**: 21+
**Spring Boot 版本**: 3.5.16

> 版本基线与兼容线详见 [兼容矩阵](COMPATIBILITY_MATRIX.zh-CN.md)，升级步骤见 [升级指南](UPGRADE_GUIDE.zh-CN.md)。

```xml
<!-- 业务项目统一版本入口；所有 fast-ddd-* 依赖均不再写 version -->
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.github.gallop.fastddd</groupId>
      <artifactId>fastddd-bom</artifactId>
      <version>1.0.0</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```

---

## 模块依赖关系

```
fast-ddd-starter (一键引入核心五模块)
 ├── fast-ddd-common    # 基础工具、领域基类、异常、结果包装
 ├── fast-ddd-config    # 条件注解 (@ConditionalOnDev 等)
 ├── fast-ddd-model     # 数据模型基类 BasePO
 ├── fast-ddd-crud      # CRUD 服务/Repository 增强
 └── fast-ddd-web       # Web 层基类、统一响应、异常处理

fast-ddd-security-starter  # JWT 认证 + CORS + 审计日志 + 多端通道
fast-ddd-application       # CQRS 命令/查询基础设施
fast-ddd-event             # 领域事件 (同步/异步/Outbox/RocketMQ)
fast-ddd-cache             # 两级缓存 (Caffeine L1 + Redis L2)
fast-ddd-search            # 全文搜索 (SQL LIKE/FULLTEXT + Meilisearch 可选)
fast-ddd-monitor           # SQL 性能监控 + Prometheus 指标
fast-ddd-ai-spring-boot-starter       # AI/LLM 提示词模板
fast-ddd-analyzer-spring-boot-starter # 智能表分析 (领域划分)
```

**典型项目 POM 依赖选择**:
- 基础 CRUD 项目: `fast-ddd-starter` + `fast-ddd-security-starter`
- 充血模型项目: 额外引入 `fast-ddd-application` + `fast-ddd-event`
- 完整企业项目: 全部引入

---

## 两套基类体系

FastDDD 提供两套独立的基类体系，字段命名已统一：

| 字段 | BaseEntity (领域层) | BasePO (持久层) | DB 列名 |
|------|-------------------|----------------|---------|
| 创建时间 | `protected LocalDateTime createTime` | `@TableField(fill=INSERT) createTime` | `create_time` |
| 更新时间 | `protected LocalDateTime updateTime` | `@TableField(fill=INSERT_UPDATE) updateTime` | `update_time` |
| 创建人 | `protected String createUser` | `@TableField(fill=INSERT) createUser` | `create_user` |
| 更新人 | `protected String updateUser` | `@TableField(fill=INSERT_UPDATE) updateUser` | `update_user` |
| 逻辑删除 | `protected Integer deleted` | `@TableLogic Integer deleted` | `deleted` |
| 主键 | `protected ID id` (abstract getId/setId) | `protected ID id`（`ID extends Serializable`，默认 `Long`） | `id` |
| 版本号 | `VersionedEntity` 子类提供 | `VersionedPO` 子类提供 | `version` |

**version 字段按需继承**：只有数据库表有 `version` 列的实体才继承 `VersionedPO`/`VersionedEntity`，其余继承 `BasePO`/`BaseEntity`。

**统一收益**: 充血模型 Entity ↔ PO 转换时，公共字段名完全一致，BeanUtils/MapStruct 可直接拷贝。

---

## 核心基类速查

### 1. 贫血模型 — BasePO (fast-ddd-model)

```java
@TableName("t_order")
@Getter @Setter
@EqualsAndHashCode(callSuper = true)
public class Order extends BasePO<Long> {

    private String orderNo;
    private Integer status;

    // id 字段已由 BasePO 内置（强类型 Long），无需声明 @TableId / getId() / setId()
    // getId() 直接返回 Long，无需强转: Long id = entity.getId();
}
// BasePO 自动提供: id(Long), createTime, updateTime, createUser, updateUser, deleted
// createTime/updateTime/createUser/updateUser 由框架 AutoFill 自动填充
// 需要乐观锁的实体请继承 VersionedPO（自动包含 version 字段）
```

**关键规则**:
- 继承 `BasePO` 时用 `@Getter/@Setter`，不用 `@Data`（`@Data` 的 `equals/hashCode` 对 JPA/MyBatis 代理对象有副作用）
- `BasePO<ID>` 已内置强类型 `ID id` 字段（**不**携带字段级 `@TableId`），子类无需再声明 `id`、`@TableId`、`getId()`、`setId()`
- 不要在子类中重复声明 `createTime`, `updateTime`, `createUser`, `updateUser`, `deleted` — 这些已由 `AuditedPO`（`BasePO` 父类）提供
- ID 策略唯一由全局配置 `mybatis-plus.global-config.db-config.id-type`（默认 `assign_id` 雪花）决定；需要不同策略的子类自行重声明 `id` 并加 `@TableId(type=...)`
- 需要乐观锁的实体继承 `VersionedPO`（自动包含 `version` 字段 + `@Version` 注解），不需要乐观锁的直接继承 `BasePO`
- 对应 `BIGINT` 主键使用 `BasePO<Long>`；UUID/String 主键使用匹配的 `ID` 类型，并在需要时于子类声明 `@TableId(type=...)`。MyBatis-Plus 按实际类型处理读写，无需全局 `SerializableTypeHandler`

### 2. 充血模型 — AggregateRoot (fast-ddd-common)

```java
@Getter @Setter
@EqualsAndHashCode(callSuper = true)
public class Order extends AggregateRoot<Long> {
    private String orderNo;
    private Integer status;

    // 必须显式实现 getId()/setId() — 直接访问父类 protected id 字段
    @Override public Long getId() { return id; }
    @Override public void setId(Long id) { this.id = id; }

    // 领域行为
    public void pay() {
        this.status = 1;
        addDomainEvent(new OrderPaidEvent(this.id, this.orderNo));
    }
}
// BaseEntity 自动提供: createTime, updateTime, createUser, updateUser, deleted
// prePersist()/preUpdate() 自动填充时间字段
// 需要乐观锁的领域实体请继承 VersionedEntity（自动包含 version 字段）
```

**充血模型 PO 与 Entity 转换** (infrastructure 层):

```java
// PO — 持久化对象，对应数据库表
@TableName("t_order")
@Getter @Setter
@EqualsAndHashCode(callSuper = true)
public class OrderPO extends BasePO<Long> {
    // id 已由 BasePO<Long> 内置（强类型 Long，ID-003/004），无需声明
    private String orderNo;
    private Integer status;
}

// EntityMapper — PO ↔ Entity 转换器
// 由于 BaseEntity 和 BasePO 字段名统一，公共字段可直接拷贝
@Component
public class OrderEntityMapper {
    public Order toEntity(OrderPO po) {
        Order order = new Order();
        order.setId(po.getId());
        order.setOrderNo(po.getOrderNo());
        order.setStatus(po.getStatus());
        // 公共字段名一致，可使用 BeanUtils.copyProperties 或逐个设置
        order.setCreateTime(po.getCreateTime());
        order.setUpdateTime(po.getUpdateTime());
        // 如需乐观锁: order.setVersion(po.getVersion()) — PO 需继承 VersionedPO，Entity 需继承 VersionedEntity
        return order;
    }
    public OrderPO toPo(Order entity) { /* 反向映射 */ }
}

// Repository 实现
@Repository
public class OrderRepositoryImpl implements EntityRepository<Order, Long> {
    private final OrderBaseMapper baseMapper;  // extends BaseMapper<OrderPO>
    private final OrderEntityMapper entityMapper;

    @Override
    public Order save(Order entity) {
        OrderPO po = entityMapper.toPo(entity);
        if (po.getId() == null) baseMapper.insert(po);
        else baseMapper.updateById(po);
        return entityMapper.toEntity(po);
    }
}
```

**关键规则**:
- 继承 `AggregateRoot` 时用 `@Getter/@Setter`，不用 `@Data`
- 不要调用 `super.getId()` — 它是抽象方法，无实现，直接访问 `protected id` 字段
- DTO 跨包访问必须用 `private` 字段 + `@Data`

### 3. 数据层 (fast-ddd-crud)

```java
// Mapper — 继承 BaseRepository 获得通用查询方法
// BaseRepository<T> 不要求 T 继承 BasePO，任何实体都能用
public interface OrderMapper extends BaseRepository<Order> {
    // 自动继承: selectOneByField, selectListByField, existsByField, deleteByField 等
}

// 不继承 BasePO 的纯数据表也能直接用 BaseRepository
public interface VaccineScheduleMapper extends BaseRepository<VaccineSchedule> {
    // 便捷查询方法同样可用，无需 BasePO 审计字段
}

// Service 接口 — 实体与 ID 类型必须一起传递
public interface OrderService extends IService<Order, Long> {
    // 继承: save, removeById, updateById, getById, list, page, getByField 等
}

// Service 实现
@Service
public class OrderServiceImpl extends BaseServiceImpl<OrderMapper, Order, Long> implements OrderService {
    // baseMapper 已自动注入，所有 CRUD 方法继承即可
}
```

**BaseRepository 内置查询方法**（无需手写 SQL，字段名支持 Java 驼峰自动映射）:
- `selectOneByField("username", "admin")` → `Optional<T>`
- `selectListByField("status", 1)` → `List<T>`
- `selectListByFieldLike("nickname", "%张%")` → `List<T>`
- `selectListByFieldIn("status", List.of(1,2,3))` → `List<T>`
- `selectListByFields("status", 1, "department", "IT")` → `List<T>`（AND 条件）
- `existsByField("username", "admin")` → `boolean`
- `countByField("status", 1)` → `long`
- `deleteByField("status", 0)` → `int`
- `batchInsert(List<T>)` → 批量插入
- `batchUpdateById(List<T>)` → 批量更新

> **字段名约定**：`*ByField` 方法的 `field` 参数写 Java 驼峰名（如 `createTime`、`isDefault`），框架自动转为数据库列名（`create_time`、`is_default`）。传入 snake_case 也兼容。

> **泛型约束说明**：`BaseRepository<T>` 对 `T` 无约束（不要求继承 BasePO），便捷查询方法适用于任何实体表。`BaseServiceImpl<M, T, ID>` 和 `IService<T, ID>` 要求 `T extends BasePO<ID>` 且 `ID extends Serializable`；实体、服务与控制器必须使用同一个 ID 类型。纯数据表（无审计字段）可仅使用 Mapper 层。

### 4. Web 层 (fast-ddd-web)

#### Controller 基类层次结构

```
AbstractBaseController              ← 基础设施（service、resolveId、resolveEntityClass），无端点
├── BaseReadOnlyController          ← 只读查询（getById、list、page）
│   └── BaseAdminCrudController     ← 完整 CRUD + 8 个 lifecycle hooks
│       └── BaseController          ← @Deprecated 兼容入口
```

#### 后台管理 CRUD（推荐）

```java
@RestController
@RequestMapping("/api/admin/orders")
public class OrderAdminController extends BaseAdminCrudController<OrderService, Order, Long> {
    // 自动继承以下 REST 端点:
    // GET    /{id}                     — 按ID查询
    // GET    /                         — 列表查询
    // GET    /page?current=1&size=10   — 分页查询
    // POST   /                         — 新增单条
    // POST   /batch                    — 批量新增
    // PUT    /{id}                     — 按ID更新
    // PUT    /                         — 条件更新
    // PUT    /batch                    — 批量更新
    // DELETE /{id}                     — 按ID删除
    // DELETE /batch                    — 批量删除

    // 可覆写生命周期 Hook:
    // beforeCreate / afterCreate / beforeUpdate / afterUpdate
    // beforeDelete / afterDelete / beforeCreateBatch / beforeUpdateBatch

    // ⚠️ 安全: 空体子类继承的 7 个写端点（POST/PUT/DELETE）无方法级权限守卫，
    // 完全依赖子类的类级注解（如 @RequiresPermission）统管。
    // 若需按钮级细粒度控制，必须覆写写方法并加方法级权限注解。
    // 详见下方「继承写端点的安全模型」。
}
```

#### 只读查询

```java
@RestController
@RequestMapping("/api/dictionaries")
public class DictionaryController extends BaseReadOnlyController<DictionaryService, DictionaryPO, Long> {
    // 仅暴露 GET 端点:
    // GET /{id}                       — 按ID查询
    // GET /                           — 列表查询
    // GET /page?current=1&size=10     — 分页查询
}
```

#### 兼容旧项目（不推荐新项目使用）

```java
// BaseController 已 @Deprecated(since="1.1")，仍可编译使用
@RestController
@RequestMapping("/api/users")
public class UserController extends BaseController<UserService, User, Long> {
}
```

#### 使用建议

| 场景 | 推荐基类 | 说明 |
|------|---------|------|
| 后台管理 CRUD | `BaseAdminCrudController` | 完整增删改查，路径应放在 `/api/admin/**`。**继承的 7 写无方法级守卫，靠子类类级注解统管** |
| 只读字典/查询 | `BaseReadOnlyController` | 仅 GET 方法，无写操作风险 |
| 敏感业务 API | 不继承任何 CRUD 基类 | 显式声明每个端点，避免隐式暴露 |
| 旧项目兼容 | `BaseController`（已废弃） | 保持编译通过，建议逐步迁移 |

#### ⚠️ 继承写端点的安全模型

空体子类继承自 `BaseAdminCrudController` 的 **7 个写端点（POST/PUT/DELETE）没有方法级权限守卫**，完全依赖子类的类级注解统管。这意味着：

- 任何通过类级注解的角色都可以执行**所有**继承写操作（增/改/删全放行）
- **无法在空体子类上实现按钮级细粒度权限**（如「只允许增、不允许删」）

**何时需要重写写端点**：
1. 需要按钮级细粒度权限（如 `sys_billing_rule` 表，需要区分增/改/删权限）
2. 需要为写操作添加 `@AuditLog` 审计留痕
3. 需要收紧权限——类级注解通写太宽，方法级独立守卫

**重写示例**（与 DishController/FoodSafetyController 同范式）：

```java
@RestController
@RequestMapping("/api/admin/sys/billing-rules")
@RequiresPermission(value = {"system:view", "fee:billing-rule"}, logical = RequiresPermission.Logical.OR)
public class SysBillingRuleController extends BaseAdminCrudController<SysBillingRuleService, SysBillingRule, Long> {

    @Override
    @RequiresPermission(value = {"fee:manage", "fee:billing-rule:create"}, logical = RequiresPermission.Logical.OR)
    @AuditLog(value = "新建计费规则", type = AuditLog.OperationType.INSERT)
    public ResponseEntity<ApiResponse<SysBillingRule>> create(SysBillingRule entity) {
        return super.create(entity);
    }

    // 同理覆写 createBatch / update / updateById / updateBatch / delete / deleteBatch
    // update/updateById 可共用同一操作码（皆为 UI「编辑」按钮）
    // 读端点（getById/list/page）不覆写，保持继承
}
```

**不重写时默认行为**：7 个继承写端点仅受类级注解守卫。子类的类级注解 `value` 数组中任何一条匹配当前用户权限码即放行全部写操作。

> 💡 **推荐做法**：敏感业务模块（费用、合同、账户等）的 `BaseAdminCrudController` 子类应从 Day 1 起重写写端点并加方法级注解。纯字典/配置类 CRUD（如 `meal:dish-tag`）可先用空体，后续按需收紧。

**统一响应格式** (`ApiResponse<T>`):
```json
{ "code": 200, "message": "操作成功", "data": {...}, "timestamp": 1704067200000 }
```

**ID 路径变量自动类型转换**：`GET /{id}`、`PUT /{id}`、`DELETE /{id}` 端点的路径变量已自动处理类型转换。框架根据实体的 MyBatis-Plus `TableInfo.idType` 判断 ID 类型：

| `id-type` 配置 | URL 路径 `/{id}` | 控制器收到的类型 |
|----------------|-------------------|-----------------|
| `assign_id`（雪花算法，推荐） | `/api/users/18956483271045` | `Long` |
| `auto`（数据库自增） | `/api/users/123` | `Long` |
| `assign_uuid` | `/api/orders/a1b2c3d4-...` | `String` |

业务项目**无需任何额外配置**，ID 转换由 `AbstractBaseController.resolveId()` 自动完成。覆写端点时参数改为 `String idStr` 并调用 `resolveId(idStr)` 即可。

启用自动包装: **WEB-002 起为 opt-in（默认关）**。响应包装与 Jackson 扩展（Long→String / 日期格式 /
枚举→name）均在类级别 `@ConditionalOnProperty(..., matchIfMissing = false)` 门控，**属性是唯一开关**：

```yaml
fastddd:
  web:
    response-wrapper:
      enabled: true   # 开启 ApiResponse 信封包装（默认关）
  jackson:
    enabled: true     # 开启 Long/日期/枚举 Jackson 扩展（默认关）
```

- **默认关**：仅引入 `fast-ddd-web` 不改写消费者既有 JSON 契约（Long 数值、无信封、日期为 Spring Boot
  默认表示）。
- **框架聚合消费者**（studio / examples / archetype 生成项目）在各自 `application.yml` 显式 opt-in
  还原信封能力。
- `@EnableApiResponseWrapper` 已 **`@Deprecated(since="1.0.0-jdk21")`**，降级为源兼容标记，不再具备
  opt-in 语义；新项目统一用属性开关。
- **OpenAPI 契约一致**：`fastddd.web.response-wrapper.enabled=true` 时，`ApiResponseOpenApiCustomizer`
  把 POJO 端点的 2xx 响应 schema 包成信封，与运行时 `SmartResponseAdvice` 同源判定（`ResponseWrapPredicate`），
  避免 springdoc 文档（读签名）与运行时（信封）分歧。例外：协商选中的转换器是只能写字符串的
  `StringHttpMessageConverter` 时运行时不包装（例如返回 `String` 的接口被要求 `text/plain`，返回原始字符串），
  文档仍按信封描述。

### 5. CQRS 充血模型 (fast-ddd-application)

```java
// 命令
public class CreateOrderCommand extends Command {
    @NotBlank private String customerId;
    private List<OrderItemDto> items;
}

// 命令处理器
@Component
public class CreateOrderCommandHandler implements CommandHandler<CreateOrderCommand, OrderDto> {
    @Override
    public OrderDto handle(CreateOrderCommand cmd) {
        Order order = Order.create(cmd.getCustomerId(), cmd.getItems());
        orderRepository.saveAndPublishEvents(order);
        return OrderDto.from(order);
    }
}

// 应用服务 — 使用 @ApplicationService 语义化标注
@ApplicationService(aggregate = Order.class, description = "订单应用服务")
public class OrderApplicationService { ... }

// 命令控制器
@RestController
@RequestMapping("/api/orders")
public class OrderCommandController extends CommandController<CreateOrderCommand, OrderDto> {
    @Override protected CommandHandler<CreateOrderCommand, OrderDto> getCommandHandler() {
        return createOrderCommandHandler;
    }
}

// 查询控制器 (读侧)
@RestController
@RequestMapping("/api/orders")
public class OrderQueryController extends QueryController<GetOrderByIdQuery, OrderDto> {
    @Override protected QueryHandler<GetOrderByIdQuery, OrderDto> getQueryHandler() {
        return getOrderByIdQueryHandler;
    }
}
```

---

## 接口文档和 knife4j (fast-ddd-web)

`fast-ddd-web` 自带接口文档：springdoc 生成 OpenAPI 3 文档，knife4j 提供页面。只引入依赖、什么都不配时，三个入口都开着：

| 入口 | 默认地址 | 说明 |
|------|---------|------|
| 接口文档 | `/v3/api-docs`、`/v3/api-docs/{group}` | 分组：`default`（`com.gallop.fastddd` 包下的全部接口）、`fastddd-framework`（框架自带的 `/api/**` 接口）、`business-api`（应用自己的 `/business/**`、`/app/**`、`/api/**` 接口）。要加自己的分组，声明 `GroupedOpenApi` Bean |
| knife4j 页面 | `/doc.html` | 增强功能默认关 |
| swagger-ui | `/swagger-ui.html` | |

### 开关

框架的写法和 knife4j、springdoc 自己的写法是同一个设置的两种写法，写哪一边都行：

| 设置 | 框架的写法 | knife4j / springdoc 的写法 | 默认 |
|------|-----------|--------------------------|------|
| 接口文档 | `fastddd.web.openapi.enabled` | `springdoc.api-docs.enabled` | `true` |
| swagger-ui | — | `springdoc.swagger-ui.enabled` | `true` |
| knife4j 页面 | `fastddd.web.knife4j.enabled` | — | `true` |
| 增强功能 | `fastddd.web.knife4j.enhance` | `knife4j.enable` | `false` |
| 生产屏蔽 | `fastddd.web.knife4j.production` | `knife4j.production` | `false` |
| Basic 认证 | `fastddd.web.knife4j.basic.enable`、`.username`、`.password` | `knife4j.basic.enable`、`.username`、`.password` | 关 |
| 界面设置 | `fastddd.web.knife4j.setting.<设置项>` | `knife4j.setting.<设置项>` | 不配 |

关掉后的表现：

- **接口文档关掉**：`/v3/api-docs` 和它下面的所有地址（各个分组、yaml、`swagger-config`）返回 404，响应体是空的；knife4j 页面一起关掉；swagger-ui 也一起关掉（它离开接口文档用不了，显式写了 `springdoc.swagger-ui.enabled=true` 也是关掉，启动日志里提示）。
- **swagger-ui 关掉**：`/swagger-ui.html` 和 `/swagger-ui/**` 返回 404，knife4j 页面照常能用。
- **knife4j 页面关掉**：`/doc.html` 返回 404，接口文档和 swagger-ui 不受影响。有控制器或者路由函数接这个地址时，以应用的为准。应用自己在静态资源目录里放了 `doc.html` 时，只有它排在 knife4j 的页面前面才轮得到它：默认的静态资源目录里 `classpath:/META-INF/resources/` 排在最前面，knife4j 的页面就在那里。要换成自己的页面，把自己的目录配到 `spring.web.resources.static-locations` 的最前面。

规则：

1. **同一个设置只认一处。** 只写一处就生效；两处都写且值相同没有问题；两处写了不同的值，应用启动失败，提示里列出这两个 key。
2. **增强功能自动打开。** 配了生产屏蔽、Basic 认证或任何一项界面设置，增强就自动打开，不用再写 `enhance: true`。同时又显式把增强关了（`enhance: false` 或 `knife4j.enable: false`），启动失败。类路径上没有 knife4j 却要求增强，也启动失败。
3. **Basic 认证要有账号。** `basic.enable=true` 时必须配用户名和密码，否则启动失败（knife4j 在没有账号时会用它内置的默认账号）。密码用环境变量传（`FASTDDD_WEB_KNIFE4J_BASIC_PASSWORD`），不要写进配置文件。
4. **接口文档关着时，其余的都关。** swagger-ui、增强、生产屏蔽、Basic 认证和界面设置都依赖接口文档。启动日志里有警告，写明哪些配置不起作用。
5. **写错的配置在启动时报出来**：开关的值只能是 `true` 或 `false`，两种写法都查（`yes`、`on`、`1` 以前 Spring Boot 也当成 true，现在启动失败并提示）。框架写法（`fastddd.web.knife4j.setting.*`）下的界面设置项：布尔项的值只能是 `true`/`false`，设置项的名字必须是 knife4j 的设置项。`language` 在两种写法下都只能是中文（`zh-CN`）或英文（`en-US`）。写法很宽松：大小写、`-` 和 `_` 不看，首尾的空白不看，`zh.cn`、`ZH_CN`、`E.N` 这些 Spring Boot 给 knife4j 绑定枚举时认得的写法都行（knife4j 只有这两种语言，别的值它自己绑不上，启动失败并提示）；空值按没配置处理，启动日志里提示（Spring Boot 绑定枚举时把空值当成没写）。问题一次列全。knife4j 写法（`knife4j.setting.*`）下的界面设置项：布尔项写 `yes`、`on` 的照 Spring Boot 的规则绑定，写空值的 Spring Boot 绑不上、应用起不来；名字写错的、写成了一个列表的设置项 knife4j 自己不读也不报错，启动日志里提示它不生效。界面设置项只能写一个值。

界面设置项的名字和 knife4j 的一致，例如 `enable-version`、`enable-footer`、`enable-footer-custom`、`footer-custom-content`、`enable-home-custom`、`home-custom-path`、`home-custom-location`、`enable-swagger-models`、`enable-debug`、`enable-search`、`enable-open-api`、`enable-group`、`enable-dynamic-parameter`、`language`。配了哪项就只改哪项，没配的项按 knife4j 页面的默认值生效。`home-custom-location` 是首页的 markdown 内容本身，直接写在配置里；同时配了 `enable-home-custom` 和 `home-custom-path` 时，knife4j 用那个文件的内容覆盖它。`home-custom-location` 和 `home-custom-path` 都要配上 `enable-home-custom: true` 首页才换成自己的内容，这是 knife4j 页面自己的规则。`fastddd.web.knife4j.setting.enable=false` 时，框架这一边的界面设置整组不生效。`language` 写 `en-US` 或 `EN` 都行：knife4j 自己绑不上 `en-US` 这种写法（它的枚举常量名是 `EN`），框架替它折算。

下面几处是 Spring Boot 和 knife4j 自己的规则，框架照着它们来：

- **配置文件里写带点的写法**（`knife4j.enable`，camelCase 也行）。环境变量的写法（`KNIFE4J_ENABLE`）Spring Boot 只在真正的环境变量里认，写在配置文件里它读不到，框架也不读，启动日志里提示。
- **环境变量的名字建议全部大写**（`KNIFE4J_ENABLE=true`，Spring Boot 文档里的写法）。大小写混着写的（`Knife4j_Enable`，Windows 上 `set Knife4j_Enable=true` 就是这个名字）现在也读得到：Spring Boot 把环境变量的名字按下划线切开、每段转成小写，再去对带点的写法，不看大小写。Spring Boot 的文档里只写了全大写这一种写法，新项目按它写。
- **名字读不到时，启动日志里提示。** Spring Boot 把环境变量的名字按下划线切开以后，段数要和带点的写法对得上：`enable-search` 这一段写成 `ENABLE_SEARCH` 时，中间多打一个下划线（`KNIFE4J_SETTING__ENABLE_SEARCH`）就读不到。框架不算它配了这项设置，日志里提示改成读得到的名字。同一个设置项有几种写法同时存在时（Linux 上 `Knife4j_Setting_EnableSearch` 和 `KNIFE4J_SETTING_ENABLE_SEARCH` 可以同时有），以 Spring Boot 读到的那个值为准；值里写了占位符的（`enable-search: ${KNIFE4J_ENABLE_SEARCH:false}`）按解析以后的值算。读不到名字的变量如果只是拿来给 `${…}` 占位符提供值，是有效果的（占位符按名字取值，不看名字合不合规范）；照日志的提示改名字时，把占位符里的名字一起改。
- **检查的是启动时读到的配置。** `@PropertySource`、Spring Cloud 的 bootstrap 上下文在启动之后才加进来的配置，不参与两边的比对，也不补到另一边；到那时才看得出的矛盾，写在启动日志里。
- **应用自己注册的 `HandlerMapping` 要设更靠前的 order**，才排在框架的拦截前面。不设的话它默认排在最后，接的地址会被拦成 404。控制器、路由函数不用管。
- **生产屏蔽和 Basic 认证按完整的请求地址匹配规则**，带 context path 和 servlet path。应用配了 context path 或 servlet path 时，`knife4j.basic.include` 里的规则要能匹配完整的请求地址，否则启动失败。servlet path 取的是 `spring.mvc.servlet.path`：应用自己给 `DispatcherServlet` 配了别的映射时，框架算出来的地址和应用实际的不一样。
- **生产屏蔽或 Basic 认证开着时，`/doc.html` 先由 knife4j 的过滤器应答**（一句没有权限的提示，或者要求输入账号密码），knife4j 页面开关关着时也是这样。

### 三个典型用法

开发环境打开增强，顺带定制页面：

```yaml
fastddd:
  web:
    knife4j:
      enhance: true
      setting:
        enable-version: true
        enable-footer-custom: true
        footer-custom-content: "© 2026 example.com"
```

生产环境留着页面、但不返回文档内容（`/doc.html`、`/swagger-ui` 和 `/v3/api-docs` 下的地址只返回一句「没有权限」的提示）：

```yaml
fastddd:
  web:
    knife4j:
      production: true
```

生产环境直接关掉（文档地址和 knife4j 页面一律 404）：

```yaml
fastddd:
  web:
    openapi:
      enabled: false
    knife4j:
      enabled: false
```

### 内置的 `openapi` profile

`spring.profiles.include=openapi` 激活框架 jar 里自带的一份配置：打开增强；首页换成框架的介绍；接口列表里显示版本；页脚换成 FastDDD 的版权信息；不显示「Open」页签；swagger-ui 默认选中 `default` 分组，显示请求耗时和 operationId。

注意它的优先级。它和应用 jar 里的 `application.yml` 在同一个位置上（类路径的根），Spring Boot 的规则是同一位置上带 profile 的文件优先于不带的，所以它盖住应用 `application.yml` 里的同名配置：在那里写 `fastddd.web.knife4j.enhance: false` 不生效，生效的是 profile 里的 `true`。应用 jar 外面的配置文件（jar 旁边的 `application.yml`、`spring.config.additional-location` 指到的文件）位置比它靠前，反过来盖住它。只写一边就好：外面写了 `enhance: false`，这里的界面设置还在，应用会启动失败，提示去掉这个 `false` 或者去掉这些设置。要改其中某几项，有三种做法：

- 把应用要改的写进另一个排在它后面的 profile，例如 `spring.profiles.include=openapi,my-docs` 加上 `application-my-docs.yml`，后面的 profile 优先。
- 应用自己放一份 `application-openapi.yml`（在应用的 `src/main/resources` 里，或者放在 jar 旁边），它优先于框架的那份。Spring Boot 只读它找到的第一份，不会两份合并，所以要整份照着写，再改其中的值。
- 用环境变量、命令行参数或者 `SPRING_APPLICATION_JSON`，它们优先于所有的配置文件。

### 文档里的服务器地址

接口文档里的服务器地址（OpenAPI 的 `servers`）决定 swagger-ui 的 Try it out 把请求发到哪里。不配置时 springdoc 按请求自己的地址（协议、主机、端口）生成一个，swagger-ui 用的就是当前这个地址，应用换端口、换域名都不受影响；knife4j 的调试用的也是页面自己的地址。需要让文档指向别的地址时再配置：

```yaml
fastddd:
  web:
    openapi:
      server:
        url: https://api.example.com
        description: 测试环境
```

### 页面的缓存

knife4j 页面（`/doc.html`）每次打开都向服务器确认有没有新版本；它自己的静态文件（`/webjars/js/**`、`/webjars/css/**`、`/webjars/fonts/**`、`/webjars/img/**`，脚本、样式、字体和图片，一共 2 MB 多）让浏览器缓存 7 天。文件名带内容哈希（`app.c31badf5.js`），knife4j 升级后文件名就变，缓存多久都不会读到旧文件。后端升级后，已经打开的页面要刷新一次：旧页面会去要已经不存在的文件名。

`/webjars/` 下别的文件不加缓存时间，和以前一样由框架注册的 `/webjars/**` 映射提供：别的 webjar 的、应用自己的，还有 knife4j 调试页签做 OAuth2 授权用的 `webjars/oauth/`（文件名不带哈希）。

配置了 `spring.web.resources.cache.cachecontrol`（两个都配了时以它为准）或者 `spring.web.resources.cache.period` 时，这几个目录跟着它走，和 Spring Boot 自己注册的静态资源映射一致。开着安全模块时也是这样：Spring Security 默认给每个响应写不让缓存的 `Cache-Control`（`no-store`），这些文件带着自己的缓存时间，它不覆盖；其余响应照旧是 Spring Security 的默认值。

### 带安全模块

`fast-ddd-security-starter` 的默认白名单（`fastddd.security.http.permit-all-paths`）里有文档相关的地址（`/doc.html`、`/v3/api-docs/**`、`/swagger-ui/**`）和 `/webjars/**`（1.1.4 起；1.1.3 的默认白名单里没有它），接口文档和 knife4j 页面不需要 token。应用自己写了这份白名单时，默认的那份就不算了，要把 `/webjars/**` 也写上：knife4j 页面的脚本和样式在它下面，少了它页面能打开、脚本和样式是 401，页面上什么都没有。请求先过安全模块，再由 knife4j 的过滤器做生产屏蔽和 Basic 认证，所以：

- 生产屏蔽和 Basic 认证只对过了白名单的地址生效。改了接口文档地址（`springdoc.api-docs.path`），要把新地址加进白名单；生产屏蔽开着而接口文档地址不是默认值时，knife4j 的屏蔽保护不到它，应用启动失败。
- 生产环境不想让人看到接口清单，用上面「接口文档直接关掉」的做法：这些地址在白名单里，得到的也只是 404。

### 从 1.1.3 升级

- `fastddd.web.openapi.enabled=false`、`fastddd.web.knife4j.enabled=false` 以前只让框架自己的配置不注册，`/v3/api-docs`、`/doc.html` 照常能打开；现在真的关掉了（404）。
- `fastddd.web.knife4j.*` 下的增强开关、生产屏蔽、Basic 认证、界面设置以前写了不生效，现在生效。knife4j 自己的写法（`knife4j.enable`、`knife4j.production`、`knife4j.basic.*`、`knife4j.setting.*`）照常认，但两边不要写不同的值：启动失败，提示里列出冲突的 key。以前两边都写了、值不一样而没被发现的配置，升级前先清理。
- 以下几种配置以前能悄悄启动，现在启动失败，提示里一次列出全部问题：两边写了不同的值；开着 Basic 认证却没配用户名和密码（以前 knife4j 会用它内置的默认账号）；显式关了增强却配了生产屏蔽、Basic 认证或界面设置；生产屏蔽或 Basic 认证开着，而接口文档地址不是默认值（knife4j 保护不到）；配了 context path 或 servlet path，`knife4j.basic.include` 里的规则却匹配不到完整的请求地址。
- 只配了 `knife4j.production`、`knife4j.basic.*` 或 `knife4j.setting.*`、没写 `knife4j.enable` 的应用，增强现在会自动打开。以前这样配时界面设置不生效（它要增强才起作用），生产屏蔽和 Basic 认证是开着的。
- `knife4j.setting.language: en-US`（knife4j 文档里的写法）开着增强时以前应用启动失败（knife4j 绑不上这个写法），现在能用。
- 配置文件里用环境变量的写法写这些配置（`KNIFE4J_ENABLE: true`）时，启动日志里提示它不生效。以前也没有任何动静。
- 用 knife4j 页面又自己写了 `fastddd.security.http.permit-all-paths` 的应用：白名单里要有 `/webjars/**`，不然页面能打开、脚本和样式是 401，页面上什么都没有（1.1.3 上也是这样）。
- knife4j 页面的脚本、样式、字体和图片多了缓存时间（`Cache-Control: max-age=604800, public`），`/doc.html` 多了 `no-cache`；开着安全模块时这些响应不再带 Spring Security 的 `no-store`、`Pragma`、`Expires`，其余响应不变。
- `Knife4jProperties` 的 `enhance` 默认值从 `true` 改成 `false`，和实际行为一致。
- 内置的 `openapi` profile 重写过：去掉了 `springdoc.group-configs`（springdoc 会按它再建一遍同名分组，和框架定义的三个分组重复），和让两个页面取不到分组列表的 `springdoc.swagger-ui.config-url`。
- 接口文档里的服务器地址以前不配置也写 `http://localhost:8080`（profile 里也写了一份）：应用不在 8080 端口上时，swagger-ui 的 Try it out 把请求发到了这个地址。现在只有配置了 `fastddd.web.openapi.server.url` 才写进文档，不配置时由 springdoc 按请求自己的地址生成；只配了 `url`、没配 `description` 时，文档里不再带「开发环境」这个描述。

---

## 安全模块 (fast-ddd-security-starter)

### 快速集成指南

#### 1. 引入依赖

```xml
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-starter</artifactId>
</dependency>
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-security-starter</artifactId>
</dependency>
```

#### 2. 启动类

```java
@SpringBootApplication(scanBasePackages = "com.example.app")
@MapperScan("com.example.app")    // 必须加！BaseRepository 底层是 BaseMapper，不会自动扫描
public class Application { ... }
```

> 响应包装启用方式见上节「统一响应格式」——经 `fastddd.web.response-wrapper.enabled=true` opt-in，
> 不再使用 `@EnableApiResponseWrapper`（已 `@Deprecated`，源兼容无语义）。

#### 3. YAML 配置

```yaml
fastddd:
  security:
    jwt:
      enabled: true
      secret: your-secret-key-at-least-64-bytes-long!!
      expiration: 24h          # Duration 类型，必须带单位: s/m/h/d
      refresh-expiration: 7d
      channel: DEFAULT         # 多端通道: DEFAULT/ADMIN/CUSTOMER/MERCHANT
      strict-channel: false    # 严格模式下 DEFAULT 令牌也会被拒绝
    cors:
      enabled: true
      allowed-origins:
        - http://localhost:3000
      allowed-methods:         # 必须用 YAML list 格式，不能用逗号分隔字符串
        - GET
        - POST
        - PUT
        - DELETE
        - OPTIONS
      max-age: 3600s           # Duration 类型，必须带单位
    code:
      enabled: true
      length: 6
      ttl: 5m                  # 验证码有效期
      max-attempts: 5          # 单个验证码最大校验次数
      resend-interval: 60s     # 同一目标重复发送间隔
      dev-mode: false          # true 时注册 Noop sender，仅打印验证码日志
```

**配置注意点**:
- 前缀是 `fastddd:`，不是 `fast-ddd:`
- 所有 Duration 字段必须带单位后缀 (`s`/`m`/`h`/`d`)
- `permit-all-paths` 上面的示例没有配置：不配置时用框架的默认白名单，已经包含认证、健康检查和接口文档路径。一旦配置就是**整体替换**、不是追加，要把用到的路径全部列出来，照抄只含认证路径的列表会让接口文档变成 401（完整示例见[集成指南 3.2 节](security/INTEGRATION_GUIDE.md)）。不要写 `/api/auth/**`，否则 `/api/auth/userinfo` 也会被跳过 JWT 认证，导致 principal 为 `anonymousUser`
- 验证码发送接口 `/api/auth/code/send` 必须允许未登录访问；生产环境必须提供真实的 `VerificationCodeSender`

#### 4. 实体类

```java
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@TableName("t_user")
public class User extends BasePO<Long> {
    // 不要重新声明 id 字段！BasePO<Long> 已有强类型 Long id（ID-003/004）
    // 主键策略由全局 mybatis-plus.global-config.db-config.id-type 决定（默认 assign_id）

    private String username;
    private String passwordHash;
    private String nickname;
    private String role;
    private Integer status;
}
```

#### 5. 实现 SPI（两个 @Service）

安全模块使用 `@AutoConfiguration`（deferred import），业务项目只需 `@Service` 声明即可自动替换框架默认实现，无需 `@Import`。

```java
// 1. 身份服务 — 替换 DefaultSecurityIdentityService
@Service
@RequiredArgsConstructor
public class AppIdentityService implements SecurityIdentityService {

    private final UserMapper userMapper;

    @Override
    public SecurityUserDetails loadUserByUsername(String username) {
        return userMapper.selectOneByField("username", username)   // 字段名用 Java 驼峰
                .map(user -> SecurityUserDetails.builder()
                        .userId(String.valueOf(user.getId()))      // userId 会写入 JWT claims
                        .username(user.getUsername())
                        .password(user.getPasswordHash())
                        .enabled(user.getStatus() != null && user.getStatus() == 1)
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))
                        .build())
                .orElse(null);
    }

    @Override
    public SecurityUserInfo getUserInfo(String userId) {
        User user = userMapper.selectById(Long.valueOf(userId));
        if (user == null) return null;
        return SecurityUserInfo.builder()
                .id(String.valueOf(user.getId()))
                .username(user.getUsername())
                .realName(user.getNickname())
                .enabled(user.getStatus() != null && user.getStatus() == 1)
                .status(user.getStatus())
                .build();
    }
}

// 2. 权限服务 — 替换 DefaultSecurityPermissionService
@Service
@RequiredArgsConstructor
public class AppPermissionService implements SecurityPermissionService {

    private final UserMapper userMapper;

    @Override
    public List<String> getPermissionsByUserId(String userId) {
        return List.of("*");
    }

    @Override
    public List<String> getRolesByUserId(String userId) {
        User user = userMapper.selectById(Long.valueOf(userId));
        return user != null ? List.of(user.getRole()) : List.of();
    }
}
```

**关键**：`SecurityUserDetails.builder()` 必须设置 `userId`，框架会将其写入 JWT claims。后续请求中 `JwtAuthenticationFilter` 自动从 Token 提取 userId 作为 principal，`/api/auth/userinfo` 无需再通过 username 回查。

如需支持短信验证码或邮箱验证码登录，实现 `CodeLoginIdentityService`，提供手机号/邮箱到用户的查询能力:

```java
@Service
@RequiredArgsConstructor
public class AppIdentityService implements SecurityIdentityService, CodeLoginIdentityService {
    private final UserMapper userMapper;

    @Override
    public SecurityUserDetails loadUserByPhone(String phone) {
        return userMapper.selectOneByField("phone", phone)
                .map(this::toUserDetails)
                .orElse(null);
    }

    @Override
    public SecurityUserDetails loadUserByEmail(String email) {
        return userMapper.selectOneByField("email", email)
                .map(this::toUserDetails)
                .orElse(null);
    }

    private SecurityUserDetails toUserDetails(User user) {
        return SecurityUserDetails.builder()
                .userId(String.valueOf(user.getId()))
                .username(user.getUsername())
                .password(user.getPasswordHash())
                .enabled(user.getStatus() != null && user.getStatus() == 1)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))
                .build();
    }
}
```

验证码发送通道通过 `VerificationCodeSender` 接入，框架不绑定具体短信/邮件服务商:

```java
@Component
public class EmailVerificationCodeSender implements VerificationCodeSender {
    @Override
    public VerificationCodeType getType() {
        return VerificationCodeType.EMAIL;
    }

    @Override
    public void send(String target, String code, VerificationCodePurpose purpose) {
        // 调用邮件服务商发送验证码
    }
}
```

#### 6. 自动获得的能力

完成上述配置后，框架自动提供:

| 能力 | 说明 |
|------|------|
| `POST /api/auth/login` | 登录，返回 accessToken + refreshToken + 用户信息 + 权限 |
| `POST /api/auth/code/send` | 发送短信/邮箱验证码，默认未登录可访问 |
| `POST /api/auth/logout` | 登出（清除 SecurityContext） |
| `POST /api/auth/refresh` | Token 续期 |
| `GET /api/auth/userinfo` | 当前用户信息（需 Bearer Token，优先用 JWT 中的 userId） |
| `createUser/updateUser` | CRUD 审计字段自动填充当前登录用户名 |
| `SecurityFilterChain` | JWT 验证 + CORS + 路径白名单 |

#### 7. 在业务代码中获取当前用户

```java
import com.gallop.fastddd.security.spi.SecurityUserDetails;
import org.springframework.security.core.context.SecurityContextHolder;

// 方式一：从 Authentication principal 获取（推荐，零 DB 查询）
Authentication auth = SecurityContextHolder.getContext().getAuthentication();
if (auth.getPrincipal() instanceof SecurityUserDetails details) {
    String userId = details.getUserId();       // 来自 JWT claims
    String username = details.getUsername();
}

// 方式二：仅获取用户名
String username = auth.getName();

// 方式三：审计字段自动填充 — 直接使用 CurrentUserProvider
@Autowired private CurrentUserProvider currentUserProvider;
String currentUserId = currentUserProvider.getCurrentUserId();
```

### 认证策略扩展

框架内置三种登录策略:

| type | 说明 | 请求参数 |
|------|------|----------|
| `password` | 账号密码登录，未指定 `type` 时默认使用 | `username` + `password` |
| `sms_code` | 手机短信验证码登录 | `extra.phone` + `extra.code` |
| `email_code` | 邮箱验证码登录 | `extra.email` + `extra.code` |

发送验证码:

```http
POST /api/auth/code/send
Content-Type: application/json

{
  "type": "email",
  "target": "user@example.com",
  "purpose": "login"
}
```

邮箱验证码登录:

```http
POST /api/auth/login
Content-Type: application/json

{
  "type": "email_code",
  "extra": {
    "email": "user@example.com",
    "code": "123456"
  }
}
```

短信验证码登录:

```http
POST /api/auth/login
Content-Type: application/json

{
  "type": "sms_code",
  "extra": {
    "phone": "13800138000",
    "code": "123456"
  }
}
```

验证码登录注意:
- `AuthenticationRequest.type` 是认证策略的显式路由字段，不再通过 `extra.smsCode` 等字段猜测策略
- 验证码会哈希存储，校验成功后立即消费，失败次数超过 `max-attempts` 会删除
- 默认 `InMemoryVerificationCodeStore` 适合单体/开发环境；分布式生产环境建议自定义 `VerificationCodeStore` 或接入 Redis
- 如需 IP、设备、每日次数等防刷策略，实现 `VerificationCodeRateLimiter`
- `fastddd.security.code.dev-mode=true` 会注册 Noop sender，仅用于开发环境日志查看验证码

自定义认证策略仍可通过 `AuthStrategy` 扩展:

```java
// 自动注册到 AuthStrategyRegistry
@Component
public class CustomAuthStrategy implements AuthStrategy {
    @Override public String getType() { return "custom"; }
    @Override public Authentication authenticate(AuthenticationRequest request) { ... }
}
```

> **策略覆盖**: 如果自定义策略的 `getType()` 与框架内置策略相同（如 `password`），`AuthStrategyRegistry` 会自动优先保留应用层策略，框架内置策略退让。无需额外配置。

### JWT 签名策略（JwtSigner）

框架通过 `JwtSigner` 策略接口将签名/验签算法与 `JwtTokenProvider` 解耦。默认使用 HMAC-SHA512 对称签名，业务层可通过 `@Component` 覆盖为 RSA/EC 等非对称签名。

```java
public interface JwtSigner {
    String sign(JwtBuilder builder);                          // 签名并序列化
    Claims parse(String token) throws JwtException;           // 验签并解析 Claims
}
```

| 实现 | 算法 | 适用场景 | 注册方式 |
|------|------|----------|----------|
| `HmacJwtSigner`（框架内置） | HMAC-SHA512 | 单体应用，默认 | `@ConditionalOnMissingBean` 自动注册 |
| 自定义实现 | RS256 / ES256 等 | 跨子系统 SSO | `@Component` 声明即可覆盖 |

**默认 HMAC 路径**（零配置）：

```yaml
fastddd:
  security:
    jwt:
      secret: your-secret-key-at-least-64-bytes-long!!   # HmacJwtSigner 自动使用
```

**RSA 路径**（覆盖默认）：

```java
@Component
public class RsaJwtSigner implements JwtSigner {
    private final KeyPair keyPair;

    public RsaJwtSigner(KeyPair keyPair) {
        this.keyPair = keyPair;
    }

    @Override
    public String sign(JwtBuilder builder) {
        return builder.signWith(keyPair.getPrivate(), SignatureAlgorithm.RS256).compact();
    }

    @Override
    public Claims parse(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(keyPair.getPublic())
                .build().parseClaimsJws(token).getBody();
    }
}
```

声明 `@Component` 后，`@ConditionalOnMissingBean(JwtSigner.class)` 会跳过框架的 `HmacJwtSigner`，`JwtTokenProvider` 自动使用自定义签名器。子类也可通过 `protected signToken(JwtBuilder)` 和 `protected getClaimsFromToken(String)` 扩展点定制签名流程。

### 审计日志

框架提供 `@AuditLog` 注解，用于记录操作审计日志（自动脱敏 password/secret/token 字段）:

```java
@PostMapping("/login")
@AuditLog(value = "用户登录", type = AuditLog.OperationType.LOGIN, async = true)
public ApiResponse<LoginResponse> login(@RequestBody LoginRequest request) { ... }

// @AuditLog 参数:
// value     — 操作描述
// type      — 操作类型: LOGIN, LOGOUT, CREATE, UPDATE, DELETE, OTHER
// logParams — 是否记录请求参数 (默认 true)
// logResult — 是否记录返回结果 (默认 false)
// async     — 是否异步保存审计日志 (默认 true)
```

---

## 事件驱动 (fast-ddd-event)

```java
// 发布事件
@Autowired private EventPublisher eventPublisher;

// 同步发布
eventPublisher.publishEvent(new OrderPaidEvent(orderId, amount));

// 异步发布
eventPublisher.publishEventAsync(new OrderPaidEvent(orderId, amount));

// 批量发布
eventPublisher.publishEvents(events);

// 监听事件 — 使用框架 @DomainEventListener (元标注 Spring @EventListener)
@Component
public class OrderEventHandler {
    @DomainEventListener(condition = "#event.amount > 1000")
    public void handleOrderPaid(OrderPaidEvent event) { ... }
}
```

### 依赖形态（ECO-006C6 池中立化后）

`fast-ddd-event` 传递 MyBatis-Plus 运行能力四件套（`mybatis-plus` + `mybatis-spring` +
MyBatis-Plus 自动配置 + `spring-jdbc`）但**不传递任何连接池**（池中立）：

```xml
<!-- local 模式（默认）：仅此一条，无库、无数据源配置、无排除即可启动 -->
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-event</artifactId>
</dependency>

<!-- outbox 模式：消费者显式选池（二选一，Boot BOM 受管）+ 自备 outbox_events DDL -->
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-event</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-jdbc</artifactId>  <!-- 或 druid-spring-boot-3-starter -->
</dependency>
```

非 web 的 outbox 消费者另需自备 `ObjectMapper`（建议 `findAndRegisterModules()`）并显式依赖
`jackson-datatype-jsr310`（`DomainEvent.createdAt` 为 `Instant`）；web 消费者经 starter-json 自动获得，无需处理。

### Outbox 事务性事件

创建 `outbox_events` 表并注册 `OutboxEventRepository` Bean 即可启用。
MySQL 和 PostgreSQL 的完整 DDL 见 `fast-ddd-event/src/main/resources/sql/` 目录，以下为 PostgreSQL 版本：

```sql
CREATE TABLE outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    aggregate_id VARCHAR(100) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    event_type VARCHAR(200) NOT NULL,
    event_data TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP,
    retry_count INT NOT NULL DEFAULT 0,
    max_retry_count INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP NULL,
    error_message TEXT,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_outbox_status_created ON outbox_events(status, created_at);
CREATE INDEX idx_outbox_event_type ON outbox_events(event_type);
CREATE INDEX idx_outbox_aggregate_id ON outbox_events(aggregate_id);
CREATE INDEX idx_outbox_aggregate_type_id ON outbox_events(aggregate_type, aggregate_id);
CREATE INDEX idx_outbox_published_at ON outbox_events(published_at);
CREATE INDEX idx_outbox_next_retry_at ON outbox_events(next_retry_at);
CREATE INDEX idx_outbox_retry_status ON outbox_events(retry_count, status);

ALTER TABLE outbox_events ADD CONSTRAINT chk_outbox_status
    CHECK (status IN ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED', 'CANCELLED'));
ALTER TABLE outbox_events ADD CONSTRAINT chk_outbox_retry_count
    CHECK (retry_count >= 0 AND retry_count <= max_retry_count);
ALTER TABLE outbox_events ADD CONSTRAINT chk_outbox_max_retry_count
    CHECK (max_retry_count >= 0 AND max_retry_count <= 10);
ALTER TABLE outbox_events ADD CONSTRAINT chk_outbox_version
    CHECK (version >= 0);
```

启用后，`eventPublisher.publishEvent()` 会在事务内先将事件持久化到 outbox 表，后台定时器负责实际投递。

### Outbox 事件消费注意事项

1. **不要将 `event_data` 反序列化为 `DomainEvent` 子类** — `DomainEvent` 无无参构造器（有意设计，保证不可变），Jackson 反序列化会报 `InvalidDefinitionException`
2. **推荐模式**: 定义内部 record 只提取需要的字段，完整数据从聚合根加载
   ```java
   record EventPayload(String orderId) {}
   String orderId = objectMapper.readValue(event.getEventData(), EventPayload.class).orderId();
   Order order = orderRepository.findByOrderId(orderId).orElseThrow(...);
   ```
3. 事件是**触发器**（通知"发生了什么"），不作为数据载体。详见 [SPI 参考手册](./guides/SPI_REFERENCE.zh-CN.md) 第 4 节

---

## 缓存模块 (fast-ddd-cache)

两级缓存：Caffeine (L1 本地) + Redis (L2 分布式)，零配置开箱即用。

### 引入依赖

```xml
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-cache</artifactId>
</dependency>
```

无 Redis 配置 → 自动降级为纯本地缓存。不引入此依赖 → 缓存模块不加载。

### 使用方式一：Spring Cache 注解（推荐）

```java
@Service
public class UserService {

    @Cacheable(cacheNames = "users", key = "#id")
    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    @CachePut(cacheNames = "users", key = "#user.id")
    public User update(User user) {
        userMapper.updateById(user);
        return user;
    }

    @CacheEvict(cacheNames = "users", key = "#id")
    public void deleteById(Long id) {
        userMapper.deleteById(id);
    }
}
```

**类型安全**：框架在 Redis 中存储 `{"__type":"className","__value":{...}}`，`@Cacheable` 返回的对象类型与原始方法一致，不会出现 `LinkedHashMap`。

### 使用方式二：编程 API (CacheService)

```java
@Autowired
private CacheService cacheService;

// getOrLoad — 带防击穿的自动加载
User user = cacheService.getOrLoad("users", "user:123", User.class,
    () -> userMapper.selectById(123));

// 批量操作
Map<String, User> users = cacheService.multiGet("users",
    List.of("user:1", "user:2"), User.class);

// 清除
cacheService.evict("users", "user:123");
cacheService.clear("users");
```

两种方式共享同一缓存实例，操作同一份数据。

### 配置

```yaml
fastddd:
  cache:
    enabled: true                    # 总开关
    allow-null-values: true          # 缓存 null 防穿透
    local:
      enabled: true
      max-size: 10000
      expire-after-write: 5m
    redis:
      enabled: true
      key-prefix: "fastddd:"
      expire-after-write: 30m
      sync-topic: "fastddd:cache:sync"
    caches:                          # 按 cache name 覆盖
      users:
        local:
          max-size: 5000
          expire-after-write: 2m
        redis:
          expire-after-write: 10m
```

### 运行场景

| 场景 | 条件 | 行为 |
|------|------|------|
| 完整两级 | 有 Redis 配置 | L1 → L2 → loader，Pub/Sub 同步 L1 失效 |
| 纯本地 | 无 Redis | 仅 Caffeine，适合单体应用 |
| 禁用 | `enabled=false` | 不加载任何 Bean |

详细用法参见 [CACHE_GUIDE.zh-CN.md](guides/CACHE_GUIDE.zh-CN.md)。

---

## 搜索模块 (fast-ddd-search)

轻量级全文搜索，SQL、Meilisearch 和 disabled 三种显式模式；启用 SQL 时必须具备
MyBatis-Plus `BaseMapper`，Meilisearch 模式必须显式提供 SDK，业务代码不变。

### 依赖引入

```xml
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-search</artifactId>
    <!-- version 由 fastddd-bom 管理 -->
</dependency>
```

### 核心接口

```java
// 非泛型 SPI，注入无歧义
@Autowired
private SearchService searchService;

SearchResult<Product> result = searchService.search(query, Product.class);
```

### SearchQuery 构建器

```java
SearchQuery query = SearchQuery.builder()
    .keyword("手机")                              // 关键词
    .field("name")                                // 搜索字段 (Java 属性名，自动转下划线)
    .field("description")
    .filter("status", SearchQuery.Filter.eq(1))   // 精确过滤
    .filter("price", SearchQuery.Filter.gte(100)) // 范围过滤
    .sort(SearchQuery.Sort.desc("createTime"))    // 排序
    .pageNum(1)
    .pageSize(10)
    .highlight(true)                              // 高亮 (仅 Meilisearch)
    .build();
```

### Filter 操作符

| 方法 | 说明 | 示例 SQL |
|------|------|---------|
| `eq(val)` | 精确匹配 | `status = 1` |
| `ne(val)` | 不等于 | `status != 0` |
| `gt/gte/lt/lte(val)` | 范围 | `price >= 100` |
| `in(list)` / `notIn(list)` | 集合 | `category_id IN (1,2,3)` |
| `isNull()` / `notNull()` | 空值 | `email IS NOT NULL` |
| `like(pattern)` | 模糊匹配 | `name LIKE '%张%'` |

### 后端切换 (仅改配置)

```yaml
# 默认 SQL 后端 — 零配置
fastddd:
  search:
    enabled: true        # 默认 true
    backend: sql         # 默认 sql

# 切换 Meilisearch
fastddd:
  search:
    backend: meilisearch
    meilisearch:
      host: "http://localhost:7700"
      api-key: "${MEILISEARCH_API_KEY}"
```

### 运行场景

| 场景 | 条件 | 行为 |
|------|------|------|
| SQL LIKE | `backend=sql` (默认) + MyBatis-Plus `BaseMapper` | QueryWrapper LIKE 查询；依赖或 Mapper 缺失时启动失败 |
| SQL FULLTEXT | `backend=sql` + MySQL | 自动 `MATCH...AGAINST` (需 FULLTEXT 索引) |
| Meilisearch | `backend=meilisearch` + SDK 在 classpath | 全文搜索 + 高亮 |
| Disabled | `backend=disabled` | 不注册 `SearchService`；适用于未配置搜索后端的消费者 |
| 禁用 | `enabled=false` | 不加载任何 Bean |

详细用法参见 [SEARCH_GUIDE.zh-CN.md](guides/SEARCH_GUIDE.zh-CN.md)。

---

## 代码生成

### CLI 方式 (Maven Plugin)

```bash
# 单表代码生成
mvn io.github.gallop.fastddd:fastddd-maven-plugin:1.0.8:generate-code \
  -Dcodegen.url=jdbc:mysql://localhost:3306/your_db \
  -Dcodegen.username=root \
  -Dcodegen.password="$CODEGEN_DB_PASSWORD" \
  -Dcodegen.basePackage=com.example.project \
  -Dcodegen.tablePrefix=t_

# 项目初始化
mvn io.github.gallop.fastddd:fastddd-maven-plugin:1.0.8:init-project \
  -Dinit.groupId=com.example \
  -Dinit.artifactId=my-app \
  -Dinit.modelType=RICH \
  -Dinit.databaseType=mysql
```

插件 1.0.8 起 `driverClassName` 可以不传：按 JDBC URL 自动检测驱动（`jdbc:mysql:`、`jdbc:postgresql:`、`jdbc:oracle:`、`jdbc:sqlserver:`、`jdbc:h2:`）。插件自带 MySQL、PostgreSQL、Oracle、SQL Server 的 JDBC 驱动，用这几个数据库不需要额外加依赖；其他数据库要把驱动加到项目 `pom.xml` 里插件的 `<dependencies>` 下。插件 1.0.7 不传 `driverClassName` 的话，`generate-code` 在连接数据库之前就失败（#8）。

### Studio 方式 (可视化)

访问 `http://localhost:8082/fastddd-studio`，提供:
- **项目初始化**: 可视化选择模块、数据库类型
- **表设计**: 在线设计表结构 + DDL 执行
- **代码生成**: 选表生成，支持贫血/充血两种模型
- **AI 设计**: 粘贴 PRD 自动生成表结构设计
- **多端项目生成**: 多模块 Maven 项目 + 安全组件 + Docker 部署配置

### 生成模型选择

| 场景 | 模型 | 生成文件数 | 适用 |
|------|------|-----------|------|
| 简单 CRUD 表 | ANEMIC | 5 个 (Entity/Mapper/Service/ServiceImpl/Controller) | 配置表、字典表 |
| 核心业务实体 | RICH | 11+ 个 (AggregateRoot/PO/Repository/CQRS/Event) | 订单、用户、商品 |

---

## 包结构规范

### 贫血模型
```
com.example.{module}
├── entity/          # extends BasePO<ID>
├── mapper/          # extends BaseRepository<T>
├── service/         # extends IService<T, ID>
│   └── impl/        # extends BaseServiceImpl<M, T, ID>
└── controller/      # extends BaseAdminCrudController<S, T, ID> 或 BaseReadOnlyController<S, T, ID>
```

### 充血模型
```
com.example.{aggregate}
├── domain/
│   ├── {Aggregate}.java           # extends AggregateRoot<ID>
│   ├── {ValueObject}.java
│   └── {Aggregate}CreatedEvent.java
├── application/
│   ├── command/                    # extends Command
│   ├── query/                      # extends Query
│   └── handler/                    # CommandHandler / QueryHandler
├── infrastructure/
│   └── persistence/
│       ├── {Aggregate}PO.java      # extends BasePO<ID> (数据库映射)
│       ├── {Aggregate}BaseMapper.java  # extends BaseMapper<PO>
│       ├── {Aggregate}EntityMapper.java  # PO ↔ Entity 转换
│       ├── {Aggregate}Repository.java     # 接口
│       └── {Aggregate}RepositoryImpl.java # 实现
└── interfaces/
    ├── controller/
    │   ├── {Aggregate}CommandController.java  # extends CommandController
    │   └── {Aggregate}QueryController.java    # extends QueryController
    └── dto/
```

---

## 数据库规范

### 表命名
- `snake_case`，可选 `t_` 或 `sys_` 前缀
- 示例: `user_info`, `order_detail`, `sys_config`

### 标准字段（框架自动填充）

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | BIGINT AUTO_INCREMENT | 主键 |
| `create_time` | DATETIME | 创建时间（自动填充） |
| `update_time` | DATETIME | 更新时间（自动填充） |
| `create_user` | VARCHAR(64) | 创建人（自动填充） |
| `update_user` | VARCHAR(64) | 更新人（自动填充） |
| `version` | INT DEFAULT 0 | 乐观锁版本号（**可选**，仅 VersionedPO 子类需要） |
| `deleted` | TINYINT DEFAULT 0 | 逻辑删除标志 |

### MyBatis Plus 配置
```yaml
mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl
  global-config:
    db-config:
      id-type: assign_id            # 雪花算法（推荐），不配则默认 AUTO
      logic-delete-field: deleted
      logic-delete-value: 1
      logic-not-delete-value: 0
```

> `BasePO<ID>` 的 `id` 是强类型契约；例如 BIGINT 使用 `BasePO<Long>`。框架不再注册全局 `SerializableTypeHandler`，避免弱类型主键掩盖调用错误。

---

## 配置属性汇总

| 前缀 | 模块 | 说明 |
|------|------|------|
| `fastddd.security.jwt` | security | JWT 配置 (secret, expiration, channel) |
| `fastddd.security.cors` | security | CORS 配置 (origins, methods, headers) |
| `fastddd.security.http` | security | HTTP 安全 (permit-all-paths) |
| `fastddd.security.audit` | security | 审计 success 判型（`result-judging.enabled`，缺省 `true`）：`@AuditLog` 对返回的 `ApiResponse` 失败信封（直返或一层 `ResponseEntity` body；`code != 200` 含 `null`）记 `success=0`+信封 message（非空白时）；非信封/异步返回维持 `success=true`；`false` 回退 1.0.0 恒成功语义。键须全字面量——`@Value` 无宽松绑定 |
| `fastddd.cache` | cache | 两级缓存 (L1 Caffeine + L2 Redis, per-cache 配置) |
| `fastddd.search` | search | 全文搜索 (backend: sql/meilisearch, SQL 全文策略, Meilisearch 连接配置, 按索引定制) |
| `fastddd.jackson` | web | JSON 序列化 (日期格式, Long→String)。⚠️ **默认关**：`FastDddJacksonAutoConfiguration` 类级 `@ConditionalOnProperty(enabled, matchIfMissing=false)`，须 `fastddd.jackson.enabled=true` 才装配，否则 Long→String / 日期格式均不生效 |
| `fastddd.web.response-wrapper` | web | ApiResponse 自动包装。⚠️ **默认关**：须 `fastddd.web.response-wrapper.enabled=true`，否则裸返回 DTO 的 Controller 漏 `{code,data}` 外壳（注解 `@EnableApiResponseWrapper` 已 `@Deprecated` 纯标记，不再装配） |
| `fastddd.web.openapi` | web | 接口文档的标题、描述、版本、联系人、许可证、服务器地址（`title`、`description`、`version`、`contact.*`、`license.*`、`server.*`）和总开关 `enabled`（默认 `true`，和 `springdoc.api-docs.enabled` 是同一个设置）。关掉后文档地址和 knife4j 页面一律 404。见[接口文档和 knife4j](#接口文档和-knife4j-fast-ddd-web) |
| `fastddd.web.knife4j` | web | knife4j 页面（`/doc.html`）、增强功能（`enhance`）、生产屏蔽（`production`）、Basic 认证（`basic.*`）、界面设置（`setting.*`）。和 knife4j 自己的写法（`knife4j.*`）是同一批设置的两种写法：只写一处就生效，两边写不同的值启动失败。另有 `compatibility-layer`（默认 `true`）：让 knife4j 4.5.0 的增强模式（`knife4j.enable=true`）能在 springdoc 2.8 下运行的兼容层，设为 `false` 关闭。`springdoc.swagger-ui.enabled=false`（只留 knife4j 页面）时，`/v3/api-docs/swagger-config` 由框架提供，knife4j 页面照常能取到分组列表（前提是没有配置 `springdoc.swagger-ui.config-url`：配置了它，springdoc 就不再输出分组列表）。见[接口文档和 knife4j](#接口文档和-knife4j-fast-ddd-web) |
| `fastddd.monitor.sql` | monitor | SQL 监控 (慢查询阈值, Prometheus) |
| `fastddd.ai` | ai | AI 模块开关 |
| `fastddd.analyzer` | analyzer | 智能表分析 (策略, 权重) |

**Duration 字段**: 所有 `Duration` 类型配置必须带单位后缀 (`s`/`m`/`h`/`d`)，如 `8h`, `3600s`, `7d`。

---

## 异常处理

框架自动注册 `GlobalExceptionHandler`，统一处理:

| 异常 | HTTP 状态码 | 说明 |
|------|-----------|------|
| `BusinessException` | 400 | 业务异常，客户端可处理 |
| `SystemException` | 500 | 系统异常，需排查 |
| `CommandValidationException` | 400 | 命令校验失败（含字段级错误详情） |
| `MethodArgumentNotValidException` | 400 | 参数校验失败 |
| `AuthenticationException` | 401 | 认证失败 |
| 其他 `Exception` | 500 | 兜底处理 |

业务中抛出异常:
```java
Assert.notNull(user, "用户不存在");                    // 自动抛 BusinessException
throw new BusinessException("余额不足");                // errorCode=400
throw new BusinessException(1001, "库存不足");          // 自定义 errorCode
throw new SystemException("支付网关超时");               // code=500

// 下游获取错误码: exception.getErrorCode() / exception.getErrorMessage()
```

> **提示**: `BusinessException` 已内置 `errorCode`（Integer）和 `errorMessage`（String）两个字段。推荐为不同业务领域规划错误码范围（如 1xxx 订单、2xxx 支付、3xxx 交付），下游通过 `getErrorCode()` 做结构化处理。详见 [SPI 参考手册](./guides/SPI_REFERENCE.zh-CN.md) 第 3 节。

---

## 多端项目生成

Studio 支持一键生成多端 Maven 多模块项目:

```
generated-project/
├── pom.xml                    # 父 POM
├── common/
│   ├── common-user/           # 用户领域 (Entity/Mapper/Service)
│   ├── common-order/          # 订单领域
│   ├── common-shared/         # 共享代码
│   └── pom.xml
├── admin-api/                 # 管理后台 (port 8080)
├── customer-api/              # 客户端 (port 8081, 可含 SMS/微信认证)
├── merchant-api/              # 商户端 (port 8082)
├── docker-compose.yml         # 容器编排 (MySQL/PostgreSQL/H2 条件生成)
└── docker/nginx/default.conf  # 反向代理配置
```

每个子应用自动生成:
- Security SPI 实现 (`AppIdentityService`，多端模板会实现 `CodeLoginIdentityService`)
- 短信/邮箱验证码策略由 `fast-ddd-security-starter` 内置，业务项目按需实现 `VerificationCodeSender`
- 按需生成微信认证策略 (`WechatMiniAuthStrategy`)
- 独立 JWT Secret + Channel 隔离
- Dockerfile + nginx 配置

---

## 国际化 i18n (fast-ddd-common)

框架内置国际化支持，所有 API 响应消息、错误提示均已 i18n 化。默认中文，支持英文切换。

### 基本用法

```java
import com.gallop.fastddd.common.i18n.Messages;

// 获取消息（自动根据当前 Locale 选择语言）
String msg = Messages.get("web.crud.create.success");         // → "创建成功" (zh) / "Created successfully" (en)

// 带参数的消息
String msg = Messages.get("web.crud.create.error", "主键冲突"); // → "创建失败: 主键冲突"
String msg = Messages.get("web.crud.batch-create.detail", 5);  // → "成功创建 5 条记录"
```

### Locale 切换

框架自动配置 `LocaleResolver`，按以下优先级解析语言:

1. **URL 参数**: `?lang=en` → 英文, `?lang=zh` → 中文
2. **Accept-Language Header**: 浏览器/客户端自动携带
3. **默认**: `zh_CN` (简体中文)

示例: `GET /api/users/1?lang=en` → 所有响应消息变为英文

### 消息码约定

格式: `{module}.{category}.{operation}.{status}`

| 前缀 | 范围 | 示例 |
|------|------|------|
| `common.*` | 通用 | `common.success` |
| `web.crud.*` | BaseController 端点 | `web.crud.create.success`, `web.crud.query.not-found` |
| `web.command.*` | CommandController | `web.command.success`, `web.command.failed` |
| `web.query.*` | QueryController | `web.query.success`, `web.query.not-found` |
| `web.error.*` | GlobalExceptionHandler | `web.error.param-validation`, `web.error.internal` |
| `web.doc.*` | FastDoc 文档生成 | `web.doc.generate.failed` |
| `security.auth.*` | 认证端点 | `security.auth.login.success`, `security.auth.user-not-found` |
| `security.access.*` | 访问控制 | `security.access.denied`, `security.access.unauthorized` |

### 业务项目自定义消息

在业务项目的 `src/main/resources/` 下创建 `messages.properties` (中文) 和 `messages_en.properties` (英文)，同名 key 会覆盖框架默认值:

```properties
# messages.properties — 覆盖框架默认消息
web.crud.create.success=用户新增成功
web.crud.query.not-found=找不到该用户

# 也可以添加业务消息
biz.order.paid=订单已支付
biz.order.cancelled=订单已取消
```

```properties
# messages_en.properties
web.crud.create.success=User created successfully
biz.order.paid=Order has been paid
biz.order.cancelled=Order has been cancelled
```

业务代码中使用:

```java
throw new BusinessException(Messages.get("biz.order.cancelled"));
return ApiResponse.success(data, Messages.get("biz.order.paid"));
```

### 自动配置

框架通过 `I18nAutoConfiguration` 自动注册:
- `MessageSource` — 加载 `messages` 资源包 (`@ConditionalOnMissingBean`，可覆盖)
- `I18nWebConfiguration` — `LocaleResolver` + `LocaleChangeInterceptor` (fast-ddd-web 模块)

---

## 常见踩坑点

| 场景 | 正确做法 | 错误做法 |
|------|---------|---------|
| 继承 BasePO | `@Getter @Setter`，不声明 id | `@Data` + 重复声明 `private Long id` |
| 继承 AggregateRoot | `@Getter @Setter` + 显式实现 getId/setId | `@Data`（不处理父类抽象方法） |
| BasePO getId 返回值 | 使用 `Long id = entity.getId()`（当实体为 `BasePO<Long>`） | `(Long) entity.getId()` 的无意义强转或原始泛型 |
| DTO 跨包字段 | `private` + `@Data` | 默认包级访问（跨包不可见） |
| Duration 配置 | `8h`, `3600s`, `7d` | 纯数字 `28800`（缺少单位） |
| CORS allowed-methods | YAML list 格式 | 逗号分隔字符串 |
| BasePO 子类 | 不重复声明 id/createTime/updateTime/deleted | 重复声明导致类型冲突 |
| 乐观锁 | 需要时继承 VersionedPO / VersionedEntity | 所有实体都加 version（表中无 version 列会报错） |
| Security SPI 实现 | 用 `@Service` 即可，框架自动检测 | 加 `@Import` 或 `@Component` |
| SecurityUserDetails | builder 必须设 userId（写入 JWT） | 不设 userId → /userinfo 无法直接查询 |
| permit-all-paths | 不配置，用默认白名单；要加路径时整体替换，先把默认路径全部列出来 | 写 `/api/auth/**`（userinfo 被跳过认证）；只列自己的路径（漏掉的默认路径被拦住，接口文档 401） |
| @MapperScan | 启动类必须加 | 缺失 → BaseRepository 不注册 |
| `response-wrapper.enabled` | 默认关，须显式 `=true` opt-in | 依赖全局包装的 Controller 裸返回 DTO，前端拦截器透传 → 业务字段 undefined（`@EnableApiResponseWrapper` 已 `@Deprecated` 纯标记） |
| `jackson.enabled` | 默认关，须显式 `=true` 让 Long→String / 日期格式装配 | 不开则 19 位雪花 id 按 JSON number 序列化，前端 `JSON.parse` 丢精度（如「合同/任务不存在」） |
| BasePO 主键泛型 | PO 声明 `extends BasePO<Long>`，则 `getId()` 直接返回 `Long` | 持有裸 `BasePO` 引用才需 `(Long) po.getId()`；泛型已参数化时强转是冗余（无害但无意义） |
| *ByField 字段名 | 传 Java 驼峰 `"createTime"` | 传数据库列名 `"create_time"`（也兼容，但不推荐） |
| i18n 业务消息 | 在业务项目 resources 下放 messages.properties | 修改框架 JAR 内的 properties |

---

## 升级后默认关的配置开关（静默降级类）

FastDDD 1.0 将部分原「开箱即用」的机制改为**显式 opt-in**，属性默认 `false`，且**不报错、只静默降级**——后端日志干净，问题全在前端才暴露。升级或新环境部署后若页面异常却无后端报错，优先排查这两项：

| 配置 | 默认 | 漏配症状 | 排查 |
|------|------|---------|------|
| `fastddd.web.response-wrapper.enabled` | false | Controller 裸返回 DTO（无 `{code,data}` 外壳），前端拦截器透传、业务字段 undefined | `curl` 看响应根有无 `code/data` 外壳 |
| `fastddd.jackson.enabled` | false | Long→String 未注册，19 位雪花 id 前端 `JSON.parse` 丢精度（如「合同/任务不存在」）；日期格式不生效 | Python `repr(id)` 看带不带引号（字符串有引号、number 无） |

两者均建议在基线配置（`application.yml` / 模板 `application.yml.example`）显式开启：

```yaml
fastddd:
  web:
    response-wrapper:
      enabled: true
  jackson:
    enabled: true
    long-to-string: true
    date-time-format: "yyyy-MM-dd'T'HH:mm:ss"   # 显式钉回 ISO，避免框架默认空格分隔让前端 new Date 解析失败
```

> **识别规律**：升级 changelog 里**凡 `@Deprecated` 注解**（如 `@EnableApiResponseWrapper`），多半意味着原机制改成了属性开关——去源码 grep 该注解类级/方法级新的 `@ConditionalOnProperty`，确认默认值与漏配后果。
>
> **防御**：本地 `application.yml` 常被 `.gitignore` 忽略，根因配置务必同步进 tracked 的 `application.yml.example` 模板，否则新部署静默回归。

---

## 常用工具类

| 类 | 用途 |
|----|------|
| `Assert` | 参数校验，失败抛 `BusinessException` |
| `Messages` | i18n 国际化消息获取 (`Messages.get(code, args...)`) |
| `CacheService` | 两级缓存编程 API (get/put/evict/getOrLoad/multiGet) |
| `JsonUtils` | JSON 序列化/反序列化 |
| `NamingUtils` | 命名转换 (camelCase ↔ snakeCase ↔ PascalCase) |
| `Result<T>` | 通用结果包装（**已废弃**，请使用 `ApiResponse<T>`） |
| `ApiResponse<T>` | 统一响应包装（推荐），位于 `com.gallop.fastddd.web.response`，经 `fastddd.web.response-wrapper.enabled=true` opt-in 由 `SmartResponseAdvice` 自动包装 Controller 返回值 |
| `PageResult<T>` | 分页结果包装 |
| `SearchService` | 全文搜索 SPI (SQL/Meilisearch 双后端) |
| `SearchQuery` | 搜索查询构建器 (关键词+字段+过滤+排序+分页) |
| `SearchResult<T>` | 搜索结果 (分页+高亮+聚合+后端标识) |
| `DomainModelType` | 模型类型枚举 (ANEMIC/RICH) |
| `CurrentUserProvider` | 当前用户 ID 提供者 SPI（默认返回 "system"） |
