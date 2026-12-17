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

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OccupiedPlacementTest {

    @Test
    void occupiedSpaceStopsPlacementWithoutCopyingTheQueryResult() {
        FasterCrystals plugin = mock(FasterCrystals.class);
        doCallRealMethod().when(plugin).spawnCrystal(any(), any(), any());
        World world = mock(World.class);
        Location location = new Location(world, 0.5, 65, 0.5);
        Block block = mock(Block.class);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(block.getType()).thenReturn(Material.AIR);

        Collection<Entity> nearby = spy(new LinkedList<>(List.of(mock(Entity.class))));
        when(world.getNearbyEntities(any(Location.class), eq(0.5), eq(1.0), eq(0.5), any()))
                .thenReturn(nearby);
        ItemStack item = mock(ItemStack.class);
        plugin.spawnCrystal(location, mock(Player.class), item);

        verify(nearby).isEmpty();
        verify(nearby, never()).toArray();
        verifyNoInteractions(item);
    }
}
