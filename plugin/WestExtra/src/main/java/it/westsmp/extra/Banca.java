package it.westsmp.extra;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Soldi;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

/** /banca: un conto al sicuro che rende un piccolo interesse al giorno. */
final class Banca {

    private final WestExtra plugin;
    private final Dati dati;

    Banca(WestExtra plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private double saldo(UUID id) {
        return dati.yml().getDouble("conti." + id + ".saldo");
    }

    /** Aggiunge gli interessi dei giorni passati dall'ultima volta. */
    private void interessi(Player p) {
        String base = "conti." + p.getUniqueId() + ".";
        LocalDate oggi = LocalDate.now();
        LocalDate ultimo;
        try {
            ultimo = LocalDate.parse(dati.yml().getString(base + "giorno", oggi.toString()));
        } catch (DateTimeParseException e) {
            ultimo = oggi;
        }
        long giorni = ChronoUnit.DAYS.between(ultimo, oggi);
        if (giorni <= 0) {
            return;
        }
        double prima = saldo(p.getUniqueId());
        double dopo = Interesse.maturato(prima, giorni,
                plugin.getConfig().getDouble("banca.interesse-percento", 1),
                plugin.getConfig().getDouble("banca.interesse-fino-a", 100000),
                plugin.getConfig().getInt("banca.giorni-massimi", 7));
        dati.yml().set(base + "saldo", dopo);
        dati.yml().set(base + "giorno", oggi.toString());
        if (dati.salva() && dopo > prima) {
            plugin.invia(p, "banca-interessi", WestExtra.val("cifra", Cifre.soldi(dopo - prima)));
        }
    }

    /** Scrive il nuovo saldo; se il file non si salva rimette quello di prima. */
    private boolean segna(UUID id, double nuovo) {
        String base = "conti." + id + ".";
        double prima = saldo(id);
        dati.yml().set(base + "saldo", Math.round(nuovo * 100) / 100.0);
        if (!dati.yml().contains(base + "giorno")) {
            dati.yml().set(base + "giorno", LocalDate.now().toString());
        }
        if (dati.salva()) {
            return true;
        }
        dati.yml().set(base + "saldo", prima);
        return false;
    }

    void comando(Player p, String[] args) {
        if (p.hasMetadata("westsmp_arena")) {
            plugin.invia(p, "non-qui");
            return;
        }
        if (!Soldi.disponibile()) {
            plugin.invia(p, "senza-economia");
            return;
        }
        interessi(p);
        String azione = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "saldo";
        double conto = saldo(p.getUniqueId());
        if (azione.equals("saldo")) {
            plugin.invia(p, "banca-saldo", WestExtra.val("cifra", Cifre.soldi(conto)),
                    WestExtra.val("percento", new java.text.DecimalFormat("0.##")
                            .format(plugin.getConfig().getDouble("banca.interesse-percento", 1))),
                    WestExtra.val("tetto", Cifre.soldi(
                            plugin.getConfig().getDouble("banca.interesse-fino-a", 100000))));
            return;
        }
        boolean deposita = azione.equals("deposita");
        if (args.length != 2 || !deposita && !azione.equals("preleva")) {
            plugin.invia(p, "banca-uso");
            return;
        }
        double tutto = deposita ? Math.floor(Soldi.saldo(p) * 100) / 100.0 : conto;
        double cifra = args[1].equalsIgnoreCase("tutto") ? tutto : Cifre.leggi(args[1]);
        if (deposita && args[1].equalsIgnoreCase("tutto")) {
            // "tutto" si ferma a quanto ci sta ancora nel conto
            double spazio = plugin.getConfig().getDouble("banca.saldo-massimo", 10_000_000) - conto;
            if (spazio <= 0) {
                plugin.invia(p, "banca-piena");
                return;
            }
            cifra = Math.min(cifra, spazio);
        }
        if (cifra <= 0) {
            plugin.invia(p, "cifra-non-valida");
        } else if (deposita) {
            deposita(p, conto, cifra);
        } else {
            preleva(p, conto, cifra);
        }
    }

    private void deposita(Player p, double conto, double cifra) {
        if (conto + cifra > plugin.getConfig().getDouble("banca.saldo-massimo", 10_000_000)) {
            plugin.invia(p, "banca-piena");
        } else if (!Soldi.togli(p, cifra)) {
            plugin.invia(p, "soldi-insufficienti");
        } else if (!segna(p.getUniqueId(), conto + cifra)) {
            Soldi.aggiungi(p, cifra);
            plugin.invia(p, "errore-salvataggio");
        } else {
            plugin.invia(p, "banca-depositato", WestExtra.val("cifra", Cifre.soldi(cifra)),
                    WestExtra.val("saldo", Cifre.soldi(saldo(p.getUniqueId()))));
        }
    }

    private void preleva(Player p, double conto, double cifra) {
        if (cifra > conto) {
            plugin.invia(p, "banca-insufficiente", WestExtra.val("cifra", Cifre.soldi(conto)));
        } else if (!segna(p.getUniqueId(), conto - cifra)) {
            plugin.invia(p, "errore-salvataggio");
        } else if (!Soldi.aggiungi(p, cifra)) {
            segna(p.getUniqueId(), conto);
            plugin.invia(p, "senza-economia");
        } else {
            plugin.invia(p, "banca-prelevato", WestExtra.val("cifra", Cifre.soldi(cifra)),
                    WestExtra.val("saldo", Cifre.soldi(saldo(p.getUniqueId()))));
        }
    }
}
