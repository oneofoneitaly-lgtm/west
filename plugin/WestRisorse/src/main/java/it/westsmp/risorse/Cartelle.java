package it.westsmp.risorse;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Nomi e cancellazione dei vecchi mondi risorse: qui la prudenza è tutto. */
final class Cartelle {

    static final String PREFISSO = "westsmp_risorse_";
    /** i mondi dell'evento End */
    static final String END = "westsmp_end_";
    private static final Pattern NOME = Pattern.compile(PREFISSO + "(\\d{1,9})");
    private static final Pattern NOME_END = Pattern.compile(END + "(\\d{1,9})");

    private Cartelle() {
    }

    /** Il numero del mondo risorse, oppure -1 se il nome non è uno dei nostri. */
    static int numero(String nome) {
        Matcher m = NOME.matcher(nome);
        return m.matches() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Il numero di un End dell'evento, oppure -1. */
    static int numeroEnd(String nome) {
        Matcher m = NOME_END.matcher(nome);
        return m.matches() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Si cancella solo un nostro mondo più vecchio di quello in uso. */
    static boolean cancellabile(String nome, int corrente) {
        return cancellabile(PREFISSO, nome, corrente);
    }

    static boolean cancellabile(String prefisso, String nome, int corrente) {
        int n = prefisso.equals(END) ? numeroEnd(nome) : numero(nome);
        return n >= 0 && n < corrente;
    }

    /**
     * Cancella la cartella con tutto il contenuto. I collegamenti non vengono
     * seguiti: si toglie il collegamento, non quello a cui punta.
     */
    static void cancella(Path cartella) throws IOException {
        String nome = cartella.getFileName().toString();
        if (!Files.isDirectory(cartella, LinkOption.NOFOLLOW_LINKS) || numero(nome) < 0 && numeroEnd(nome) < 0) {
            return;
        }
        Files.walkFileTree(cartella, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributi) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException errore) throws IOException {
                if (errore != null) {
                    throw errore;
                }
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
