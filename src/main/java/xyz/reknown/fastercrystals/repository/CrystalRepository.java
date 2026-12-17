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

import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CrystalRepository {
    private final Map<Integer, Registration> crystalIds = new ConcurrentHashMap<>();

    public void add(@NotNull EnderCrystal crystal) {
        crystalIds.put(crystal.getEntityId(), new Registration(crystal));
    }

    public @Nullable EnderCrystal get(int id) {
        Registration registration = crystalIds.get(id);
        return registration == null ? null : registration.crystal;
    }

    /** Only expire the registration that was current when the crystal left the world. */
    public @Nullable Runnable prepareRemoval(@NotNull EnderCrystal crystal) {
        int id = crystal.getEntityId();
        Registration registration = crystalIds.get(id);
        if (registration == null || registration.crystal != crystal) return null;
        return () -> crystalIds.remove(id, registration);
    }

    public void remove(int id) {
        crystalIds.remove(id);
    }

    public boolean contains(int id) {
        return crystalIds.containsKey(id);
    }

    public int size() {
        return crystalIds.size();
    }

    /**
     * Untracks all crystals belonging to the specified world.
     *
     * @param world the world whose crystals should be untracked
     */
    public void unloadWorldCrystals(@NotNull World world) {
        UUID worldUid = world.getUID();
        crystalIds.values().removeIf(registration -> registration.worldUid.equals(worldUid));
    }

    public void clear() {
        crystalIds.clear();
    }

    // Identity matters here: even the same crystal can be added again during the grace period.
    private static final class Registration {
        private final EnderCrystal crystal;
        private final UUID worldUid;

        private Registration(EnderCrystal crystal) {
            this.crystal = crystal;
            this.worldUid = crystal.getWorld().getUID();
        }
    }
}
