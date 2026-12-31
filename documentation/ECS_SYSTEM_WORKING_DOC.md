# AscensionCraft ECS Entities, Inheritance & Components Reference

All `EcsEntity` JSON definitions live under `data/<namespace>/ascension/ecs_entities/<path>.json` (registered with ID `<namespace>:ecs_entities/<path>`).

---

## 1. Entity Inheritance (`extends` & `abstract`)

Entities support single or multiple inheritance via `"extends"` and template-only entities via `"abstract"`.

* **JSON Schema**:
```json
{
  "abstract": false,
  "extends": [
    "ascension:ecs_entities/base_cultivation_stage",
    "ascension:ecs_entities/fire_affinity_mixin"
  ],
  "components": [
    {
      "type": "ascension:multi_evolution",
      "manual": true
    }
  ]
}
```
* **Top-Level Fields**:
  * `abstract` *(optional, `boolean`, default `false`)* — When `true`, the entity is parsed for inheritance (`PARSED_ENTITIES`) but **not** registered into `ECS_ENTITY_REGISTRY` or `EvolutionGraph`, so it cannot be granted directly.
  * `extends` *(optional, `Identifier | Identifier[]`, default `[]`)* — Single parent ID or ordered list of parent IDs to inherit components from.
  * `components` *(required, `EcsComponent[]`)* — List of component definitions or partial overrides.
* **Resolution & Merging Rules**:
  * **Depth-First Left-to-Right with Shared-Ancestor Deduplication**: Parents are flattened recursively in order, while shared diamond ancestors (`D extends [B, C]` where both `B` and `C` extend `A`) are visited only **once** at their first appearance (`[A, B, C, D]`) so later branches don't clobber earlier overrides.
  * **Partial Component Overrides**: Any component block sharing a `"type"` with an inherited component deep-merges its JSON keys over the parent's resolved component via `EcsComponent.applyPatch(...)`.
  * **Cycle Protection**: Circular inheritance chains (`A -> B -> A`) are detected and skipped with an error log.

---

## 2. Core & Metadata Components

### `ascension:base`
A no-op marker component holding no config or runtime state.

* **JSON Schema**:
```json
{
  "type": "ascension:base"
}
```

### `ascension:base_model`
Marks an entity with model metadata (currently a stub returning `isItem() == true`).

* **JSON Schema**:
```json
{
  "type": "ascension:base_model"
}
```

### `ascension:registration`
Defines an explicit execution or registration order list for systems.

* **JSON Schema**:
```json
{
  "type": "ascension:registration",
  "system_order": [
    "ascension:some_system"
  ]
}
```
* **Fields**:
  * `system_order` *(required, `Identifier[]`)* — Ordered list of system identifiers.

### `ascension:translation`
Stores nested per-language translation maps (`language -> key -> Component`).

* **JSON Schema**:
```json
{
  "type": "ascension:translation",
  "languages": {
    "en_us": {
      "translations": {
        "title": "Foundation Stage",
        "desc": { "text": "The first step.", "color": "gold" }
      }
    }
  }
}
```
* **Fields**:
  * `languages` *(required, `Map<String, { translations: Map<String, TextComponent> }>`)*.

### `ascension:debug_random_data`
Debug/testing component that generates a random `int` on creation (`newData`) and persists it across disk save/load and network sync.

* **JSON Schema**:
```json
{
  "type": "ascension:debug_random_data"
}
```
---

## 3. Progression, Requirement & Graph Lifecycle Components

### `ascension:requirement`
Gates an `EcsEntity` behind a `BoolOperand` (`boolean | BoolPredicate`). While `condition` evaluates to `false`, the entity is **suspended** (`suspendedArchive`): its `onRemoved` hooks fire, its auto-added children are revoked, and it remains tracked until `condition` passes again (at which point it unsuspends and runs `onAdded`).

