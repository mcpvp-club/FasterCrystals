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

package xyz.reknown.fastercrystals.commands;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.reknown.fastercrystals.FasterCrystals;
import xyz.reknown.fastercrystals.api.FasterCrystalsAPI;
import xyz.reknown.fastercrystals.util.ConfigCache;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FastercrystalsCommandTest {
    private FasterCrystals plugin;
    private FasterCrystalsAPI api;
    private Command command;
    private Player player;
    private FastercrystalsCommand executor;

    @BeforeEach
    void setUp() {
        plugin = mock(FasterCrystals.class);
        api = mock(FasterCrystalsAPI.class);
        command = mock(Command.class);
        player = mock(Player.class);
        var config = mock(ConfigCache.class);
        when(config.getSnapshot()).thenReturn(new ConfigCache.Snapshot(true, "on", "off", "<state>"));
        when(plugin.getConfigCache()).thenReturn(config);
        when(player.hasPermission("fastercrystals.toggle")).thenReturn(true);

        try (var pluginStatic = mockStatic(FasterCrystals.class);
             var apiStatic = mockStatic(FasterCrystalsAPI.class)) {
            pluginStatic.when(FasterCrystals::getInstance).thenReturn(plugin);
            apiStatic.when(FasterCrystalsAPI::getInstance).thenReturn(api);
            executor = new FastercrystalsCommand();
        }
    }

    @Test
    void explicitToggleEnablesAnOffStateAndReportsOn() {
        assertTrue(run(player, "toggle"));
        verify(api).setFastCrystals(player, true);
        verify(player).sendMessage(Component.text("on"));
    }

    @Test
    void uppercaseToggleDisablesAnOnStateAndReportsOff() {
        when(api.isFastCrystalsEnabled(player)).thenReturn(true);
        assertTrue(run(player, "TOGGLE"));
        verify(api).setFastCrystals(player, false);
        verify(player).sendMessage(Component.text("off"));
    }

    @Test
    void noArgumentStillToggles() {
        assertTrue(run(player));
        verify(api).setFastCrystals(player, true);
    }

    @Test
    void explicitStateAliasesStillWork() {
        assertTrue(run(player, "true"));
        assertTrue(run(player, "on"));
        assertTrue(run(player, "false"));
        assertTrue(run(player, "off"));
        verify(api, times(2)).setFastCrystals(player, true);
        verify(api, times(2)).setFastCrystals(player, false);
    }

    @Test
    void toggleWithoutPermissionDoesNotChangeStateOrAutocomplete() {
        when(player.hasPermission("fastercrystals.toggle")).thenReturn(false);
        assertTrue(run(player, "toggle"));
        verifyNoInteractions(api);
        assertEquals(List.of(), complete(player, "tog"));
    }

    @Test
    void consoleCannotToggleButCanStillReloadWithPermission() {
        CommandSender console = mock(CommandSender.class);
        assertTrue(run(console, "toggle"));
        verifyNoInteractions(api);
        assertTrue(run(console, "reload"));
        verify(plugin, never()).reloadPluginConfig();
        when(console.hasPermission("fastercrystals.reload")).thenReturn(true);
        assertTrue(run(console, "RELOAD"));
        verify(plugin).reloadPluginConfig();
    }

    @Test
    void toggleIsSuggestedAlongsideExistingOptions() {
        assertEquals(List.of("toggle"), complete(player, "tog"));
        assertEquals(List.of("on", "off", "toggle"), complete(player, ""));
        when(player.hasPermission("fastercrystals.reload")).thenReturn(true);
        assertEquals(List.of("reload", "on", "off", "toggle"), complete(player, ""));
    }

    @Test
    void unknownInputDoesNotChangeState() {
        assertTrue(run(player, "other"));
        verifyNoInteractions(api);
    }

    private boolean run(CommandSender sender, String... args) {
        return executor.onCommand(sender, command, "fastercrystals", args);
    }

    private List<String> complete(CommandSender sender, String prefix) {
        return executor.onTabComplete(sender, command, "fastercrystals", new String[] {prefix});
    }
}
