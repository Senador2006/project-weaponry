"""Writes the recipe-unlock advancements for every recipe in data/betterpvp/recipe.

Vanilla only shows a recipe in the recipe book after it is unlocked; each recipe needs an
advancement under data/<ns>/advancement/recipes/<tab>/ that unlocks it when the player gets one
of its ingredients (like the vanilla iron_sword one). Run again after adding a recipe:

    python tools/recipes/advancements.py
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[2]
DATA = ROOT / "src/main/resources/data/betterpvp"
RECIPES = DATA / "recipe"
OUT = DATA / "advancement/recipes"

# The ingredient that unlocks the recipe, when it isn't the recipe's main material.
OVERRIDES = {
    "bandage": ["minecraft:paper", "#minecraft:wool"],
    "training_dummy": ["minecraft:armor_stand"],
    "honey_flask": ["minecraft:honey_bottle"],
    "whetstone": ["minecraft:flint"],
    "combat_bag": ["minecraft:leather"],
    "kunai": ["minecraft:iron_ingot"],
    "shuriken": ["minecraft:iron_ingot"],
}


def unlockers(name, recipe):
    if name in OVERRIDES:
        return OVERRIDES[name]
    kind = recipe["type"]
    if kind == "minecraft:smithing_transform":
        return [recipe["base"]]  # the diamond weapon
    if kind == "minecraft:crafting_shaped":
        return [recipe["key"]["X"]]  # the material
    if kind == "minecraft:crafting_shapeless":
        return [i for i in recipe["ingredients"] if i.startswith("#") or i != "minecraft:leather"][-1:]
    raise ValueError(f"{name}: unknown recipe type {kind}")


def main():
    for old in OUT.rglob("*.json"):
        old.unlink()
    count = 0
    for path in sorted(RECIPES.glob("*.json")):
        name = path.stem
        recipe = json.loads(path.read_text(encoding="utf-8"))
        recipe_id = f"betterpvp:{name}"
        tab = "misc" if recipe.get("category") == "misc" else "combat"
        criteria = {
            f"has_{i.lstrip('#').split(':')[1]}": {
                "conditions": {"items": [{"items": i}]},
                "trigger": "minecraft:inventory_changed",
            }
            for i in unlockers(name, recipe)
        }
        criteria["has_the_recipe"] = {"conditions": {"recipe": recipe_id}, "trigger": "minecraft:recipe_unlocked"}
        advancement = {
            "parent": "minecraft:recipes/root",
            "criteria": criteria,
            "requirements": [list(criteria)],
            "rewards": {"recipes": [recipe_id]},
        }
        out = OUT / tab / f"{name}.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(advancement, indent=2) + "\n", encoding="utf-8")
        count += 1
    print(f"{count} advancements in {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
