# Surfing Tile 重构计划

## 架构重构

### 1. 采用 Clean Architecture + MVVM
```
presentation/
  ├── tile/
  │   ├── SurfingTileService (简化，只负责 UI)
  │   └── TileViewModel
  ├── settings/
  │   ├── SettingsActivity
  │   └── SettingsFragment
  └── main/
      ├── MainActivity
      └── MainViewModel

domain/
  ├── model/
  │   ├── TileState
  │   ├── ProxyNode
  │   └── ServiceStatus
  ├── usecase/
  │   ├── ToggleProxyUseCase
  │   ├── SwitchNodeUseCase
  │   └── GetCurrentStateUseCase
  └── repository/
      ├── ProxyRepository (interface)
      └── PreferencesRepository (interface)

data/
  ├── repository/
  │   ├── ProxyRepositoryImpl
  │   └── PreferencesRepositoryImpl
  ├── datasource/
  │   ├── ShellCommandExecutor
  │   └── PreferencesDataSource
  └── model/
      └── CommandResult

di/
  └── AppModule (Dependency Injection)
```

### 2. 关键改进点

#### 线程安全
- 使用 `AtomicInteger` 替代 `clickCount`
- 使用 `synchronized` 或 `Mutex` 保护临界区
- 使用 Kotlin Coroutines 替代 ExecutorService

#### 状态管理
- 使用 StateFlow 管理状态
- 实现状态机模式
- 添加状态转换验证

#### 错误处理
- 使用 Result/Either 类型
- 实现重试机制
- 添加降级策略

#### 性能优化
- 缓存 SharedPreferences 值
- 使用对象池复用 Runnable
- 批量处理日志

#### 可测试性
- 所有依赖通过接口注入
- 使用 Repository 模式
- 添加单元测试和集成测试

## 技术栈升级建议

### 当前
- Java
- 原生 Android API
- 手动依赖管理

### 建议升级到
- Kotlin (更简洁、安全)
- Kotlin Coroutines (异步处理)
- Hilt/Koin (依赖注入)
- JUnit5 + MockK (测试)
- Timber (日志)

## 实施步骤

### Phase 1: 基础重构 (不改变功能)
1. 提取常量和配置类
2. 拆分 SurfingTileService 为多个类
3. 添加接口抽象
4. 改进错误处理

### Phase 2: 架构升级
1. 引入 Repository 层
2. 实现 UseCase
3. 添加 ViewModel
4. 引入依赖注入

### Phase 3: 技术栈升级
1. 迁移到 Kotlin
2. 使用 Coroutines
3. 添加单元测试
4. 性能优化

### Phase 4: 功能增强
1. 添加错误恢复机制
2. 实现状态持久化
3. 添加通知功能
4. 支持多配置文件
