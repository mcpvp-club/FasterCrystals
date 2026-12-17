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

package xyz.reknown.fastercrystals;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import xyz.reknown.fastercrystals.event.FastCrystalPlaceEvent;

import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CrystalSpawnTest {

    @Test
    void rejectedSpawnDoesNotConsumeItem() {
        place(GameMode.SURVIVAL, false, false);
    }

    @Test
    void successfulSpawnConsumesOneItem() {
        place(GameMode.SURVIVAL, false, true);
    }

    @Test
    void creativePlacementKeepsItem() {
        place(GameMode.CREATIVE, false, true);
    }

    @Test
    void cancelledPlacementDoesNotAttemptSpawn() {
        place(GameMode.SURVIVAL, true, false);
    }

    private void place(GameMode mode, boolean cancelPlacement, boolean validSpawn) {
        FasterCrystals plugin = mock(FasterCrystals.class);
        doCallRealMethod().when(plugin).spawnCrystal(any(), any(), any());
        World world = mock(World.class);
        Location location = new Location(world, 0.5, 65, 0.5);
        Block block = mock(Block.class);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(block.getType()).thenReturn(Material.AIR);

        Player player = mock(Player.class);
        when(player.getGameMode()).thenReturn(mode);
        ItemStack item = mock(ItemStack.class);
        when(item.getAmount()).thenReturn(3);
        EnderCrystal crystal = mock(EnderCrystal.class);
        when(crystal.isValid()).thenReturn(validSpawn);
        when(world.spawn(eq(location), eq(EnderCrystal.class), anyConsumer())).thenReturn(crystal);

        PluginManager manager = mock(PluginManager.class);
        doAnswer(invocation -> {
            FastCrystalPlaceEvent event = invocation.getArgument(0);
            event.setCancelled(cancelPlacement);
            return null;
        }).when(manager).callEvent(any(FastCrystalPlaceEvent.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            plugin.spawnCrystal(location, player, item);
        }

        verify(manager).callEvent(any(FastCrystalPlaceEvent.class));
        verify(world, times(cancelPlacement ? 0 : 1)).spawn(eq(location), eq(EnderCrystal.class), anyConsumer());
        if (validSpawn && mode == GameMode.SURVIVAL) {
            verify(item).setAmount(2);
        } else {
            verify(item, never()).setAmount(anyInt());
        }
    }

    private static Consumer<EnderCrystal> anyConsumer() {
        return any();
    }
}
