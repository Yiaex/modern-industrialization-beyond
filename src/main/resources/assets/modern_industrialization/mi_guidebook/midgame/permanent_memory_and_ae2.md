---
navigation:
  title: "Permanent Memory, AE2 & Smart Stock"
  icon: "modern_industrialization_beyond:process_memory_chip"
  position: 8
---

# Permanent Memory, AE2 & Smart Stock Maintenance

Open a large machine controller to access the redstone module slot and the overclock upgrade slot directly below it. Shift-click to install or remove a stack. **Manage** opens recipe memory, patterns, the queue, settings and structure preview.

The Industrial Pattern Hatch shows 18 patterns per page. The three left toolbar buttons control dispatch priority, Pattern Access Terminal visibility and waiting for products to return. Click the priority button, enter an integer and confirm. Higher-priority hatches receive matching jobs first. A busy hatch can pass work to the next available provider. Hidden hatches still serve crafting CPUs. When waiting is enabled, this hatch accepts another dispatch after its previous products reach ME storage. Other hatches can continue working. The defaults are priority 0, visible in the terminal and continuous dispatch. **Manage** opens the recipe inspector, threads, pattern controls and stock rules.

- **100% Permanent Shared Memory**: Keyed by real MI `recipeId` + semantic content fingerprint. Zero decay across recipe switches, thread switches, in-place upgrades, v1→v2 migrations, and server restarts.
- **One-Way Process Memory Chip**: Right-click a controller with an empty chip to move all memory (clears source controller — zero duplication!).
- **Optional AE2 ME Pattern Hatches (MV / EV / IV / ZPM)**:
  - Same-recipe patterns merge cleanly into 1 queue (never occupy 2 threads!).
  - Keep your single-craft processing pattern and enter the desired quantity in the terminal. The CPU sends matching copies together when it has their ingredients and enough AE power. When the queue is full, the remaining materials stay in that CPU.
  - The MV, EV, IV and ZPM hatches buffer 32, 128, 256 and 1,024 recipe operations respectively per configured base parallel lane. Right-click the controller with a charged Just Dire Things Time Wand containing Time Fluid to speed up processing when materials and EU are available.
  - Different recipes isolate raw materials in dedicated pools (`IsolatedInputPool`) and return outputs safely via persistent `PendingMEReturnBuffer`.
- **Smart Low-Priority ME Stock Maintenance**:
  - Configurable target item/fluid, start/stop thresholds, max batch parallel, and power cap.
  - Polls at low frequency (every 60 ticks), accounts for in-flight batches, and **immediately yields whenever normal AE2 crafting tasks enter the queue**!
- **100% Standalone Without AE2**: When AE2 is not installed, all 20 machines and all 9 tiers run natively with physical MI hatches.
