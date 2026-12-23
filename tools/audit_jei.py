import pathlib, re, json, sys
r=pathlib.Path(__file__).resolve().parent.parent
rec=(r/"src/main/java/com/arzh/atomicforge/TransmutationRecipes.java").read_text()
recipes=re.findall(r"new Recipe\(Items\.(\w+), (\d+), Items\.(\w+), (\d+), (\d+), (\d+), (\d+), (\d+)\)",rec)
assert len(recipes)==7, recipes
iron=[x for x in recipes if x[0]=="IRON_INGOT" and x[2]=="GOLD_INGOT"]
assert iron==[("IRON_INGOT","8","GOLD_INGOT","1","6000","1000","800","9")], iron
plug=(r/"src/main/java/com/arzh/atomicforge/compat/jei/AtomicForgeJeiPlugin.java").read_text()
assert "@JeiPlugin" in plug and "implements IModPlugin" in plug
assert "addRecipeCategories" in plug and "addRecipes(TransmutationCategory.TYPE, TransmutationRecipes.ALL)" in plug
assert plug.count("addRecipeCatalyst")>=5
cat=(r/"src/main/java/com/arzh/atomicforge/compat/jei/TransmutationCategory.java").read_text()
for k in ["steam","coolant","time","ring","input","output"]: assert f"jei.atomicforge.{k}" in cat
lang=json.loads((r/"src/main/resources/assets/atomicforge/lang/en_us.json").read_text())
for k in ["transmutation","input","output","steam","coolant","time","ring","cold_water","ice_water"]:
    assert f"jei.atomicforge.{k}" in lang, k
print(f"JEI audit OK: {len(recipes)} recipes, Iron->Gold {iron[0]}, catalysts={plug.count('addRecipeCatalyst')}")
