package it.westsmp.common;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Le scritte fluttuanti di WestSMP: ferme, senza riquadro e con l'ombra. */
public final class Ologrammi {

    private Ologrammi() {
    }

    /**
     * Crea una scritta che resta girata verso "dove.getYaw()" (0 = sud, 90 = ovest,
     * 180 = nord, -90 = est). "prepara" serve per le impostazioni di chi la usa.
     */
    public static TextDisplay crea(Location dove, float grandezza, Component testo, Consumer<TextDisplay> prepara) {
        Location posto = dove.clone();
        posto.setPitch(0f);
        return posto.getWorld().spawn(posto, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.FIXED);
            t.setRotation(posto.getYaw(), 0f);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(true);
            t.setLineWidth(2000);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBrightness(new Display.Brightness(15, 15));
            if (grandezza != 1f) {
                Transformation forma = t.getTransformation();
                forma.getScale().set(grandezza, grandezza, grandezza);
                t.setTransformation(forma);
            }
            t.text(testo);
            prepara.accept(t);
        });
    }

    public static TextDisplay crea(Location dove, float grandezza, Component testo) {
        return crea(dove, grandezza, testo, t -> {
        });
    }

    /** Due scritte schiena contro schiena: si leggono da davanti e da dietro. */
    public static List<TextDisplay> fronteRetro(Location dove, float grandezza, Component testo,
                                                Consumer<TextDisplay> prepara) {
        List<TextDisplay> lista = new ArrayList<>();
        lista.add(crea(dove, grandezza, testo, prepara));
        Location dietro = dove.clone();
        dietro.setYaw(dove.getYaw() + 180f);
        lista.add(crea(dietro, grandezza, testo, prepara));
        return lista;
    }
}
