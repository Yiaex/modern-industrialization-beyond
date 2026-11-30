---
navigation:
  title: "物质复制与黑名单约束"
  icon: "modern_industrialization:uu_matter_bucket"
  position: 303
  parent: modern_industrialization:endgame.md
item_ids:
  - modern_industrialization:replicator
  - modern_industrialization_beyond:large_matter_replicator
---

# E = mc² 与大型物质复制工厂

<ItemImage id="modern_industrialization:uu_matter_bucket" />

当你的工业体系步入 **QT（量子工业时代）** 后，你可以解锁重绑后的 **原版复制机**（要求 `QT` 阶段、`quantum_compute_core` 与 `quantum_upgrade`），并进一步升级为支持多线程与高并行的 **QT 大型物质复制工厂**。

<GameScene zoom="1.8" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_matter_replicator" />
</GameScene>

<Recipe id="modern_industrialization_beyond:quantum_manufacturing/large_matter_replicator" />

## 严格的防跳阶复制黑名单
为保证后期工业平衡，以下物品与流体已全部加入 `modern_industrialization:replicator_blacklist`（原版与 MIB 复制机均严格禁止复制）：
- 全部 20 座大型机器控制器与 **工业工艺记忆芯片**；
- IV–ST 全部多核工业处理器、ST 并行核心与 ST 外壳；
- 聚变控制核心、量子计算核心、致密 UU 晶体、维度锚定模块以及全部 ST 反物质/奇异物质/时空材料与高阶流体。

量子复制不再是终点——接下来请前往 **ST 时空工业时代**！
