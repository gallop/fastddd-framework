# FastDDD Framework API Documentation

欢迎使用 FastDDD 框架 API 文档！

## 框架简介

FastDDD 是一个基于 Spring Boot 的快速开发框架，遵循领域驱动设计（DDD）原则，提供了丰富的功能模块和最佳实践。

## 主要特性

### 🚀 核心功能
- **CRUD 操作**: 提供通用的增删改查操作，支持复杂查询条件
- **缓存管理**: 集成 Redis 缓存，支持多级缓存策略
- **事件驱动**: 基于 Spring Event 的事件驱动架构
- **配置管理**: 统一的配置管理和动态配置更新

### 📊 监控与文档
- **SQL 监控**: 基于 P6Spy 的 SQL 执行监控和性能分析
- **指标收集**: 集成 Micrometer 和 Prometheus 指标收集
- **API 文档**: 基于 OpenAPI 3.0 和 Knife4j 的 API 文档生成

### 🔒 安全与认证
- **统一认证**: 支持 JWT、OAuth2 等多种认证方式
- **权限控制**: 基于角色的访问控制（RBAC）
- **数据安全**: 敏感数据加密和脱敏处理

## API 分组说明

### default
`com.gallop.fastddd` 包下的全部接口：框架自带的接口，以及项目放在这个包下的代码的接口。

### fastddd-framework
框架自带的 `/api/**` 接口，例如引入安全模块后的登录、刷新令牌接口。

### business-api
项目自己的接口：`/business/**`、`/app/**`、`/api/**` 下不属于框架模块的接口。

## 快速开始

### 1. 添加依赖
```xml
<dependency>
    <groupId>io.github.gallop.fastddd</groupId>
    <artifactId>fast-ddd-starter</artifactId>
    <version><!-- 填 Maven Central 上的最新发布版本 --></version>
</dependency>
```

### 2. 启动类
标准的 Spring Boot 启动类即可，不需要额外的注解：
```java
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

### 3. 配置文件
接口文档默认开着，不需要配置。需要调整时：
```yaml
fastddd:
  web:
    openapi:
      enabled: true      # 接口文档（/v3/api-docs）
    knife4j:
      enabled: true      # knife4j 页面（/doc.html）
      enhance: false     # 增强功能；配了界面设置、生产屏蔽或 Basic 认证时自动打开
```

## 联系我们

- **Email**: support@fastddd.com
- **源码仓库**: https://github.com/gallop/fastddd-framework

---

*Copyright © 2026 FastDDD Contributors · Licensed under Apache-2.0.*
