package it.westsmp.hub;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/** Il mondo della lobby d'ingresso: solo cielo. */
final class Cielo extends ChunkGenerator {

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo mondo) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.CHERRY_GROVE;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.CHERRY_GROVE);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World mondo, Random caso) {
        return new Location(mondo, Piazza.ARRIVO[0], WestHub.QUOTA + Piazza.ARRIVO[1], Piazza.ARRIVO[2]);
    }
}
