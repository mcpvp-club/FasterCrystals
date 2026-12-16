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

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import xyz.reknown.fastercrystals.FasterCrystals;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConfigCacheTest {

    @Test
    void readersSeePreviousSettingsUntilReloadFinishes() throws Exception {
        FasterCrystals plugin = mock(FasterCrystals.class);
        FileConfiguration initial = new YamlConfiguration();
        initial.set("text", "old");
        FileConfiguration updated = mock(FileConfiguration.class);
        when(plugin.getConfig()).thenReturn(initial, updated);
        ConfigCache cache = new ConfigCache(plugin);
        CountDownLatch readingText = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        when(updated.getBoolean("default-state", true)).thenReturn(false);
        when(updated.getString(eq("state.on"), anyString())).thenReturn("enabled");
        when(updated.getString(eq("state.off"), anyString())).thenReturn("disabled");
        when(updated.getString(eq("text"), anyString())).thenAnswer(invocation -> {
            readingText.countDown();
            assertTrue(resume.await(10, TimeUnit.SECONDS));
            return "new";
        });

        try (var executor = Executors.newSingleThreadExecutor()) {
            var reload = executor.submit(() -> cache.reload(plugin));
            try {
                assertTrue(readingText.await(10, TimeUnit.SECONDS));
                assertTrue(cache.isDefaultState());
                assertEquals(1, cache.getDefaultStateByte());
                assertEquals("<yellow>on</yellow>", cache.getStateOnText());
                assertEquals("old", cache.getToggleText());
            } finally {
                resume.countDown();
            }
            reload.get(10, TimeUnit.SECONDS);
        }
        assertFalse(cache.isDefaultState());
        assertEquals(0, cache.getDefaultStateByte());
        assertEquals("enabled", cache.getStateOnText());
        assertEquals("disabled", cache.getStateOffText());
        assertEquals("new", cache.getToggleText());
    }
}
