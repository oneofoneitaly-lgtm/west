package it.westsmp.ac;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** La matematica dei controlli, senza niente di Minecraft. */
final class Analisi {

    private Analisi() {
    }

    /** Campioni ogni 5 tick: 4 al secondo. */
    static final int AL_SECONDO = 4;

    /** Chi sta in aria deve scendere. */
    static final class Volo {
        private final double[] quote = new double[2 * AL_SECONDO];
        private int inAria;
        private double terra = Double.NaN;

        void azzera() {
            inAria = 0;
            terra = Double.NaN;
        }

        /**
         * @param saltoExtra blocchi in più concessi (effetto salto)
         * @return null se è tutto normale, "salita" o "sospeso" altrimenti
         */
        String campione(boolean aTerra, double y, double saltoExtra) {
            if (aTerra || Double.isNaN(terra)) {
                terra = y;
                inAria = 0;
                return null;
            }
            quote[inAria % quote.length] = y;
            inAria++;
            // un salto normale arriva a 1,25 blocchi
            if (y - terra > 2.0 + saltoExtra) {
                azzera();
                return "salita";
            }
            if (inAria >= quote.length) {
                // in due secondi chi cade scende di molti blocchi
                double piuVecchia = quote[inAria % quote.length];
                if (piuVecchia - y < 1.0) {
                    azzera();
                    return "sospeso";
                }
            }
            return null;
        }
    }

    /** Distanza orizzontale media degli ultimi due secondi. */
    static final class Velocita {
        private final Deque<Double> passi = new ArrayDeque<>();
        private double somma;

        void azzera() {
            passi.clear();
            somma = 0;
        }

        /** @return blocchi al secondo se oltre il limite, altrimenti 0 */
        double campione(double distanza, double limiteAlSecondo) {
            passi.add(distanza);
            somma += distanza;
            if (passi.size() < 2 * AL_SECONDO) {
                return 0;
            }
            double media = somma / 2.0;
            if (media > limiteAlSecondo) {
                azzera();
                return media;
            }
            somma -= passi.removeFirst();
            return 0;
        }
    }

    /** Quante volte è successo qualcosa nell'ultimo secondo. */
    static final class Frequenza {
        private final Deque<Long> momenti = new ArrayDeque<>();

        int aggiungi(long adesso) {
            momenti.add(adesso);
            while (adesso - momenti.peekFirst() >= 1000) {
                momenti.removeFirst();
            }
            return momenti.size();
        }

        void azzera() {
            momenti.clear();
        }
    }

    /** Bersagli diversi colpiti quasi nello stesso istante. */
    static final class Bersagli {
        private record Colpo(long quando, int bersaglio) {
        }

        private final Deque<Colpo> colpi = new ArrayDeque<>();

        int aggiungi(long adesso, int bersaglio) {
            colpi.add(new Colpo(adesso, bersaglio));
            while (adesso - colpi.peekFirst().quando() > 120) {
                colpi.removeFirst();
            }
            return (int) colpi.stream().mapToInt(Colpo::bersaglio).distinct().count();
        }
    }

    /** Vene di minerali preziosi trovate in un certo tempo. */
    static final class Vene {
        private record Vena(long quando, int x, int y, int z) {
        }

        private final List<Vena> vene = new ArrayList<>();

        /** @return quante vene diverse nella finestra, oppure 0 se il blocco è di una vena già contata */
        int blocco(long adesso, long finestra, int x, int y, int z) {
            vene.removeIf(v -> adesso - v.quando() > finestra);
            for (Vena v : vene) {
                if (Math.abs(v.x() - x) <= 5 && Math.abs(v.y() - y) <= 5 && Math.abs(v.z() - z) <= 5) {
                    return 0;
                }
            }
            vene.add(new Vena(adesso, x, y, z));
            return vene.size();
        }
    }

    /** Punteggio di un controllo: sale con le violazioni e scende col tempo. */
    static final class Punti {
        private double valore;
        private long ultimo;

        double aggiungi(long adesso, double peso, double secondiPerPunto) {
            valore = leggi(adesso, secondiPerPunto) + peso;
            ultimo = adesso;
            return valore;
        }

        double leggi(long adesso, double secondiPerPunto) {
            return Math.max(0, valore - (adesso - ultimo) / (secondiPerPunto * 1000));
        }
    }

    /** Distanza da un punto (gli occhi) al punto più vicino di un riquadro. */
    static double distanza(double x, double y, double z, double minX, double minY, double minZ,
                           double maxX, double maxY, double maxZ) {
        double dx = Math.max(0, Math.max(minX - x, x - maxX));
        double dy = Math.max(0, Math.max(minY - y, y - maxY));
        double dz = Math.max(0, Math.max(minZ - z, z - maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Angolo orizzontale in gradi fra dove si guarda (yaw) e la direzione del bersaglio. */
    static double angolo(float yaw, double dx, double dz) {
        double verso = Math.toDegrees(Math.atan2(-dx, dz));
        double differenza = ((verso - yaw) % 360 + 540) % 360 - 180;
        return Math.abs(differenza);
    }
}