* **JSON Schema**:
```json
{
  "type": "ascension:requirement",
  "condition": {
    "type": "ascension:number_comparison",
    "predicate": {
      "type": "ascension:legacy/path_major_realm",
      "path": "ascension:foundation/essence"
    },
    "operator": ">=",
    "target": 1.0
  }
}
```
* **Fields**:
  * `condition` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Gate condition evaluated on addition, reload, and any event in `condition.recheckOn()`.
* **Lifecycle & Edge-Case Notes**:
  * **Suspension vs. Removal**: Suspended entities are persisted on disk so they automatically re-activate once their requirement is met again, whereas removing a parent via `removeEcsEntityFinal` or devolution cleans up both active and suspended states.
  * **Devolution Interaction**: If an evolved entity's archived parent had an `ascension:requirement` that later fails, automatic devolution triggers back to the parent (which then suspends until the requirement is satisfied again).

### `ascension:multi_evolution`
Allows an `EcsEntity` (optionally consuming sibling `required_entities`) to evolve into `target_entity` when `condition` passes.

* **JSON Schema**:
```json
{
  "type": "ascension:multi_evolution",
  "required_entities": [
    "ascension:ecs_entities/some_catalyst"
  ],
  "target_entity": "ascension:ecs_entities/evolved_form",
  "condition": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/some_catalyst"
  },
  "manual": false
}
```
* **Fields**:
  * `target_entity` *(required, `Identifier`)* — Resulting entity ID. Self-references are stripped/blocked automatically.
  * `required_entities` *(optional, `Identifier[]`, default `[]`)* — Sibling entities that must also be active on the `OriginSource` and will be consumed into `unwoundArchive` upon evolution.
  * `condition` *(optional, `BoolOperand` — `boolean | BoolPredicate`)* — Extra condition evaluated on the `OriginSource` and self instance.
  * `manual` *(optional, `boolean`, default `false`)* —
    * `false`: Auto-evolves whenever `Added` / `Removed` or `condition.recheckOn()` events fire, and **auto-devolves** if `condition` (or an archived parent's `ascension:requirement`) later fails.
    * `true`: Requires explicit `triggerManualEvolution(...)` and acts as a **hard boundary** that blocks automatic devolution past this step.
* **Lifecycle & Edge-Case Notes**:
  * Consumed parents move to `unwoundArchive`, and their primitive invariant indices alias to the evolved target.
  * During `isConditionStillMet` checks on an active evolved entity, consumed parents are temporarily simulated as present (`checkWithArchivedConsumed`) so predicates like `SisterEntityPredicate` don't falsely trigger devolution right after consuming the sister.

### `ascension:add_ecs_entities`
Dynamically grants child `EcsEntity` instances while this parent is active and each entry's `condition` passes, revoking them when the condition fails or the parent is removed/devolved/suspended.

* **JSON Schema**:
```json
{
  "type": "ascension:add_ecs_entities",
  "entries": [
    {
      "entity": "ascension:ecs_entities/child_ability",
      "condition": {
        "type": "ascension:sister_entity",
        "sister": "ascension:ecs_entities/unlock_flag"
      }
    }
  ]
}
```
* **Fields**:
  * `entries` *(required, `AddEntry[]`)*:
    * `entity` *(required, `Identifier`)* — Child entity ID to grant.
    * `condition` *(optional, `BoolOperand` — `boolean | BoolPredicate`)* — If omitted, the child is granted unconditionally as long as the parent exists.
* **Lifecycle & Edge-Case Notes**:
  * **OR Semantics**: Multiple entries targeting the same `entity` keep the child alive as long as *any* matching entry's condition passes.
  * **Shared Ownership**: If two parents declare the same child, the first parent to instantiate it records ownership in `Data.addedChildren` (synced to clients via `DataSyncHandler`). If that owner is removed while the second parent remains active, the second parent adopts the child on the next fixed-point pass.
  * **Save/Load Unwinding**: `Data.addedChildren` is intentionally not written to disk; children are unwound on save and replayed cleanly after root entities load.
  * **Evolved Child Teardown**: If a child has evolved (`C + S -> E`) when its parent revokes `C`, `E` is devolved first (preserving unrelated co-parent `S`) before `C` is removed.

### `ascension:legacy/add_skills`
Dynamically grants legacy skills while this parent `EcsEntity` is active and each entry's `condition` passes, revoking them via `AddSkillsSystem` when the condition fails or the parent entity is removed/devolved.

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/add_skills",
  "entries": [
    {
      "skill": "ascension:castable/test_cast"
    },
    {
      "skill": "ascension:castable/cultivation/true_breath",
      "condition": {
        "type": "ascension:sister_entity",
        "sister": "ascension:ecs_entities/some_requirement"
      }
    }
  ]
}
```
* **Fields**:
  * `entries` *(required, `AddSkillEntry[]`)*:
    * `skill` *(required, `Identifier`)* — Skill ID to grant on the `OriginSource`.
    * `condition` *(optional, `EcsPredicate`)* — If omitted, the skill is granted unconditionally as long as the owning entity is active.
* **Lifecycle & Edge-Case Notes**:
  * **OR Semantics**: Multiple entries targeting the same `skill` keep the skill granted as long as *any* matching entry's condition passes.
  * **Sync & Persistence**: `Data.addedSkills` syncs to clients via `DataSyncHandler` and is intentionally left empty on save; on reload, `AddSkillsSystem` (`OnAddedSystem` + `PredicateSystem`) re-evaluates entries and re-syncs without duplicating skills.
---

## 4. Cultivation, Stat & Technique Components

### `ascension:on_added/stat_growth`
Dynamically scales one or more groups of stat modifiers using numeric `Operand` (`double | NumberPredicate`) rules, re-evaluating and updating modifiers whenever the predicate's events fire and removing them when the owning entity is removed, suspended, or devolved (managed by `StatSystem`).

* **Single-Rule JSON Schema**:
```json
{
  "type": "ascension:on_added/stat_growth",
  "predicate": {
    "type": "ascension:legacy/path_stage_number",
    "path": "ascension:foundation/essence"
  },
  "stats": [
    {
      "id": "ascension:essence_qi_growth",
      "group": "ascension:cultivation",
      "stat": "ascension:max_qi",
      "op_group": 0,
      "value": 25.0,
      "flat": true
    }
  ]
}
```
* **Multi-Rule (`entries`) JSON Schema**:
```json
{
  "type": "ascension:on_added/stat_growth",
  "entries": [
    {
      "predicate": 1.0,
      "stats": [
        {
          "id": "ascension:flat_bonus",
          "group": "ascension:cultivation",
          "stat": "ascension:max_qi",
          "op_group": 0,
          "value": 50.0,
          "flat": true
        }
      ]
    },
    {
      "predicate": {
        "type": "ascension:legacy/path_major_realm",
        "path": "ascension:foundation/essence"
      },
      "stats": [
        {
          "id": "ascension:realm_multiplier",
          "group": "ascension:cultivation",
          "stat": "ascension:max_qi",
          "op_group": 1,
          "value": 0.1,
          "flat": false
        }
      ]
    }
  ]
}
```
* **Fields**:
  * **Single-Rule Form**:
    * `predicate` *(required, `Operand` — `double | NumberPredicate`)* — Literal number (e.g., `1.0` for static bonuses) or numeric predicate whose evaluated value multiplies each entry's `value`.
    * `stats` *(required, `StatEntry | StatEntry[]`)* — Single stat entry or list of stat modifier entries scaled by `predicate`.
  * **Multi-Rule Form**:
    * `entries` *(required, `GrowthRule[]`)* — List of `{ "predicate": Operand, "stats": StatEntry | StatEntry[] }` pairs evaluated independently on the same entity.
  * **`StatEntry` Fields**:
    * `id` *(optional, `Identifier`)* — Modifier ID (defaults to the owning `EcsEntity`'s ID if omitted).
    * `group` *(required, `Identifier`)* — Modifier group ID.
    * `stat` *(required, `Identifier`)* — Target `ZenithStat` ID.
    * `op_group` *(required, `int`)* — Operation group ordering index.
    * `value` *(required, `double`)* — Base modifier magnitude (multiplied by `predicate`).
    * `flat` *(required, `boolean`)* — `true` for flat addition, `false` for multiplier.
* **Lifecycle & Edge-Case Notes**:
  * Managed by `StatSystem` (`OnAddedSystem` + `PredicateSystem`). Modifiers are only re-applied when the evaluated scale changes beyond floating-point epsilon (`1e-12` / `1e-10`).
  * Ensure each entry defines a unique `"id"` when multiple entries on the same entity target the same `"stat"`.

### `ascension:on_added/stat` *(Deprecated — Use `ascension:on_added/stat_growth` with `"predicate": 1.0`)*
Legacy static flat or multiplier `ZenithStat` modifier component. Prefer `ascension:on_added/stat_growth` with `"predicate": 1.0` for all new entities.

* **JSON Schema**:
```json
{
  "type": "ascension:on_added/stat",
  "stats": [
    {
      "id": "ascension:some_unique_modifier_id",
      "group": "ascension:cultivation",
      "stat": "ascension:max_qi",
      "op_group": 0,
      "value": 50.0,
      "flat": true
    }
  ]
}
```

### `ascension:technique/base_technique`
Marks an `EcsEntity` as a technique and holds shared technique base behavior.

* **JSON Schema**:
```json
{
  "type": "ascension:technique/base_technique"
}
```
---

## 5. Item Components

### `ascension:item/item`
Defines basic item identity and stack size properties.

* **JSON Schema**:
```json
{
  "type": "ascension:item/item",
  "item_name": "spirit_stone",
  "stack_size": 64
}
```
* **Fields**:
  * `item_name` *(required, `String`)*
  * `stack_size` *(required, `int`)*

### `ascension:item/food`
Configures edible item properties.

* **JSON Schema**:
```json
{
  "type": "ascension:item/food",
  "nutrition": 4,
  "saturation_modifier": 0.6,
  "always_edible": true
}
```
* **Fields**:
  * `nutrition` *(required, `int`)*
  * `saturation_modifier` *(required, `float`)*
  * `always_edible` *(required, `boolean`)*

### `ascension:item/item_use`
Defines the execution order of systems triggered when an item is used.

* **JSON Schema**:
```json
{
  "type": "ascension:item/item_use",
  "system_order": [
    "ascension:consume_spirit_qi"
  ]
}
```
* **Fields**:
  * `system_order` *(required, `Identifier[]`)*

### `ascension:item_requirement`
Gates item usage/activation behind an optional `BoolOperand` (`boolean | BoolPredicate`).

* **JSON Schema**:
```json
{
  "type": "ascension:item_requirement",
  "predicate": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/foundation_stage"
  }
}
```
* **Fields**:
  * `predicate` *(optional, `BoolOperand` — `boolean | BoolPredicate`)* — Condition tested via `ItemRequirementComponent.check(source, self)` (defaults to `true` if omitted).

### `ascension:item/tooltip`
Attaches structured item tooltip definitions along with localization keys.

* **JSON Schema**:
```json
{
  "type": "ascension:item/tooltip",
  "id": "ascension:spirit_stone_tooltip",
  "name": "item.ascension.spirit_stone",
  "description": "item.ascension.spirit_stone.desc",
  "tooltip": {}
}
```
* **Fields**:
  * `id` *(required, `Identifier`)*
  * `name` *(required, `String`)* — Translation key for the item name.
  * `description` *(required, `String`)* — Translation key for the description.
  * `tooltip` *(required, `AscensionItemTooltipDefinition`)* — Structured tooltip layout object.
---

## 6. ECS Predicates (`EcsPredicate`)

Predicates can be attached to `ascension:requirement` (`"condition"`), `ascension:multi_evolution` (`"condition"`), `ascension:add_ecs_entities` (`"condition"`), `ascension:legacy/add_skills` (`"condition"`), `ascension:item_requirement` (`"predicate"`), `ascension:on_added/stat_growth` (`"predicate"`), or nested inside combinator predicates.

### Runtime Execution & Event Routing Architecture
* **Compiled Predicate Trees (`PredicateCompiler`)**: Non-legacy predicate ASTs are compiled on demand and cached per datapack reload into primitive-specialized, constant-folded `CompiledBoolPredicate` (`boolean`) and `CompiledDoublePredicate` (`double`) call chains—eliminating per-evaluation `Double` boxing and AST traversal overhead.
* **Server-Tick-Boundary Debouncing (`EcsEntityEventRouter`)**:
  * Every incoming `OriginSourceEvent` is strictly scoped to the `OriginSource` that fired it.
  * Immediate lifecycle events (`EcsEntityEvent.Added.Post`, `EcsEntityEvent.Removed.Post`) trigger synchronous `recheck` cascades so entity/child/evolution graphs settle within the same call.
  * All other events (e.g., realm changes, damage, resource updates) are coalesced per `OriginSource` and flushed once at the end of the server tick (`ServerTickEvent.Post`), preventing redundant rechecks when multiple events fire in the same tick.

### Defining & Referencing Predicates (`"type"` vs `"id"`)
Anywhere an `EcsPredicate`, `Operand`, or `BoolOperand` is expected, you can either define a predicate **inline** with `"type"` or **reference a standalone predicate JSON** with `"id"`:

1. **Standalone Predicate Files**: Place JSON files under `data/<namespace>/ascension/predicate/<path>.json` (registered in `PREDICATE_REGISTRY` as `<namespace>:predicate/<path>`). Standalone predicates may also reference other standalone predicates via `"id"` in any file order (circular references are detected and logged).
2. **Inline vs Reference Syntax**:
   * **Inline**: `{ "type": "ascension:sister_entity", "sister": "ascension:ecs_entities/fire_root" }`
   * **Reference**: `{ "id": "ascension:predicate/is_core_formation" }`

> **Shared Operand Notations**:
> * **`Operand`**: Accepts either a literal JSON number (`double`) or a `NumberPredicate` object (`{ "type": ... }` or `{ "id": ... }`).
> * **`BoolOperand`**: Accepts either a literal JSON boolean (`true` / `false`) or a `BoolPredicate` object (`{ "type": ... }` or `{ "id": ... }`).

### `ascension:sister_entity`
Checks whether the `OriginSource` currently holds another active `EcsEntity` (and optionally whether that entity carries a specific component).

* **JSON Schema**:
```json
{
  "type": "ascension:sister_entity",
  "sister": "ascension:ecs_entities/fire_root",
  "component_id": "ascension:on_added/stat_growth"
}
```
* **Fields**:
  * `sister` *(required, `Identifier`)* — Target `EcsEntity` ID to check for.
  * `component_id` *(optional, `Identifier`)* — If present, `sister` must also have an active component matching this ID.
* **Rechecks On**: `EcsEntityEvent.Added`, `EcsEntityEvent.Removed`.

### `ascension:legacy/has` *(Legacy)*
Checks whether the `OriginSource` owns a legacy path, technique, skill, physique, or bloodline.

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/has",
  "category": "path",
  "sister": "ascension:foundation/essence"
}
```
* **Fields**:
  * `category` *(required, `"path" | "technique" | "skill" | "physique" | "bloodline"`)* — Legacy category to query.
  * `sister` *(required, `Identifier`)* — Target ID to check.
