package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;

import io.redspace.ironsspellbooks.item.weapons.StaffItem;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Staffs wear out with Bobquest, so an anvil has to be able to mend them: with Arcane Ingots. */
@Mixin(StaffItem.class)
public abstract class StaffItemMixin extends Item {
    private StaffItemMixin(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ItemRegistry.ARCANE_INGOT.get());
    }
}
