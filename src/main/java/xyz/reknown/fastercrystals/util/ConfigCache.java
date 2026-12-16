/*
 * Copyright (C) 2023-2026 Jyguy
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package xyz.reknown.fastercrystals.util;

import lombok.Getter;
import org.bukkit.configuration.file.FileConfiguration;
import xyz.reknown.fastercrystals.FasterCrystals;

/**
 * Caches frequently accessed configuration values to avoid repeated
 * {@link FileConfiguration#getBoolean(String)} and {@link FileConfiguration#getString(String)}
 * lookups on every packet event.
 * <p>
 * Call {@link #reload(FasterCrystals)} after {@link FasterCrystals#reloadConfig()} to refresh cached values.
 */
public class ConfigCache {

    @Getter
    private volatile Snapshot snapshot;

    public ConfigCache(FasterCrystals plugin) {
        reload(plugin);
    }

    public void reload(FasterCrystals plugin) {
        FileConfiguration config = plugin.getConfig();
        snapshot = new Snapshot(
                config.getBoolean("default-state", true),
                config.getString("state.on", "<yellow>on</yellow>"),
                config.getString("state.off", "<yellow>off</yellow>"),
                config.getString("text", "<gold>Turned</gold> <state> <gold>your FasterCrystals setting.</gold>")
        );
    }

    public boolean isDefaultState() {
        return snapshot.defaultState();
    }

    public byte getDefaultStateByte() {
        return (byte) (isDefaultState() ? 1 : 0);
    }

    public String getStateOnText() {
        return snapshot.stateOnText();
    }

    public String getStateOffText() {
        return snapshot.stateOffText();
    }

    public String getToggleText() {
        return snapshot.toggleText();
    }

    /** Read once when several values must come from the same reload. */
    public record Snapshot(boolean defaultState, String stateOnText, String stateOffText, String toggleText) {
    }
}
