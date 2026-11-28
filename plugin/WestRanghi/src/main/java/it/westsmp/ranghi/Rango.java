package it.westsmp.ranghi;

import java.util.ArrayList;
import java.util.List;

record Rango(String gruppo, int peso, String simbolo, List<String> eredita, List<String> permessi) {

    /** Comandi LuckPerms che creano tutti i ranghi (prima i gruppi, poi il resto). */
    static List<String> comandi(List<Rango> ranghi) {
        List<String> comandi = new ArrayList<>();
        for (Rango r : ranghi) {
            if (!r.gruppo().equals("default")) {
                comandi.add("lp creategroup " + r.gruppo());
            }
        }
        for (Rango r : ranghi) {
            String base = "lp group " + r.gruppo() + " ";
            comandi.add(base + "setweight " + r.peso());
            comandi.add(base + "meta setprefix " + r.peso() + " \"&f" + r.simbolo() + " &f\"");
            for (String genitore : r.eredita()) {
                comandi.add(base + "parent add " + genitore);
            }
            for (String permesso : r.permessi()) {
                // un "-" davanti nega il permesso (serve a chi ha "*")
                boolean nega = permesso.startsWith("-");
                comandi.add(base + "permission set " + (nega ? permesso.substring(1) : permesso) + " " + !nega);
            }
        }
        return comandi;
    }
}
