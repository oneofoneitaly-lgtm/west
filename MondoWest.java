package it.westsmp.lobby;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Il mondo di gioco: terreno, grotte, strutture e animali di Minecraft,
 * con i biomi scelti da {@link Biomi}. Si attiva in bukkit.yml.
 */
final class MondoWest extends ChunkGenerator {

    private final Fornitore fornitore = new Fornitore();

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo mondo) {
        // solo la superficie: Nether ed End restano normali
        return fornitore;
    }

    BiomeProvider biomi() {
        return fornitore;
    }

    @Override
    public boolean shouldGenerateNoise() {
        return true;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return true;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return true;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return true;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return true;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return true;
    }

    /** Chiamato da più thread insieme durante la generazione. */
    private static final class Fornitore extends BiomeProvider {

        private static final Map<String, Biome> PER_NOME = new HashMap<>();
        private static final Map<Biome, String> NOMI = new HashMap<>();

        private final Map<UUID, BiomeProvider> originali = new ConcurrentHashMap<>();

        private static void aggiungi(String nome, Biome bioma) {
            PER_NOME.put(nome, bioma);
            NOMI.put(bioma, nome);
        }

        static {
            aggiungi("badlands", Biome.BADLANDS);
            aggiungi("bamboo_jungle", Biome.BAMBOO_JUNGLE);
            aggiungi("beach", Biome.BEACH);
            aggiungi("birch_forest", Biome.BIRCH_FOREST);
            aggiungi("cherry_grove", Biome.CHERRY_GROVE);
            aggiungi("cold_ocean", Biome.COLD_OCEAN);
            aggiungi("dark_forest", Biome.DARK_FOREST);
            aggiungi("deep_cold_ocean", Biome.DEEP_COLD_OCEAN);
            aggiungi("deep_dark", Biome.DEEP_DARK);
            aggiungi("deep_frozen_ocean", Biome.DEEP_FROZEN_OCEAN);
            aggiungi("deep_lukewarm_ocean", Biome.DEEP_LUKEWARM_OCEAN);
            aggiungi("deep_ocean", Biome.DEEP_OCEAN);
            aggiungi("desert", Biome.DESERT);
            aggiungi("dripstone_caves", Biome.DRIPSTONE_CAVES);
            aggiungi("eroded_badlands", Biome.ERODED_BADLANDS);
            aggiungi("flower_forest", Biome.FLOWER_FOREST);
            aggiungi("forest", Biome.FOREST);
            aggiungi("frozen_ocean", Biome.FROZEN_OCEAN);
            aggiungi("frozen_peaks", Biome.FROZEN_PEAKS);
            aggiungi("frozen_river", Biome.FROZEN_RIVER);
            aggiungi("grove", Biome.GROVE);
            aggiungi("ice_spikes", Biome.ICE_SPIKES);
            aggiungi("jagged_peaks", Biome.JAGGED_PEAKS);
            aggiungi("jungle", Biome.JUNGLE);
            aggiungi("lukewarm_ocean", Biome.LUKEWARM_OCEAN);
            aggiungi("lush_caves", Biome.LUSH_CAVES);
            aggiungi("mangrove_swamp", Biome.MANGROVE_SWAMP);
            aggiungi("meadow", Biome.MEADOW);
            aggiungi("mushroom_fields", Biome.MUSHROOM_FIELDS);
            aggiungi("ocean", Biome.OCEAN);
            aggiungi("old_growth_birch_forest", Biome.OLD_GROWTH_BIRCH_FOREST);
            aggiungi("old_growth_pine_taiga", Biome.OLD_GROWTH_PINE_TAIGA);
            aggiungi("old_growth_spruce_taiga", Biome.OLD_GROWTH_SPRUCE_TAIGA);
            aggiungi("pale_garden", Biome.PALE_GARDEN);
            aggiungi("plains", Biome.PLAINS);
            aggiungi("river", Biome.RIVER);
            aggiungi("savanna", Biome.SAVANNA);
            aggiungi("savanna_plateau", Biome.SAVANNA_PLATEAU);
            aggiungi("snowy_beach", Biome.SNOWY_BEACH);
            aggiungi("snowy_plains", Biome.SNOWY_PLAINS);
            aggiungi("snowy_slopes", Biome.SNOWY_SLOPES);
            aggiungi("snowy_taiga", Biome.SNOWY_TAIGA);
            aggiungi("sparse_jungle", Biome.SPARSE_JUNGLE);
            aggiungi("stony_peaks", Biome.STONY_PEAKS);
            aggiungi("stony_shore", Biome.STONY_SHORE);
            aggiungi("sunflower_plains", Biome.SUNFLOWER_PLAINS);
            aggiungi("swamp", Biome.SWAMP);
            aggiungi("taiga", Biome.TAIGA);
            aggiungi("warm_ocean", Biome.WARM_OCEAN);
            aggiungi("windswept_forest", Biome.WINDSWEPT_FOREST);
            aggiungi("windswept_gravelly_hills", Biome.WINDSWEPT_GRAVELLY_HILLS);
            aggiungi("windswept_hills", Biome.WINDSWEPT_HILLS);
            aggiungi("windswept_savanna", Biome.WINDSWEPT_SAVANNA);
            aggiungi("wooded_badlands", Biome.WOODED_BADLANDS);
        }

        @Override
        public Biome getBiome(WorldInfo mondo, int x, int y, int z) {
            // creare il fornitore originale è costoso: se ne tiene uno per mondo
            Biome originale = originali.computeIfAbsent(mondo.getUID(), id -> mondo.vanillaBiomeProvider())
                    .getBiome(mondo, x, y, z);
            String nome = NOMI.get(originale);
            if (nome == null) {
                return Biome.SAVANNA; // bioma sconosciuto (versione più nuova)
            }
            return PER_NOME.get(Biomi.converti(nome, mondo.getSeed(), x, z));
        }

        @Override
        public List<Biome> getBiomes(WorldInfo mondo) {
            return new ArrayList<>(NOMI.keySet());
        }
    }
}
