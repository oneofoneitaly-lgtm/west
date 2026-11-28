package it.westsmp.npc;

import org.bukkit.entity.Villager;

import java.util.Locale;

/** Il vestito del personaggio, scelto dal config. */
final class Mestiere {

    private Mestiere() {
    }

    static Villager.Profession leggi(String nome) {
        return switch (nome == null ? "" : nome.toUpperCase(Locale.ROOT)) {
            case "ARMORER" -> Villager.Profession.ARMORER;
            case "BUTCHER" -> Villager.Profession.BUTCHER;
            case "CARTOGRAPHER" -> Villager.Profession.CARTOGRAPHER;
            case "CLERIC" -> Villager.Profession.CLERIC;
            case "FARMER" -> Villager.Profession.FARMER;
            case "FISHERMAN" -> Villager.Profession.FISHERMAN;
            case "FLETCHER" -> Villager.Profession.FLETCHER;
            case "LEATHERWORKER" -> Villager.Profession.LEATHERWORKER;
            case "LIBRARIAN" -> Villager.Profession.LIBRARIAN;
            case "MASON" -> Villager.Profession.MASON;
            case "NITWIT" -> Villager.Profession.NITWIT;
            case "SHEPHERD" -> Villager.Profession.SHEPHERD;
            case "TOOLSMITH" -> Villager.Profession.TOOLSMITH;
            case "WEAPONSMITH" -> Villager.Profession.WEAPONSMITH;
            default -> Villager.Profession.NONE;
        };
    }
}
