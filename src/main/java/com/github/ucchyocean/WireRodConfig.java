/*
 * @author ucchy
 *
 * @license LGPLv3
 *
 * @copyright Copyright ucchy 2014
 */
package com.github.ucchyocean;

import java.nio.file.Files;
import java.nio.file.Paths;
import lombok.Getter;
import lombok.val;

/**
 * WireRodのコンフィグクラス
 *
 * @author ucchy
 */
class WireRodConfig {
    private WireRod plugin;

    @Getter
    private int defaultLevel;

    @Getter
    private int wireRange;

    @Getter
    private double distanceBonusRatio;

    @Getter
    private boolean protectFallDamage;

    @Getter
    private boolean enableCraft;

    // Default values
    private static final int DEFAULT_LEVEL = 4;
    private static final int DEFAULT_RANGE = 30;
    private static final double DEFAULT_RATIO = 1.0;
    private static final boolean DEFAULT_FALL_DAMAGE = true;
    private static final boolean DEFAULT_CRAFTABLE = true;

    WireRodConfig(WireRod parent) {
        this.plugin = parent;
        reloadConfig();
    }

    void reloadConfig() {
        if (!Files.exists(Paths.get(plugin.getDataFolder().getPath()))) {
            plugin.saveDefaultConfig();
        } else {
            plugin.reloadConfig();
        }

        val config = plugin.getConfig();

        defaultLevel = config.getInt("defaultLevel", DEFAULT_LEVEL);

        if (defaultLevel < 1) {
            defaultLevel = 1;
        }

        if (defaultLevel > WireRod.MAX_LEVEL) {
            defaultLevel = WireRod.MAX_LEVEL;
        }

        wireRange = config.getInt("wireRange", DEFAULT_RANGE);
        distanceBonusRatio = config.getDouble("distanceBonusRatio", DEFAULT_RATIO);
        protectFallDamage = config.getBoolean("protectFallDamage", DEFAULT_FALL_DAMAGE);
        enableCraft = config.getBoolean("enableCraft", DEFAULT_CRAFTABLE);
    }
}
