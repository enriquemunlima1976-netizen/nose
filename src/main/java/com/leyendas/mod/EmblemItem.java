package com.leyendas.mod;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Clic derecho: transformarse. Agachado + clic derecho: volver a la normalidad. */
public class EmblemItem extends Item {
    private final Hero hero;

    public EmblemItem(Hero hero) {
        super(new Item.Properties().stacksTo(1));
        this.hero = hero;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Hero next = sp.isShiftKeyDown() ? Hero.NINGUNO : hero;
            Powers.clear(sp);
            HeroData.setHero(sp, next);
            sp.displayClientMessage(Component.translatable("msg.leyendas.ahora." + next.id), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.leyendas." + hero.id).withStyle(ChatFormatting.GRAY));
    }
}
