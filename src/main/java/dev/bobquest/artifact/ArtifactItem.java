package dev.bobquest.artifact;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/** An artifact on its way to the castle. It does nothing in a pack; it belongs on its pedestal. */
public class ArtifactItem extends Item {
    private final Artifact artifact;

    public ArtifactItem(Artifact artifact) {
        super(new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        this.artifact = artifact;
    }

    public Artifact artifact() {
        return artifact;
    }

    /** Not in shulker boxes or bundles, where nobody would notice that it's carried. */
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.bobquest." + artifact.id() + ".desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("bobquest.artifact.belongs").withStyle(ChatFormatting.GRAY));
        if (artifact.hidden()) {
            tooltip.add(artifact.bonus());
        }
    }
}