* **Rechecks On**: `PathAddedEvent`, `PathRemovedEvent`, `TechniqueEvent`, `SkillEvent`, `PhysiqueChangedEvent`, `PhysiqueEvent`, `BloodlineEvent`.

### `ascension:legacy/path` *(Legacy)*
Checks whether the `OriginSource` has a specific cultivation path at an exact major and minor realm.

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/path",
  "path": "ascension:foundation/essence",
  "major_realm": 1,
  "minor_realm": 3
}
```
* **Fields**:
  * `path` *(required, `Identifier`)* — Cultivation path ID.
  * `major_realm` *(required, `int`)* — Required major realm index.
  * `minor_realm` *(required, `int`)* — Required minor realm index.
* **Rechecks On**: `PathEvent`.

### `ascension:not`
Inverts the boolean result of a wrapped `BoolOperand`.

* **JSON Schema**:
```json
{
  "type": "ascension:not",
  "predicate": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/cursed_mark"
  }
}
```
* **Fields**:
  * `predicate` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Inner boolean operand whose result is negated (`!predicate`). Non-`BoolPredicate` objects log an error and evaluate to `false`.
* **Rechecks On**: Aggregates all events from `predicate.recheckOn()`.

### `ascension:any_of`
Logical `OR` combinator that passes if **at least one** child `BoolOperand` evaluates to `true`.

* **JSON Schema**:
```json
{
  "type": "ascension:any_of",
  "predicates": [
    {
      "type": "ascension:sister_entity",
      "sister": "ascension:ecs_entities/fire_root"
    },
    {
      "type": "ascension:sister_entity",
      "sister": "ascension:ecs_entities/lightning_root"
    }
  ]
}
```
* **Fields**:
  * `predicates` *(required, `BoolOperand[]` — `(boolean | BoolPredicate)[]`)* — List of boolean operands evaluated in order (short-circuits on the first `true`). Empty lists evaluate to `false`.
* **Rechecks On**: Union of `recheckOn()` events across all child operands.

### `ascension:all_of`
Logical `AND` combinator that passes only if **every** child `BoolOperand` evaluates to `true`.

* **JSON Schema**:
```json
{
  "type": "ascension:all_of",
  "predicates": [
    {
      "type": "ascension:sister_entity",
      "sister": "ascension:ecs_entities/foundation_stage"
    },
    {
      "type": "ascension:not",
      "predicate": {
        "type": "ascension:sister_entity",
        "sister": "ascension:ecs_entities/qi_deviation"
      }
    }
  ]
}
```
* **Fields**:
  * `predicates` *(required, `BoolOperand[]` — `(boolean | BoolPredicate)[]`)* — List of boolean operands evaluated in order (short-circuits on the first `false`). Empty lists evaluate to `true`.
* **Rechecks On**: Union of `recheckOn()` events across all child operands.

### `ascension:legacy/path_stage_number` *(Legacy)*
Returns the total number of minor stages progressed on `path` (counting completed minor realms from prior major realms plus the current minor realm, or `0` if absent).

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/path_stage_number",
  "path": "ascension:foundation/essence"
}
```
* **Fields**:
  * `path` *(required, `Identifier`)* — Cultivation path ID.
