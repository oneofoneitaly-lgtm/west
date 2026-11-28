package it.westsmp.lobby;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/** Il mondo della lobby: solo cielo. Il bioma è arido, quindi non piove. */
final class Vuoto extends ChunkGenerator {

    static final int QUOTA = 100;

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo mondo) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.BADLANDS;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.BADLANDS);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World mondo, Random caso) {
        return new Location(mondo, Isola.ARRIVO[0], QUOTA + Isola.ARRIVO[1], Isola.ARRIVO[2]);
    }
}
