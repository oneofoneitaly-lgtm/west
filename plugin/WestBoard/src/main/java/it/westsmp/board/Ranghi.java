package it.westsmp.board;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;

import java.util.UUID;

/** Caricata solo se LuckPerms è installato. */
final class Ranghi {

    private Ranghi() {
    }

    static String prefisso(UUID giocatore) {
        User utente = LuckPermsProvider.get().getUserManager().getUser(giocatore);
        if (utente == null) {
            return null;
        }
        return utente.getCachedData().getMetaData().getPrefix();
    }
}
