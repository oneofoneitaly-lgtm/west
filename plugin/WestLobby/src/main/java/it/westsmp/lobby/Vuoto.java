package it.westsmp.lobby;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/** Il mondo della lobby: solo cielo. Il tempo sereno lo tiene WestLobby. */
final class Vuoto extends ChunkGenerator {

    static final int QUOTA = 100;

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo mondo) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.PLAINS;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.PLAINS);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World mondo, Random caso) {
        return new Location(mondo, Regno.ARRIVO[0], QUOTA + Regno.ARRIVO[1], Regno.ARRIVO[2]);
    }
}