* **Rechecks On**: `PathEvent`.

### `ascension:legacy/path_major_realm` *(Legacy)*
Returns the current major realm index on `path` (or `0` if absent or uninitialized).

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/path_major_realm",
  "path": "ascension:foundation/essence"
}
```
* **Fields**:
  * `path` *(required, `Identifier`)* — Cultivation path ID.
* **Rechecks On**: `PathEvent`.

### `ascension:legacy/path_minor_realm` *(Legacy)*
Returns the current minor realm index within the current major realm on `path` (or `0` if absent or uninitialized).

* **JSON Schema**:
```json
{
  "type": "ascension:legacy/path_minor_realm",
  "path": "ascension:foundation/essence"
}
```
* **Fields**:
  * `path` *(required, `Identifier`)* — Cultivation path ID.
* **Rechecks On**: `PathEvent`.

### `ascension:number_comparison`
Bridges numeric operands into a `BoolPredicate` by comparing `predicate` against `target` using floating-point tolerant equality (`approxEquals`).

* **JSON Schema**:
```json
{
  "type": "ascension:number_comparison",
  "predicate": {
    "type": "ascension:legacy/path_major_realm",
    "path": "ascension:foundation/essence"
  },
  "operator": ">=",
  "target": 3.0
}
```
* **Fields**:
  * `predicate` *(required, `Operand` — `double | NumberPredicate`)* — Left-hand numeric value or predicate.
  * `operator` *(optional, `String`, default `">="`)* — Comparison operator (`"=="` / `"eq"`, `"!="` / `"neq"`, `">"` / `"gt"`, `">="` / `"gte"`, `"<"` / `"lt"`, `"<="` / `"lte"`).
  * `target` *(required, `Operand` — `double | NumberPredicate`)* — Right-hand threshold number or predicate.
* **Rechecks On**: Union of `recheckOn()` events across `predicate` and `target`.

### `ascension:number_function`
Applies unary, binary, or variadic list math operations to `Operand` (`double | NumberPredicate`) inputs.

* **JSON Schema**:
```json
{
  "type": "ascension:number_function",
  "op": "clamp",
  "predicate": {
    "type": "ascension:number_function",
    "op": "divide",
    "predicate": {
      "type": "ascension:legacy/path_stage_number",
      "path": "ascension:foundation/essence"
    },
    "right": 3.0
  },
  "min": 0.0,
  "max": 9.0
}
```
* **Fields**:
  * `op` *(required, `String`)* —
    * **Variadic or Binary**: `"add"` / `"sum"` (`"+"`), `"multiply"` / `"product"` (`"*"`), `"min"`, `"max"`.
    * **Binary**: `"subtract"` (`"-"`), `"divide"` (`"/"`), `"pow"` (`"^"`).
    * **Unary**: `"clamp"`, `"negate"`, `"inverse"`, `"abs"`, `"floor"`, `"ceil"`, `"round"`, `"sqrt"`, `"step"`.
  * `predicate` *(optional, `Operand` — `double | NumberPredicate`)* — Primary / left-hand operand (required for unary and binary ops).
  * `right` *(optional, `Operand` — `double | NumberPredicate`)* — Right-hand operand (required for binary ops).
  * `predicates` *(optional, `Operand[]` — `(double | NumberPredicate)[]`)* — Variadic operand list for `"add"` / `"sum"`, `"multiply"` / `"product"`, `"min"`, and `"max"`.
  * `min` *(optional, `double`)* — Lower bound for `"clamp"` (automatically swapped if `min > max`), or activation threshold (default `1.0`) for `"step"`.
  * `max` *(optional, `double`)* — Upper bound for `"clamp"`.
* **Rechecks On**: Union of `recheckOn()` events across all nested `NumberPredicate` operands.

### `ascension:conditional_bool`
Ternary branching predicate (`condition ? then : else`) for boolean operands.

* **JSON Schema**:
```json
{
  "type": "ascension:conditional_bool",
  "condition": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/core_formation"
  },
  "then": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/fire_affinity"
  },
  "else": false
}
```
* **Fields**:
  * `condition` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Condition tested to pick a branch. Non-`BoolPredicate` objects evaluate to `false` immediately without running `else`.
  * `then` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Evaluated when `condition` returns `true`.
  * `else` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Evaluated when `condition` returns `false`.
* **Rechecks On**: Union of `recheckOn()` events across `condition`, `then`, and `else`.

### `ascension:conditional_number`
Ternary branching predicate (`condition ? then : else`) returning a numeric value from `Operand` (`double | NumberPredicate`) branches.

* **JSON Schema**:
```json
{
  "type": "ascension:conditional_number",
  "condition": {
    "type": "ascension:sister_entity",
    "sister": "ascension:ecs_entities/core_formation"
  },
  "then": {
    "type": "ascension:number_function",
    "op": "multiply",
    "predicate": {
      "type": "ascension:legacy/path_stage_number",
      "path": "ascension:foundation/essence"
    },
    "right": 2.0
  },
  "else": {
    "type": "ascension:legacy/path_stage_number",
    "path": "ascension:foundation/essence"
  }
}
```
* **Fields**:
  * `condition` *(required, `BoolOperand` — `boolean | BoolPredicate`)* — Condition tested to pick a branch.
  * `then` *(required, `Operand` — `double | NumberPredicate`)* — Value or numeric predicate evaluated when `condition` returns `true`.
  * `else` *(required, `Operand` — `double | NumberPredicate`)* — Value or numeric predicate evaluated when `condition` returns `false`.
* **Rechecks On**: Union of `recheckOn()` events across `condition` and any nested `NumberPredicate` in `then` or `else`.

