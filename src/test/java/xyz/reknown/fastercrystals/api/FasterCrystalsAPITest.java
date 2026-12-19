/*
 * Copyright (C) 2023-2026 Jyguy
 *
 * FasterCrystals is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * FasterCrystals is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package xyz.reknown.fastercrystals.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import xyz.reknown.fastercrystals.FasterCrystals;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FasterCrystalsAPITest {
    @AfterEach
    void tearDown() {
        FasterCrystalsAPI.shutdown();
    }

    @Test
    void concurrentInitializersCannotReplaceEachOther() throws Exception {
        FasterCrystals plugin = mock(FasterCrystals.class);
        when(plugin.getName()).thenReturn("FasterCrystals");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> tryInit(plugin, ready, start));
            var second = pool.submit(() -> tryInit(plugin, ready, start));
            try {
                assertTrue(ready.await(5, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            assertNotEquals(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS));
        }

        assertSame(plugin, FasterCrystalsAPI.getInstance().getPlugin());
        FasterCrystalsAPI.shutdown();
        assertFalse(FasterCrystalsAPI.isAvailable());
        assertThrows(IllegalStateException.class, FasterCrystalsAPI::getInstance);
    }

    private boolean tryInit(FasterCrystals plugin, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            FasterCrystalsAPI.init(plugin);
            return true;
        } catch (IllegalStateException alreadyInitialized) {
            return false;
        }
    }
}
