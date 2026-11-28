package games.moegirl.sinocraft.sinobrush.data.gen.recipe;

import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinocore.data.gen.recipe.AbstractRecipeProvider;
import games.moegirl.sinocraft.sinocore.data.gen.DataGenContext;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public class RecipeProvider extends AbstractRecipeProvider {
    public static final String GROUP = "sinoseries:sinobrush";

    public RecipeProvider(DataGenContext context) {
        super(context);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, SBRItems.INK_BOTTLE.get(), 6)
                .pattern("BCB")
                .pattern("BWB")
                .pattern("BCB")
                .define('B', Items.GLASS_BOTTLE)
                .define('C', ItemTags.COALS)
                .define('W', Items.WATER_BUCKET)
                .unlockedBy("got_water", has(Items.WATER_BUCKET))
                .group(GROUP)
                .showNotification(true)
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, SBRItems.XUAN_PAPER.get())
                .pattern("PP")
                .pattern("PP")
                .define('P', Items.PAPER)
                .unlockedBy("got_paper", has(Items.PAPER))
                .group(GROUP)
                .showNotification(true)
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, SBRItems.WRITING_DESK.get())
                .pattern("PPP")
                .pattern("S S")
                .pattern("S S")
                .define('P', ItemTags.PLANKS)
                .define('S', Items.STICK)
                .unlockedBy("got_planks", has(ItemTags.PLANKS))
                .group(GROUP)
                .showNotification(true)
                .save(output);

        brushRecipe(output, SBRItems.BRUSH.get(), Items.WHITE_WOOL, "got_white_wool", " S", "W ");
        brushRecipe(output, SBRItems.SHORT_LANGHAO_BRUSH.get(), Items.RABBIT_HIDE, "got_rabbit_hide", " S", "W ");
        brushRecipe(output, SBRItems.SMALL_YANGHAO_BRUSH.get(), Items.WHITE_WOOL, "got_white_wool", "S", "W");
        brushRecipe(output, SBRItems.LARGE_YANGHAO_BRUSH.get(), Items.WHITE_WOOL, "got_white_wool", " S", "WS", "W ");

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, SBRItems.FOLDED_FAN.get())
                .pattern("SPP")
                .pattern("SPP")
                .pattern("ISS")
                .define('S', Items.STICK)
                .define('P', Items.PAPER)
                .define('I', Items.IRON_NUGGET)
                .unlockedBy("got_stick", has(Items.STICK))
                .group(GROUP)
                .showNotification(true)
                .save(output);
    }

    private void brushRecipe(RecipeOutput output, Item brush, Item bristles, String unlockCriterion, String... pattern) {
        var recipe = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, brush);
        for (String row : pattern) {
            recipe.pattern(row);
        }
        recipe.define('S', Items.STICK)
                .define('W', bristles)
                .unlockedBy(unlockCriterion, has(bristles))
                .group(GROUP)
                .showNotification(true)
                .save(output);
    }
}
