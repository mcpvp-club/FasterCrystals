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

package xyz.reknown.fastercrystals.listener.packet;

import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import io.github.retrooper.packetevents.util.folia.FoliaScheduler;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jspecify.annotations.NonNull;
import xyz.reknown.fastercrystals.FasterCrystals;
import xyz.reknown.fastercrystals.api.FasterCrystalsAPI;
import xyz.reknown.fastercrystals.enums.AnimPackets;
import xyz.reknown.fastercrystals.user.CUser;

public class AnimationListener extends SimplePacketListenerAbstract {

    private static final Attribute ENTITY_INTERACTION_ATTRIBUTE = Attribute.PLAYER_ENTITY_INTERACTION_RANGE;

    private final FasterCrystals plugin;

    public AnimationListener() {
        this.plugin = FasterCrystals.getInstance();
    }

    private static boolean isAttackDamageReduced(Player player) {
        PotionEffect weakness = player.getPotionEffect(PotionEffectType.WEAKNESS);
        int weaknessLevel = weakness != null ? weakness.getAmplifier() + 1 : 0;

        PotionEffect strength = player.getPotionEffect(PotionEffectType.STRENGTH);
        int strengthLevel = strength != null ? strength.getAmplifier() + 1 : 0;

        return strengthLevel * 3 - weaknessLevel * 4 < 0;
    }

    @Override
    public void onPacketPlayReceive(@NonNull PacketPlayReceiveEvent event) {
        if (!FasterCrystalsAPI.isAvailable()) return;
        if (event.getPacketType() != PacketType.Play.Client.ANIMATION) return;

        final Player player = event.getPlayer();
        if (player == null) return;
        final CUser cUser = plugin.getUserRepository().get(player);
        if (cUser == null) return;
        // Even an ignored swing must have its own token: its following drop packet
        // must not suppress an earlier swing that is still waiting to execute.
        CUser.PendingAnimation animation = cUser.beginAnimation();

        if (event.isCancelled()) return;
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        if (isAttackDamageReduced(player)) return; // ignore reduced hits, tool hits are slow anyway
        if (!cUser.isFasterCrystals()) return;

        AnimPackets lastPacket = cUser.getLastPacket();
        Location eyeLoc = player.getEyeLocation();
        Vector direction = eyeLoc.getDirection();

        FoliaScheduler.getEntityScheduler().run(player, plugin, task -> {
            if (lastPacket == AnimPackets.IGNORE) return; // animation is for hotbar drop item/placement/use item
            if (animation.isIgnored()) return; // animation is for inventory drop item
            // The player may have changed state or reconnected since packet receipt.
            if (!player.isOnline() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) return;
            if (plugin.getUserRepository().get(player) != cUser || !cUser.isFasterCrystals()) return;
            if (isAttackDamageReduced(player)) return;

            // The entity scheduler follows the player, but the captured ray origin may
            // now belong to another world or region. Distance alone cannot detect a region boundary.
            Location newEyeLoc = player.getEyeLocation();
            if (eyeLoc.getWorld() != newEyeLoc.getWorld() || newEyeLoc.distanceSquared(eyeLoc) > 100)
                return; // it is unrealistic for a player to move 10 blocks in this time
            if (FoliaScheduler.isFolia() && !Bukkit.isOwnedByCurrentRegion(eyeLoc)) return;

            AttributeInstance entityInteractionRange = player.getAttribute(ENTITY_INTERACTION_ATTRIBUTE);
            if (entityInteractionRange == null) return;

            RayTraceResult result = eyeLoc.getWorld().rayTraceEntities(
                    eyeLoc,
                    direction,
                    entityInteractionRange.getValue(),
                    0.0,
                    entity -> {
                        if (!((CraftEntity) entity).getHandle().isPickable()) return false;
                        if (entity.getType() != EntityType.PLAYER) return true;

                        Player p = (Player) entity;
                        if (p.getGameMode() == GameMode.SPECTATOR) return false;

                        return !player.getUniqueId().equals(p.getUniqueId()) && player.canSee(p);
                    }
            );
            if (result == null) return;

            Entity entity = result.getHitEntity();
            if (entity == null || entity.getType() != EntityType.END_CRYSTAL) return;

            // Ignore if the entity was spawned in the same tick
            // This is to avoid "double popping" situations; see https://github.com/mcpvp-club/FasterCrystals/issues/3
            if (entity.getTicksLived() == 0) return;

            // Raytrace entity obtains position on the other side of the bounding box when the player eye location is
            //     within the bounding box. This causes the distance check to false positive.
            // Instead, ignore block raytrace checks if the crystal bounding box contains the eye vector.
            if (!entity.getBoundingBox().contains(eyeLoc.toVector())) {
                AttributeInstance blockInteractionRange = player.getAttribute(Attribute.PLAYER_BLOCK_INTERACTION_RANGE);
                if (blockInteractionRange == null) return;
                RayTraceResult bResult = eyeLoc.getWorld().rayTraceBlocks(eyeLoc, direction, blockInteractionRange.getValue());
                if (bResult != null) {
                    Block block = bResult.getHitBlock();
                    Vector eyeLocV = eyeLoc.toVector();
                    if (block != null) {
                        // Check if a block was in front of the end crystal
                        if (eyeLocV.distanceSquared(bResult.getHitPosition()) <= eyeLocV.distanceSquared(result.getHitPosition())) {
                            return;
                        }

                        // If true, it is in the middle of breaking a block
                        // We only want the beginning of left click inputs (begin mining or attack)
                        if (lastPacket != AnimPackets.START_DIGGING && lastPacket != AnimPackets.ATTACK) {
                            return;
                        }
                    }
                }
            }

            player.attack(entity);
        }, null);
    }
}
