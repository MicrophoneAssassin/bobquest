package dev.bobquest.skill;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;

public class SkillBookItem extends Item {
    private final Skill skill;

    public SkillBookItem(Skill skill, Properties properties) {
        super(properties);
        this.skill = skill;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ServerPlayer serverPlayer = (ServerPlayer) player;
            
            if (SkillService.grantLevel(serverPlayer, skill)) {
                ItemStack stack = player.getItemInHand(hand);
                stack.shrink(1);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            } else {
                player.displayClientMessage(Component.translatable("bobquest.skill_book.max_level", skill.displayName()), true);
            }
        }
        
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }
}