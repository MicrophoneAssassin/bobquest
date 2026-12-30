# Notes for `alchemy/`

Ingredient alchemy. Ingredients and their one effect are the `ingredient` item data map; `AlchemyBrewing` is an `IBrewingRecipe` for the vanilla brewing stand, and ingredient potions store their recipe in custom data so each brewing step rebuilds them. Potion perks apply when a potion is taken out of the stand (`PlayerBrewedPotionEvent`), once per potion.
