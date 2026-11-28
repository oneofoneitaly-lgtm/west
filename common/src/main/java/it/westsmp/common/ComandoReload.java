package it.westsmp.common;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.List;

/** /westqualcosa reload */
public final class ComandoReload implements TabExecutor {

    private final WestPlugin plugin;

    public ComandoReload(WestPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            plugin.ricaricaTutto();
            sender.sendMessage(plugin.testo("<prefisso><green>Configurazione ricaricata!"));
            return true;
        }
        sender.sendMessage(plugin.testo("<prefisso><gray>Usa: <white>/" + label + " reload"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? List.of("reload") : List.of();
    }
}
