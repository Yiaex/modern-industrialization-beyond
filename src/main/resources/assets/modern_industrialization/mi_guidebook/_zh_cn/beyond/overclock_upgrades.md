---
navigation:
  title: "超频升级与单刻并行"
  icon: "modern_industrialization_beyond:iv_overclock_upgrade"
  parent: modern_industrialization:beyond_progression.md
  position: 20
---

# 超频升级与单刻并行

| 解锁阶段 | 升级 | 单件额定加成（EU/t） |
| --- | --- | ---: |
| LV | 基础升级 | 2 |
| MV | 进阶升级 | 16 |
| HV | 中级升级 | 64 |
| EV | 精英升级 | 512 |
| IV | 精密超频升级 | 4,096 |
| LuV | 纳米超频升级 | 32,768 |
| ZPM | 等离子超频升级 | 262,144 |
| QT、ST | 量子升级 | 2,048,000,000 |

同一种升级可堆叠安装。精密、纳米和等离子升级依次在精密制造中心、纳米制造中心和等离子加工中心用前一级升级制作。量子升级在 QT 解锁，是 ST 继续使用的终档升级。一个槽可装 64 枚，单枚额定 +2,048,000,000 EU/t，满组为 +131,072,000,000 EU/t。原有量子升级随版本更新生效，可以直接补装。

默认 ST 大型机器每条基础并行的上限是 1,024,000,000 EU/t，一枚已足以达到这条上限。更高功率的机器可以继续叠加。实际产量取决于机器、供电和每份配方的耗能。

<Recipe id="modern_industrialization_beyond:precision_manufacturing/iv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/luv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:plasma_processing/zpm_overclock_upgrade" />
<Recipe id="modern_industrialization:electric_age/upgrades/quantum" />

## 安装与调节

**带 MI 升级槽的电动加工机**可在机器界面装入或取出升级，手持升级右击也可装入。升级提高功率上限。让机器持续加工同一配方，效率升到足以在一刻完成一份时，达到上限前的余量就可用于同一配方。MIB 小型选矿机也支持这个升级槽，可以同时保留原有的专精模块。

**MIB 大型机器**可用升级右击控制器安装，潜行并用空手右击可取回整组。升级加成与工艺记忆共同提高每条基础并行的加工功率，受机器外壳的单份功率上限约束。看控制器状态页可查额定加成和上一刻的完成份数。自动并行模式允许用富余功率继续加工。手动设置单线程并行限额时，该值同时限制每线程、每刻的完成份数。控制器的总功率限额对所有线程仍然有效。

## 单刻结算示例

电动研磨机将一个煤磨成煤粉需要 200 EU。装入一枚精英升级，研磨机的功率上限是 544 EU/t。效率升满、供电与输入输出都充足时，第一刻产出 2 份煤粉，并将 144 EU 付给第 3 份。两刻合计产出 5 份，第 6 份已付 88 EU。停机和保存后，这份已投入的原料及进度可继续加工。

每份产物都需要相应原料和电量。出料仓满时先腾出空间。催化剂按配方保留，概率副产物按实际加工份数结算。配方的最低电压、洁净度、线圈和其他工艺条件仍须满足。
