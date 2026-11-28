package it.westsmp.board;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

/** Legge il saldo tramite Vault, senza dipendere dalle sue librerie. */
final class Soldi {

    private Soldi() {
    }

    static String saldo(OfflinePlayer giocatore) {
        try {
            for (Class<?> servizio : Bukkit.getServicesManager().getKnownServices()) {
                if (!servizio.getName().equals("net.milkbowl.vault.economy.Economy")) {
                    continue;
                }
                RegisteredServiceProvider<?> registrazione = Bukkit.getServicesManager().getRegistration(servizio);
                if (registrazione == null) {
                    return null;
                }
                Method metodo = servizio.getMethod("getBalance", OfflinePlayer.class);
                double valore = (Double) metodo.invoke(registrazione.getProvider(), giocatore);
                return Formato.soldi(valore);
            }
        } catch (ReflectiveOperationException e) {
            return null;
        }
        return null;
    }
}
