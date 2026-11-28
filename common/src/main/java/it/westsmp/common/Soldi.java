package it.westsmp.common;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

/** Economia tramite Vault (EssentialsX), senza dipendere dalle sue librerie. */
public final class Soldi {

    private record Banca(Class<?> tipo, Object servizio) {
    }

    private Soldi() {
    }

    private static Banca banca() {
        for (Class<?> tipo : Bukkit.getServicesManager().getKnownServices()) {
            if (!tipo.getName().equals("net.milkbowl.vault.economy.Economy")) {
                continue;
            }
            RegisteredServiceProvider<?> registrazione = Bukkit.getServicesManager().getRegistration(tipo);
            if (registrazione != null) {
                return new Banca(tipo, registrazione.getProvider());
            }
        }
        return null;
    }

    public static boolean disponibile() {
        return banca() != null;
    }

    /** Saldo del giocatore, oppure 0 se l'economia non c'è. */
    public static double saldo(OfflinePlayer giocatore) {
        Banca b = banca();
        if (b == null) {
            return 0;
        }
        try {
            Method metodo = b.tipo().getMethod("getBalance", OfflinePlayer.class);
            return (Double) metodo.invoke(b.servizio(), giocatore);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** Toglie i soldi solo se ce ne sono abbastanza. */
    public static boolean togli(OfflinePlayer giocatore, double cifra) {
        if (!valida(cifra) || saldo(giocatore) < cifra) {
            return false;
        }
        return operazione("withdrawPlayer", giocatore, cifra);
    }

    public static boolean aggiungi(OfflinePlayer giocatore, double cifra) {
        return valida(cifra) && operazione("depositPlayer", giocatore, cifra);
    }

    private static boolean valida(double cifra) {
        return cifra > 0 && !Double.isInfinite(cifra) && !Double.isNaN(cifra);
    }

    private static boolean operazione(String nome, OfflinePlayer giocatore, double cifra) {
        Banca b = banca();
        if (b == null) {
            return false;
        }
        try {
            Method metodo = b.tipo().getMethod(nome, OfflinePlayer.class, double.class);
            Object risposta = metodo.invoke(b.servizio(), giocatore, cifra);
            return (Boolean) risposta.getClass().getMethod("transactionSuccess").invoke(risposta);
        } catch (ReflectiveOperationException e) {
            Bukkit.getLogger().warning("Economia: operazione non riuscita: " + e);
            return false;
        }
    }
}
