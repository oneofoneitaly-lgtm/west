package it.westsmp.board;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;

import java.util.UUID;

/** Caricata solo se LuckPerms è installato. */
final class Ranghi {

    private Ranghi() {
    }

    /** Peso del gruppo principale: più è alto, più il giocatore sta in cima alla tab. */
    static int peso(UUID giocatore) {
        LuckPerms api = LuckPermsProvider.get();
        User utente = api.getUserManager().getUser(giocatore);
        if (utente == null) {
            return 0;
        }
        Group gruppo = api.getGroupManager().getGroup(utente.getPrimaryGroup());
        return gruppo == null ? 0 : gruppo.getWeight().orElse(0);
    }

    static String prefisso(UUID giocatore) {
        User utente = LuckPermsProvider.get().getUserManager().getUser(giocatore);
        if (utente == null) {
            return null;
        }
        return utente.getCachedData().getMetaData().getPrefix();
    }
}
