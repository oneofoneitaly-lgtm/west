package it.westsmp.eventi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Domande del quiz in chat: calcoli e parole mescolate. */
record Quiz(String domanda, String risposta) {

    static Quiz calcolo(Random caso) {
        int a = 2 + caso.nextInt(30);
        int b = 2 + caso.nextInt(12);
        int c = 2 + caso.nextInt(12);
        return caso.nextBoolean()
                ? new Quiz("Quanto fa " + a + " + " + b + " x " + c + "?", String.valueOf(a + b * c))
                : new Quiz("Quanto fa " + b + " x " + c + " - " + a + "?", String.valueOf(b * c - a));
    }

    static Quiz parola(String parola, Random caso) {
        List<Character> lettere = new ArrayList<>();
        for (char c : parola.toLowerCase(Locale.ROOT).toCharArray()) {
            lettere.add(c);
        }
        String mescolata = parola.toLowerCase(Locale.ROOT);
        for (int i = 0; i < 20 && mescolata.equalsIgnoreCase(parola); i++) {
            Collections.shuffle(lettere, caso);
            StringBuilder s = new StringBuilder();
            lettere.forEach(s::append);
            mescolata = s.toString();
        }
        return new Quiz("Riordina la parola: " + mescolata, parola);
    }

    boolean giusta(String testo) {
        return testo.trim().equalsIgnoreCase(risposta);
    }
}
