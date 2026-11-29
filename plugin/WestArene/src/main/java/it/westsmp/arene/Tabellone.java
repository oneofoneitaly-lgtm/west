package it.westsmp.arene;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Il tabellone a eliminazione diretta: chi perde esce, resta un campione. */
final class Tabellone<T> {

    record Coppia<T>(T uno, T due) {
    }

    private final Deque<Coppia<T>> daGiocare = new ArrayDeque<>();
    private final List<Coppia<T>> inCorso = new ArrayList<>();
    private List<T> avanti = new ArrayList<>();
    private int turno;
    private int iscritti;

    /** @param giocatori già mescolati */
    Tabellone(List<T> giocatori) {
        avanti = new ArrayList<>(giocatori);
        prepara();
    }

    private void prepara() {
        List<T> lista = avanti;
        avanti = new ArrayList<>();
        turno++;
        iscritti = lista.size();
        int i = 0;
        // chi è in più passa il turno e al prossimo gioca per primo
        if (lista.size() % 2 == 1) {
            avanti.add(lista.get(0));
            i = 1;
        }
        for (; i + 1 < lista.size(); i += 2) {
            daGiocare.add(new Coppia<>(lista.get(i), lista.get(i + 1)));
        }
    }

    /** La prossima sfida da cominciare, oppure null se ora non ce ne sono. */
    Coppia<T> prendi() {
        Coppia<T> c = daGiocare.poll();
        if (c != null) {
            inCorso.add(c);
        }
        return c;
    }

    /** La sfida non si può ancora cominciare: torna in coda. */
    void rimanda(Coppia<T> c) {
        if (inCorso.remove(c)) {
            daGiocare.add(c);
        }
    }

    /** @param vincitore chi passa, oppure null se escono entrambi */
    void finita(Coppia<T> c, T vincitore) {
        if (!inCorso.remove(c)) {
            return;
        }
        if (vincitore != null) {
            avanti.add(vincitore);
        }
    }

    /** Finite le sfide di un turno prepara il successivo. @return true se è iniziato un turno nuovo */
    boolean avanza() {
        if (!daGiocare.isEmpty() || !inCorso.isEmpty() || avanti.size() < 2) {
            return false;
        }
        prepara();
        return true;
    }

    boolean finito() {
        return daGiocare.isEmpty() && inCorso.isEmpty() && avanti.size() < 2;
    }

    /** Il vincitore a torneo finito, oppure null. */
    T campione() {
        return finito() && avanti.size() == 1 ? avanti.get(0) : null;
    }

    int turno() {
        return turno;
    }

    /** Quanti giocavano all'inizio del turno: 2 = finale. */
    int inGara() {
        return iscritti;
    }

    int quanteInCoda() {
        return daGiocare.size();
    }
}
