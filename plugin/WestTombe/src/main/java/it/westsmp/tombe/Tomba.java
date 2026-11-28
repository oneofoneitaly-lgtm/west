package it.westsmp.tombe;

import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

record Tomba(UUID id, UUID proprietario, String nome, String mondo, double x, double y, double z,
             long creata, int esperienza, List<ItemStack> oggetti) {
}
