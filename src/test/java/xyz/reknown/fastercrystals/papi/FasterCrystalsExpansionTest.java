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

package xyz.reknown.fastercrystals.papi;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import xyz.reknown.fastercrystals.FasterCrystals;
import xyz.reknown.fastercrystals.api.FasterCrystalsAPI;
import xyz.reknown.fastercrystals.repository.UserRepository;
import xyz.reknown.fastercrystals.util.ConfigCache;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class FasterCrystalsExpansionTest {
    @AfterEach
    void shutdownApi() {
        FasterCrystalsAPI.shutdown();
    }

    @Test
    void untrackedSavedOnOverridesDisabledDefault() {
        var fixture = new Fixture(false);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            var expansion = new FasterCrystalsExpansion();
            when(fixture.data.getOrDefault(any(), any(), eq((byte) 0))).thenReturn((byte) 1);
            assertEquals("On", expansion.onPlaceholderRequest(fixture.player, "toggle"));
        }
    }

    @Test
    void untrackedSavedOffOverridesEnabledDefaultAfterReload() {
        var fixture = new Fixture(false);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            var expansion = new FasterCrystalsExpansion();
            fixture.setDefault(true);
            when(fixture.data.getOrDefault(any(), any(), eq((byte) 1))).thenReturn((byte) 0);
            assertEquals("Off", expansion.onPlaceholderRequest(fixture.player, "toggle"));
        }
    }

    @Test
    void untrackedPlayerUsesDisabledDefault() {
        var fixture = new Fixture(false);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            var expansion = new FasterCrystalsExpansion();
            assertEquals("Off", expansion.onPlaceholderRequest(fixture.player, "toggle"));
        }
    }

    @Test
    void untrackedPlayerFollowsReloadedDefault() {
        var fixture = new Fixture(true);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            var expansion = new FasterCrystalsExpansion();
            assertEquals("On", expansion.onPlaceholderRequest(fixture.player, "toggle"));
            fixture.setDefault(false);
            assertEquals("Off", expansion.onPlaceholderRequest(fixture.player, "toggle"));
        }
    }

    @Test
    void trackedPlayerChoiceTakesPrecedenceOverDefault() {
        var fixture = new Fixture(false);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            fixture.users.add(fixture.player);
            var expansion = new FasterCrystalsExpansion();
            when(fixture.data.getOrDefault(any(), any(), eq((byte) 0))).thenReturn((byte) 1);
            assertEquals("On", expansion.onPlaceholderRequest(fixture.player, "ToGgLe"));
            fixture.setDefault(true);
            when(fixture.data.getOrDefault(any(), any(), eq((byte) 1))).thenReturn((byte) 0);
            assertEquals("Off", expansion.onPlaceholderRequest(fixture.player, "toggle"));
        }
    }

    @Test
    void otherRequestsRemainUnresolved() {
        var fixture = new Fixture(false);
        try (var plugin = mockStatic(FasterCrystals.class)) {
            plugin.when(FasterCrystals::getInstance).thenReturn(fixture.plugin);
            var expansion = new FasterCrystalsExpansion();
            assertNull(expansion.onPlaceholderRequest(null, "toggle"));
            assertNull(expansion.onPlaceholderRequest(fixture.player, "unknown"));
        }
    }

    private static class Fixture {
        final FasterCrystals plugin = mock(FasterCrystals.class);
        final Player player = mock(Player.class);
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        final UserRepository users = new UserRepository();
        final YamlConfiguration settings = new YamlConfiguration();
        final ConfigCache cache;

        Fixture(boolean defaultState) {
            when(plugin.getName()).thenReturn("FasterCrystals");
            when(plugin.getConfig()).thenReturn(settings);
            settings.set("default-state", defaultState);
            cache = new ConfigCache(plugin);
            when(plugin.getConfigCache()).thenReturn(cache);
            when(plugin.getUserRepository()).thenReturn(users);
            when(player.getUniqueId()).thenReturn(UUID.fromString("00000000-0000-4000-8000-000000000022"));
            when(player.getPersistentDataContainer()).thenReturn(data);
            when(data.getOrDefault(any(), any(), anyByte())).thenAnswer(call -> call.<Byte>getArgument(2));
            FasterCrystalsAPI.init(plugin);
        }

        void setDefault(boolean state) {
            settings.set("default-state", state);
            cache.reload(plugin);
        }
    }
}
