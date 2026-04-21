package org.oredredging.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;

/**
 * 附魔需要修改物品的属性修饰符
 */
public interface IAttributeModifierEnchantment {
    /**
     * 为指定槽位的物品添加属性修饰符
     * @param stack 物品堆
     * @param slot 装备槽位
     */
    void addAttributeModifiers(ItemStack stack, EquipmentSlot slot, ItemAttributeModifierEvent event);
}