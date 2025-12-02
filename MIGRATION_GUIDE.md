# 迁移指南

## 🎯 目标

将现有的 `SurfingTileService` 迁移到重构后的架构，同时保持功能完整性。

## 📋 迁移步骤

### Step 1: 准备工作（30 分钟）

1. **备份当前代码**
```bash
git checkout -b refactor-backup
git commit -am "Backup before refactoring"
git checkout -b feature/refactor-architecture
```

2. **确保所有新文件已创建**
```
✅ domain/model/TileState.java
✅ domain/model/ProxyNode.java
✅ domain/model/CommandResult.java
✅ domain/repository/ProxyRepository.java
✅ domain/usecase/ClickHandler.java
✅ data/config/AppConfig.java
✅ data/executor/ShellCommandExecutor.java
✅ data/repository/ProxyRepositoryImpl.java
✅ presentation/tile/DoubleClickDetector.java
✅ presentation/tile/TileUpdater.java
✅ util/VibrationHelper.java
✅ SurfingTileServiceRefactored.java
```

### Step 2: 并行测试（1-2 天）

#### 2.1 在 AndroidManifest.xml 中注册新服务

```xml
<!-- 保留原有服务 -->
<service
    android:name=".SurfingTileService"
    android:exported="true"
    android:icon="@drawable/ic_surfing_tile"
    android:label="Surfing (旧版)"
    android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>

<!-- 添加新服务 -->
<service
    android:name=".SurfingTileServiceRefactored"
    android:exported="true"
    android:icon="@drawable/ic_surfing_tile"
    android:label="Surfing (新版)"
    android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>
```

#### 2.2 测试新服务

1. 安装应用
2. 在快捷设置中添加两个磁贴
3. 对比测试功能：
   - ✅ 单击切换状态
   - ✅ 双击切换模式
   - ✅ 振动反馈
   - ✅ 日志输出
   - ✅ 长按功能

#### 2.3 性能测试

```java
// 添加性能监控代码
public class PerformanceMonitor {
    private long startTime;
    
    public void start() {
        startTime = System.currentTimeMillis();
    }
    
    public long end(String operation) {
        long duration = System.currentTimeMillis() - startTime;
        Log.d("Performance", operation + " took " + duration + "ms");
        return duration;
    }
}

// 在关键操作中使用
PerformanceMonitor monitor = new PerformanceMonitor();
monitor.start();
clickHandler.handleSingleClick();
monitor.end("Single click");
```

### Step 3: 完全迁移（1 小时）

#### 3.1 更新 AndroidManifest.xml

```xml
<!-- 删除旧服务，只保留新服务 -->
<service
    android:name=".SurfingTileServiceRefactored"
    android:exported="true"
    android:icon="@drawable/ic_surfing_tile"
    android:label="@string/tile_label"
    android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>
```

#### 3.2 重命名类

```bash
# 将 SurfingTileServiceRefactored 重命名为 SurfingTileService
# 方法 1: 使用 IDE 重构功能
# 方法 2: 手动修改
```

```java
// 修改类名
public class SurfingTileService extends TileService {
    // ... 使用重构后的代码
}
```

#### 3.3 删除旧代码

```bash
# 删除旧的 SurfingTileService.java（如果已重命名）
# 或者保留作为参考，添加 @Deprecated 注解
```

### Step 4: 验证和发布（1 天）

#### 4.1 完整测试清单

- [ ] 单击功能正常
- [ ] 双击功能正常
- [ ] 状态显示正确
- [ ] 振动反馈正常
- [ ] 日志输出正确
- [ ] 长按功能正常
- [ ] 配置修改生效
- [ ] 内存使用正常
- [ ] 无崩溃
- [ ] 无 ANR

#### 4.2 回归测试

测试所有边界情况：
- 快速连续点击
- 服务未启动时点击
- 网络请求超时
- Root 权限不足
- 配置文件损坏

#### 4.3 发布

```bash
git add .
git commit -m "Refactor: Migrate to clean architecture"
git push origin feature/refactor-architecture

# 创建 Pull Request
# 代码审查
# 合并到主分支
```

## 🔧 故障排查

### 问题 1: 编译错误

**症状**：找不到某些类

**解决**：
```bash
# 清理并重新构建
./gradlew clean
./gradlew build
```

### 问题 2: 运行时崩溃

**症状**：NullPointerException

**检查**：
1. 确保所有依赖都已初始化
2. 检查 `onCreate()` 方法
3. 添加空值检查

```java
@Override
public void onCreate() {
    super.onCreate();
    try {
        initializeDependencies();
    } catch (Exception e) {
        Log.e(TAG, "Failed to initialize", e);
        // 降级到安全模式
    }
}
```

### 问题 3: 功能不一致

**症状**：新版本行为与旧版本不同

**解决**：
1. 对比日志输出
2. 检查状态转换逻辑
3. 验证配置读取

```java
// 添加详细日志
logDebug("Old state: " + oldState);
logDebug("New state: " + newState);
logDebug("Expected: " + expectedState);
```

## 📊 迁移检查表

### 代码质量

- [ ] 所有类都有清晰的职责
- [ ] 没有超过 200 行的类
- [ ] 所有公共方法都有文档注释
- [ ] 使用了合适的访问修饰符
- [ ] 没有魔法数字
- [ ] 没有硬编码字符串

### 架构

- [ ] 分层清晰（Presentation, Domain, Data）
- [ ] 依赖方向正确（向内依赖）
- [ ] 使用接口抽象
- [ ] 没有循环依赖

### 测试

- [ ] 核心业务逻辑有单元测试
- [ ] 测试覆盖率 > 70%
- [ ] 所有边界情况都有测试
- [ ] 集成测试通过

### 性能

- [ ] 没有内存泄漏
- [ ] 响应时间 < 100ms
- [ ] 配置读取使用缓存
- [ ] 线程使用合理

### 文档

- [ ] README 已更新
- [ ] 代码注释完整
- [ ] 架构图已更新
- [ ] API 文档已更新

## 🎉 迁移完成

恭喜！你已经成功将代码迁移到现代化的架构。

### 后续优化建议

1. **添加单元测试**
   - 为 `ClickHandler` 添加测试
   - 为 `ProxyRepositoryImpl` 添加测试
   - 使用 MockK 或 Mockito

2. **迁移到 Kotlin**
   - 更简洁的语法
   - 空安全
   - 协程支持

3. **添加依赖注入**
   - 使用 Hilt 或 Koin
   - 自动管理依赖

4. **添加 CI/CD**
   - 自动化测试
   - 自动化构建
   - 自动化发布

5. **性能监控**
   - 添加 Firebase Performance
   - 监控崩溃率
   - 监控 ANR

## 📚 参考资料

- [Android Architecture Guide](https://developer.android.com/topic/architecture)
- [Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html)
- [SOLID Principles](https://en.wikipedia.org/wiki/SOLID)
- [Effective Java](https://www.oreilly.com/library/view/effective-java/9780134686097/)
