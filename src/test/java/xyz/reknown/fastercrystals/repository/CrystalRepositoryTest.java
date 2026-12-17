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

package xyz.reknown.fastercrystals.repository;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import io.github.retrooper.packetevents.util.folia.FoliaScheduler;
import io.github.retrooper.packetevents.util.folia.GlobalRegionScheduler;
import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import xyz.reknown.fastercrystals.FasterCrystals;
import xyz.reknown.fastercrystals.listener.bukkit.CrystalStateListener;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CrystalRepositoryTest {
    private final CrystalRepository repository = new CrystalRepository();

    @Test
    void delayedRemovalOnlyExpiresTheOriginalRegistration() {
        EnderCrystal crystal = crystal(42, world());
        repository.add(crystal);
        Runnable expire = scheduleRemoval(crystal);
        assertSame(crystal, repository.get(42));
        repository.add(crystal);
        expire.run();
        assertSame(crystal, repository.get(42));

        scheduleRemoval(crystal).run();
        assertFalse(repository.contains(42));
    }

    @Test
    void delayedRemovalDoesNotDiscardReplacementAfterWorldUnload() {
        World original = world();
        EnderCrystal crystal = crystal(42, original);
        repository.add(crystal);
        Runnable expire = scheduleRemoval(crystal);
        repository.unloadWorldCrystals(original);
        assertEquals(0, repository.size());

        EnderCrystal replacement = crystal(42, world());
        repository.add(replacement);
        expire.run();
        assertSame(replacement, repository.get(42));
    }

    @Test
    void unloadingOneWorldDoesNotReadEntitiesInOtherRegions() {
        World first = world();
        EnderCrystal other = crystal(2, world());
        repository.add(crystal(1, first));
        repository.add(other);
        clearInvocations(other);
        repository.unloadWorldCrystals(first);
        assertEquals(1, repository.size());
        assertSame(other, repository.get(2));
        verifyNoInteractions(other);
    }

    private Runnable scheduleRemoval(EnderCrystal crystal) {
        FasterCrystals plugin = mock(FasterCrystals.class);
        when(plugin.getCrystalRepository()).thenReturn(repository);
        GlobalRegionScheduler scheduler = mock(GlobalRegionScheduler.class);
        AtomicReference<Consumer<Object>> callback = new AtomicReference<>();
        doAnswer(invocation -> {
            callback.set(invocation.getArgument(1));
            return null;
        }).when(scheduler).runDelayed(eq(plugin), any(), eq(40L));
        try (MockedStatic<FasterCrystals> plugins = mockStatic(FasterCrystals.class);
             MockedStatic<FoliaScheduler> schedulers = mockStatic(FoliaScheduler.class)) {
            plugins.when(FasterCrystals::getInstance).thenReturn(plugin);
            schedulers.when(FoliaScheduler::getGlobalRegionScheduler).thenReturn(scheduler);
            new CrystalStateListener().onEntityRemoveFromWorld(new EntityRemoveFromWorldEvent(crystal, crystal.getWorld()));
        }
        assertNotNull(callback.get());
        return () -> callback.get().accept(null);
    }

    private static World world() {
        World world = mock(World.class);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        return world;
    }

    private static EnderCrystal crystal(int id, World world) {
        EnderCrystal crystal = mock(EnderCrystal.class);
        when(crystal.getEntityId()).thenReturn(id);
        when(crystal.getWorld()).thenReturn(world);
        when(crystal.getType()).thenReturn(EntityType.END_CRYSTAL);
        return crystal;
    }
}
